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

    @McpTool(name = "find_table_by_qr",
            description = "Tra cứu bàn theo mã QR (khách quét QR trên bàn để gọi món)")
    public BookingOrderClient.TableDto findTableByQr(
            @McpToolParam(description = "Mã QR của bàn (UUID)", required = true) String qrCode) {
        return bookingClient.findTableByQr(qrCode);
    }

    @McpTool(name = "get_order_status", description = "Xem trạng thái đơn hàng theo ID")
    public BookingOrderClient.OrderStatusDto getOrderStatus(
            @McpToolParam(description = "ID đơn hàng", required = true) String orderId) {
        return bookingClient.getOrderStatus(orderId);
    }
}
