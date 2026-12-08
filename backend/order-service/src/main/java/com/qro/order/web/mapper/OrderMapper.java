package com.qro.order.web.mapper;

import com.qro.order.domain.CustomerOrder;
import com.qro.order.domain.OrderItem;
import com.qro.order.web.dto.OrderDtos;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface OrderMapper {

    OrderDtos.OrderResponse toResponse(CustomerOrder order);

    OrderDtos.OrderItemResponse toItemResponse(OrderItem item);
}
