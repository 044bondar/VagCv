package com.vagcv.garage.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.vagcv.contracts.analytics.AnalyticsServiceGrpc;
import com.vagcv.contracts.analytics.MarketPriceRequest;
import com.vagcv.contracts.analytics.MarketPriceResponse;
import com.vagcv.contracts.analytics.PartStockRequest;
import com.vagcv.contracts.analytics.PartStockResponse;
import com.vagcv.contracts.analytics.VinHistoryRequest;
import com.vagcv.contracts.analytics.VinHistoryResponse;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import com.vagcv.garage.integration.grpc.GrpcAnalyticsAdapter;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Справжній gRPC-сервер-заглушка: успіх, NOT_FOUND, INTERNAL, перевищення deadline, відсутність сервера. */
class GrpcAnalyticsAdapterTest {

    private Server server;
    private GrpcAnalyticsAdapter adapter;

    private static class StubServer extends AnalyticsServiceGrpc.AnalyticsServiceImplBase {
        @Override
        public void getPartStock(PartStockRequest request, StreamObserver<PartStockResponse> observer) {
            switch (request.getPartNumber()) {
                case "OK" -> {
                    observer.onNext(PartStockResponse.newBuilder().setPartNumber("BRK-001").setName("Brake pads set")
                            .setQuantity(12).setUnitPrice("45.50").build());
                    observer.onCompleted();
                }
                case "MISSING" -> observer.onError(Status.NOT_FOUND.withDescription("no such part").asRuntimeException());
                case "BOOM" -> observer.onError(Status.INTERNAL.asRuntimeException());
                case "SLOW" -> {
                    try {
                        Thread.sleep(1500);
                        observer.onNext(PartStockResponse.getDefaultInstance());
                        observer.onCompleted();
                    } catch (Exception ignored) {
                        // клієнт уже скасував виклик через deadline
                    }
                }
                default -> observer.onError(Status.UNKNOWN.asRuntimeException());
            }
        }

        @Override
        public void getMarketPrice(MarketPriceRequest request, StreamObserver<MarketPriceResponse> observer) {
            observer.onNext(MarketPriceResponse.newBuilder().setBrand(request.getBrand()).setModel(request.getModel())
                    .setYear(request.getYear()).setPrice("8200.00").build());
            observer.onCompleted();
        }

        @Override
        public void getVinHistory(VinHistoryRequest request, StreamObserver<VinHistoryResponse> observer) {
            observer.onNext(VinHistoryResponse.newBuilder().setVin(request.getVin()).setAccidents(2).setOwners(4)
                    .setMileageRollbackSuspected(true).build());
            observer.onCompleted();
        }
    }

    @BeforeEach
    void start() throws IOException {
        server = ServerBuilder.forPort(0).addService(new StubServer()).build().start();
        adapter = GrpcAnalyticsAdapter.create("localhost:" + server.getPort(), Duration.ofMillis(400));
    }

    @AfterEach
    void stop() throws InterruptedException {
        adapter.close();
        server.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
    }

    @Test
    void successfulResponseIsMapped() {
        var stock = adapter.findStock("OK");
        assertThat(stock.quantity()).isEqualTo(12);
        assertThat(stock.unitPrice()).isEqualByComparingTo("45.50");
    }

    @Test
    void marketPriceAndVinHistoryAreMapped() {
        assertThat(adapter.findPrice("Audi", "A4", 2015).price()).isEqualByComparingTo("8200.00");
        assertThat(adapter.findHistory("ABC").accidents()).isEqualTo(2);
    }

    @Test
    void notFoundStatusBecomesRemoteNotFound() {
        assertThatThrownBy(() -> adapter.findStock("MISSING")).isInstanceOf(RemoteNotFoundException.class);
    }

    @Test
    void otherStatusBecomesUnavailable() {
        assertThatThrownBy(() -> adapter.findStock("BOOM")).isInstanceOf(RemoteUnavailableException.class);
    }

    @Test
    void deadlineExceededBecomesUnavailable() {
        long started = System.nanoTime();
        assertThatThrownBy(() -> adapter.findStock("SLOW")).isInstanceOf(RemoteUnavailableException.class);
        long millis = (System.nanoTime() - started) / 1_000_000;
        assertThat(millis).as("must stop near the 400 ms deadline, not wait for the 1500 ms answer").isLessThan(1200);
    }

    @Test
    void serverDownBecomesUnavailable() throws IOException {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        try (GrpcAnalyticsAdapter dead = GrpcAnalyticsAdapter.create("localhost:" + freePort, Duration.ofMillis(500))) {
            assertThatThrownBy(() -> dead.findStock("OK")).isInstanceOf(RemoteUnavailableException.class);
        }
    }

    @Test
    void nonPositiveDeadlineIsRejected() {
        assertThatThrownBy(() -> GrpcAnalyticsAdapter.create("localhost:1", Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
