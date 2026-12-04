package com.vagcv.analytics;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * gRPC-сервер: стартує і зупиняється разом із застосунком (SmartLifecycle).
 * За замовчуванням ВИМКНЕНИЙ: бін створюється лише при analytics.grpc.enabled=true.
 * Порт береться з analytics.grpc.port.
 */
@Component
@ConditionalOnProperty(prefix = "analytics.grpc", name = "enabled", havingValue = "true")
public class GrpcServerLifecycle implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(GrpcServerLifecycle.class);

    private final AnalyticsGrpcService service;
    private final int port;
    private volatile Server server;

    public GrpcServerLifecycle(AnalyticsGrpcService service, @Value("${analytics.grpc.port:9091}") int port) {
        this.service = service;
        this.port = port;
    }

    @Override
    public void start() {
        try {
            server = ServerBuilder.forPort(port).addService(service).build().start();
            log.info("gRPC server started on port {}", server.getPort());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot start gRPC server on port " + port, e);
        }
    }

    @Override
    public void stop() {
        Server s = server;
        if (s == null) {
            return;
        }
        s.shutdown();
        try {
            if (!s.awaitTermination(5, TimeUnit.SECONDS)) {
                s.shutdownNow();
            }
        } catch (InterruptedException e) {
            s.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("gRPC server stopped");
    }

    @Override
    public boolean isRunning() {
        Server s = server;
        return s != null && !s.isShutdown();
    }

    /** Фактичний порт (корисно, коли налаштовано порт 0 у тестах). */
    public int getPort() {
        return server == null ? port : server.getPort();
    }
}
