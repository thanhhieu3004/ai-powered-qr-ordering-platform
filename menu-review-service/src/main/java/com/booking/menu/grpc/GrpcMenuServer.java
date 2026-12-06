package com.booking.menu.grpc;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Vòng đời gRPC server (khởi động cùng ứng dụng trên {@code menu.grpc.port}).
 */
@Component
public class GrpcMenuServer {

    private static final Logger log = LoggerFactory.getLogger(GrpcMenuServer.class);

    private final MenuGrpcService menuGrpcService;
    private final int port;
    private Server server;

    public GrpcMenuServer(MenuGrpcService menuGrpcService, @Value("${menu.grpc.port:9082}") int port) {
        this.menuGrpcService = menuGrpcService;
        this.port = port;
    }

    @PostConstruct
    public void start() throws IOException {
        server = ServerBuilder.forPort(port)
                .addService(menuGrpcService)
                .build()
                .start();
        log.info("gRPC Menu server đang lắng nghe ở cổng {}", port);
    }

    @PreDestroy
    public void stop() {
        if (server != null && !server.isShutdown()) {
            server.shutdownNow();
            log.info("Đã dừng gRPC Menu server");
        }
    }
}
