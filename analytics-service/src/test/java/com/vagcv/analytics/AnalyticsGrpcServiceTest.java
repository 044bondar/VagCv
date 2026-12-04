package com.vagcv.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.vagcv.contracts.analytics.AnalyticsServiceGrpc;
import com.vagcv.contracts.analytics.MarketPriceRequest;
import com.vagcv.contracts.analytics.PartStockRequest;
import com.vagcv.contracts.analytics.VinHistoryRequest;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Справжній gRPC-сервер на вільному порту + справжній клієнт: перевіряємо статуси. */
class AnalyticsGrpcServiceTest {

    private Server server;
    private ManagedChannel channel;
    private AnalyticsServiceGrpc.AnalyticsServiceBlockingStub stub;

    @BeforeEach
    void start() throws Exception {
        server = ServerBuilder.forPort(0)
                .addService(new AnalyticsGrpcService(new MarketCatalog(), new VinRegistry(), new PartsInventory()))
                .build().start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort()).usePlaintext().build();
        stub = AnalyticsServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void stop() throws Exception {
        channel.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
        server.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
    }

    @Test
    void knownPartIsReturned() {
        var response = stub.getPartStock(PartStockRequest.newBuilder().setPartNumber("brk-001").build());
        assertThat(response.getQuantity()).isEqualTo(12);
        assertThat(response.getUnitPrice()).isEqualTo("45.50");
    }

    @Test
    void marketPriceIsReturned() {
        var response = stub.getMarketPrice(
                MarketPriceRequest.newBuilder().setBrand("Skoda").setModel("Octavia").setYear(2015).build());
        assertThat(response.getPrice()).isEqualTo("5600.00");
    }

    @Test
    void missingElementGivesNotFound() {
        assertThatThrownBy(() -> stub.getVinHistory(VinHistoryRequest.newBuilder().setVin("NOPE").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND));
    }

    @Test
    void invalidInputGivesInvalidArgument() {
        assertThatThrownBy(() -> stub.getMarketPrice(
                MarketPriceRequest.newBuilder().setBrand("Audi").setModel("A4").setYear(1800).build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
    }
}
