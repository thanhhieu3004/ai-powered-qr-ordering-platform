package com.booking.booking.service;

import com.booking.booking.client.MenuGrpcClient;
import com.booking.booking.domain.CustomerOrder;
import com.booking.booking.domain.OrderEvent;
import com.booking.booking.domain.OrderItem;
import com.booking.booking.domain.OrderStatus;
import com.booking.booking.domain.RestaurantTable;
import com.booking.booking.domain.TableEvent;
import com.booking.booking.domain.TableStatus;
import com.booking.booking.event.Events;
import com.booking.booking.event.KafkaTopics;
import com.booking.booking.lock.DistributedLockService;
import com.booking.booking.outbox.OutboxWriter;
import com.booking.booking.repository.CustomerOrderRepository;
import com.booking.booking.statemachine.OrderStateMachine;
import com.booking.booking.stream.StatusUpdate;
import com.booking.booking.stream.TableStatusStream;
import com.booking.booking.web.dto.OrderDtos;
import com.booking.booking.web.mapper.OrderMapper;
import com.booking.common.dto.ErrorCode;
import com.booking.common.exception.BusinessException;
import com.booking.menu.grpc.CheckRequest;
import com.booking.menu.grpc.CheckResponse;
import com.booking.menu.grpc.DishDetail;
import io.grpc.StatusRuntimeException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Nghiệp vụ gọi món: Redisson lock theo đơn + state machine + gRPC check giá/tồn kho menu.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final CustomerOrderRepository orderRepository;
    private final TableService tableService;
    private final DistributedLockService lockService;
    private final OutboxWriter outboxWriter;
    private final OrderMapper orderMapper;
    private final OrderStateMachine orderStateMachine;
    private final MenuGrpcClient menuGrpcClient;
    private final TableStatusStream statusStream;
    private final TransactionTemplate transactionTemplate;

    public OrderDtos.OrderResponse create(OrderDtos.CreateOrderRequest request) {
        OrderDtos.OrderResponse response = lockService.executeWithLock(lockService.tableLock(request.tableId()), () ->
                transactionTemplate.execute(status -> {
                    RestaurantTable table = tableService.requireTable(request.tableId());
                    if (table.getStatus() == TableStatus.EMPTY) {
                        tableService.transition(request.tableId(), TableEvent.START_ORDER);
                    } else if (table.getStatus() != TableStatus.ORDERING) {
                        throw BusinessException.conflict(
                                "Bàn chưa sẵn sàng gọi món (hiện tại " + table.getStatus()
                                        + "). Vui lòng thanh toán đơn cũ hoặc liên hệ nhân viên.");
                    }
                    CustomerOrder order = new CustomerOrder(UUID.randomUUID(), request.tableId());
                    orderRepository.save(order);
                    outboxWriter.write("ORDER", order.getId().toString(), KafkaTopics.ORDER_CREATED, createdPayload(order));
                    return orderMapper.toResponse(order);
                }));
        publish(response, "Tạo đơn thành công");
        return response;
    }

    public OrderDtos.OrderResponse addItem(UUID orderId, OrderDtos.AddOrderItemRequest request) {
        OrderDtos.OrderResponse response = lockService.executeWithLock(lockService.orderLock(orderId), () ->
                transactionTemplate.execute(status -> {
                    CustomerOrder order = requireOrder(orderId);
                    if (order.getStatus() != OrderStatus.DRAFT) {
                        throw BusinessException.conflict("Chỉ thêm món khi đơn ở trạng thái DRAFT");
                    }
                    DishDetail dish = fetchDish(request.dishId());
                    if (!dish.getActive()) {
                        throw BusinessException.conflict("Món '%s' hiện đã ngừng phục vụ".formatted(dish.getName()));
                    }
                    order.addItem(new OrderItem(dish.getId(), dish.getName(), request.quantity(), dish.getPrice(),
                            request.note()));
                    orderRepository.save(order);
                    return orderMapper.toResponse(order);
                }));
        publish(response, "Đã thêm món vào đơn");
        return response;
    }

    public OrderDtos.OrderResponse confirm(UUID orderId) {
        OrderDtos.OrderResponse response = lockService.executeWithLock(lockService.orderLock(orderId), () ->
                transactionTemplate.execute(status -> {
                    CustomerOrder order = requireOrder(orderId);
                    if (order.getItems().isEmpty()) {
                        throw BusinessException.conflict("Đơn chưa có món nào để xác nhận");
                    }
                    requireStockAvailable(order);
                    OrderStatus next = orderStateMachine.fire(order.getStatus(), OrderEvent.CONFIRM);
                    order.setStatus(next);
                    order.setUpdatedAt(Instant.now());
                    orderRepository.save(order);
                    outboxWriter.write("ORDER", orderId.toString(), KafkaTopics.ORDER_CONFIRMED, confirmedPayload(order));
                    return orderMapper.toResponse(order);
                }));
        publish(response, "Đơn đã được xác nhận, chuyển tới bếp");
        return response;
    }

    public OrderDtos.OrderResponse prepare(UUID orderId) {
        return transition(orderId, OrderEvent.START_PREPARING, KafkaTopics.ORDER_STATUS_CHANGED,
                "Bếp bắt đầu chế biến");
    }

    public OrderDtos.OrderResponse markReady(UUID orderId) {
        return transition(orderId, OrderEvent.MARK_READY, KafkaTopics.ORDER_STATUS_CHANGED, "Món đã sẵn sàng");
    }

    public OrderDtos.OrderResponse serve(UUID orderId) {
        return transition(orderId, OrderEvent.SERVE, KafkaTopics.ORDER_STATUS_CHANGED, "Đã phục vụ món");
    }

    public OrderDtos.OrderResponse pay(UUID orderId) {
        OrderDtos.OrderResponse response = lockService.executeWithLock(lockService.orderLock(orderId), () ->
                transactionTemplate.execute(status -> {
                    CustomerOrder order = requireOrder(orderId);
                    OrderStatus next = orderStateMachine.fire(order.getStatus(), OrderEvent.PAY);
                    order.setStatus(next);
                    order.setUpdatedAt(Instant.now());
                    orderRepository.save(order);

                    RestaurantTable table = tableService.requireTable(order.getTableId());
                    if (tableService.canTransition(table.getStatus(), TableEvent.PAY)) {
                        tableService.transition(order.getTableId(), TableEvent.PAY);
                    }
                    outboxWriter.write("ORDER", orderId.toString(), KafkaTopics.ORDER_PAID, statusPayload(order));
                    return orderMapper.toResponse(order);
                }));
        publish(response, "Đơn đã thanh toán");
        return response;
    }

    public OrderDtos.OrderResponse cancel(UUID orderId) {
        return transition(orderId, OrderEvent.CANCEL, KafkaTopics.ORDER_CANCELLED, "Đơn đã hủy");
    }

    private OrderDtos.OrderResponse transition(UUID orderId, OrderEvent event, String topic, String message) {
        OrderDtos.OrderResponse response = lockService.executeWithLock(lockService.orderLock(orderId), () ->
                transactionTemplate.execute(status -> {
                    CustomerOrder order = requireOrder(orderId);
                    OrderStatus next = orderStateMachine.fire(order.getStatus(), event);
                    order.setStatus(next);
                    order.setUpdatedAt(Instant.now());
                    orderRepository.save(order);
                    outboxWriter.write("ORDER", orderId.toString(), topic, statusPayload(order));
                    return orderMapper.toResponse(order);
                }));
        publish(response, message);
        return response;
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderResponse get(UUID orderId) {
        CustomerOrder order = orderRepository.findByIdWithItems(orderId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy đơn " + orderId));
        return orderMapper.toResponse(order);
    }

    /**
     * Danh sách đơn của một bàn (mới nhất trước) - phục vụ khách xem đơn của bàn sau khi quét QR.
     */
    @Transactional(readOnly = true)
    public List<OrderDtos.OrderResponse> findByTable(Long tableId) {
        return orderRepository.findByTableIdWithItems(tableId).stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    private CustomerOrder requireOrder(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy đơn " + orderId));
    }

    private DishDetail fetchDish(String dishId) {
        try {
            return menuGrpcClient.getDishDetail(dishId);
        } catch (StatusRuntimeException ex) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE,
                    "Không kết nối được menu-review-service: " + ex.getStatus().getCode());
        }
    }

    private void requireStockAvailable(CustomerOrder order) {
        List<CheckRequest> items = order.getItems().stream()
                .map(item -> CheckRequest.newBuilder()
                        .setDishId(item.getDishId())
                        .setQuantity(item.getQuantity())
                        .build())
                .toList();
        List<CheckResponse> results;
        try {
            results = menuGrpcClient.batchCheck(items);
        } catch (StatusRuntimeException ex) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE,
                    "Không kết nối được menu-review-service: " + ex.getStatus().getCode());
        }
        results.stream()
                .filter(result -> !result.getAvailable())
                .findFirst()
                .ifPresent(result -> {
                    throw BusinessException.conflict(
                            "Món '%s' không đủ tồn kho: %s".formatted(result.getDishId(), result.getErrorMessage()));
                });
    }

    private Events.OrderCreated createdPayload(CustomerOrder order) {
        return new Events.OrderCreated(order.getId(), order.getTableId(),
                order.getTotalAmount(), List.of());
    }

    private Events.OrderCreated confirmedPayload(CustomerOrder order) {
        List<Events.OrderLine> lines = order.getItems().stream()
                .map(item -> new Events.OrderLine(item.getDishId(), item.getDishName(), item.getQuantity(),
                        item.getUnitPrice(), item.getNote()))
                .toList();
        return new Events.OrderCreated(order.getId(), order.getTableId(),
                order.getTotalAmount(), lines);
    }

    private Events.OrderStatusChanged statusPayload(CustomerOrder order) {
        return new Events.OrderStatusChanged(order.getId(), order.getTableId(),
                order.getStatus().name(), order.getTotalAmount());
    }

    private void publish(OrderDtos.OrderResponse response, String message) {
        statusStream.publish(response.tableId(),
                StatusUpdate.order(response.tableId(), response.id(), response.status(), message));
    }
}
