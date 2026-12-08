package com.qro.order.client;

import com.qro.menu.grpc.BatchCheckRequest;
import com.qro.menu.grpc.CheckRequest;
import com.qro.menu.grpc.CheckResponse;
import com.qro.menu.grpc.DishDetail;
import com.qro.menu.grpc.GetDishRequest;
import com.qro.menu.grpc.MenuServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import java.util.List;

/**
 * gRPC client gọi menu-review-service để kiểm tra giá + tồn kho khi tạo đơn.
 *
 * <p>Kết nối dùng {@code forTarget} với DNS resolver nên có thể trỏ tới
 * {@code localhost:9082} (local) hoặc {@code menu-review-service:9082} (docker).
 * Mọi lời gọi đều có deadline để tránh treo luồng.</p>
 */
@Component
public class MenuGrpcClient {

    private final ManagedChannel channel;
    private final MenuServiceGrpc.MenuServiceBlockingStub stub;
    private final long deadlineMillis;

    public MenuGrpcClient(@Value("${menu.grpc.target:localhost:9082}") String target,
                          @Value("${menu.grpc.deadline-ms:3000}") long deadlineMillis) {
        this.channel = ManagedChannelBuilder.forTarget(target)
                .usePlaintext()
                .enableRetry()
                .build();
        this.stub = MenuServiceGrpc.newBlockingStub(channel);
        this.deadlineMillis = deadlineMillis;
    }

    /**
     * Kiểm tra giá + tồn kho cho nhiều món trong một round-trip.
     */
    public List<CheckResponse> batchCheck(List<CheckRequest> items) {
        BatchCheckRequest request = BatchCheckRequest.newBuilder().addAllItems(items).build();
        return stub.withDeadlineAfter(deadlineMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
                .batchCheckPriceAndStock(request)
                .getResultsList();
    }

    /**
     * Lấy chi tiết món (tên, giá, trạng thái active) để dựng dòng đơn.
     */
    public DishDetail getDishDetail(String dishId) {
        return stub.withDeadlineAfter(deadlineMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
                .getDishDetail(GetDishRequest.newBuilder().setDishId(dishId).build());
    }

    @PreDestroy
    void shutdown() {
        channel.shutdownNow();
    }
}
