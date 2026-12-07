package com.booking.mcp.mcp;

import com.booking.mcp.client.BookingOrderClient;
import com.booking.mcp.client.MenuReviewClient;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * MCP Tools: các hành động AI client có thể gọi.
 */
@Component
public class RestaurantMcpTools {

    private final BookingOrderClient bookingClient;
    private final MenuReviewClient menuClient;

    public RestaurantMcpTools(BookingOrderClient bookingClient, MenuReviewClient menuClient) {
        this.bookingClient = bookingClient;
        this.menuClient = menuClient;
    }

    @McpTool(name = "find_dish_rag",
            description = "Tìm món ăn theo mô tả tự nhiên (ví dụ 'món chay không cay dưới 100k'), có thể lọc dị ứng")
    public List<MenuReviewClient.DishDto> findDishRag(
            @McpToolParam(description = "Mô tả món cần tìm", required = true) String query,
            @McpToolParam(description = "Danh sách dị ứng cần tránh (ví dụ ['shellfish','gluten'])", required = false)
            List<String> allergies) {
        return menuClient.ragSearch(query, allergies == null ? List.of() : allergies, 10);
    }

    @McpTool(name = "check_table_availability",
            description = "Kiểm tra bàn trống theo khoảng thời gian và số khách")
    public List<BookingOrderClient.TableDto> checkTableAvailability(
            @McpToolParam(description = "Thời gian bắt đầu (ISO-8601, ví dụ 2026-12-06T19:00:00Z)", required = true)
            String startTime,
            @McpToolParam(description = "Thời gian kết thúc (ISO-8601)", required = true) String endTime,
            @McpToolParam(description = "Số khách", required = true) Integer partySize) {
        return bookingClient.findAvailable(startTime, endTime, partySize);
    }

    @McpTool(name = "create_booking", description = "Đặt bàn cho khách")
    public BookingOrderClient.BookingDto createBooking(
            @McpToolParam(description = "Số điện thoại khách", required = true) String customerPhone,
            @McpToolParam(description = "Tên khách", required = true) String customerName,
            @McpToolParam(description = "ID bàn (lấy từ check_table_availability)", required = true) Long tableId,
            @McpToolParam(description = "Thời gian bắt đầu (ISO-8601)", required = true) String startTime,
            @McpToolParam(description = "Thời gian kết thúc (ISO-8601)", required = true) String endTime,
            @McpToolParam(description = "Số khách", required = true) Integer partySize,
            @McpToolParam(description = "Ghi chú", required = false) String note) {
        return bookingClient.createBooking(customerPhone, customerName, tableId, startTime, endTime, note, partySize);
    }

    @McpTool(name = "get_order_status", description = "Xem trạng thái đơn hàng theo ID")
    public BookingOrderClient.OrderStatusDto getOrderStatus(
            @McpToolParam(description = "ID đơn hàng", required = true) String orderId) {
        return bookingClient.getOrderStatus(orderId);
    }
}
