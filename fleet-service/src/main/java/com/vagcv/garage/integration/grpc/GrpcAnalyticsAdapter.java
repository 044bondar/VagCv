package com.vagcv.garage.integration.grpc;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.PartStockDto;
import com.vagcv.common.dto.VinHistoryDto;
import com.vagcv.contracts.analytics.AnalyticsServiceGrpc;
import com.vagcv.contracts.analytics.MarketPriceRequest;
import com.vagcv.contracts.analytics.PartStockRequest;
import com.vagcv.contracts.analytics.VinHistoryRequest;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import com.vagcv.garage.integration.AnalyticsPorts;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * gRPC-адаптер ТИХ САМИХ портів. Параметри каналу з конфігурації; на КОЖЕН виклик ставиться deadline.
 * NOT_FOUND -> RemoteNotFoundException; будь-який інший статус (UNAVAILABLE, DEADLINE_EXCEEDED, INTERNAL ...)
 * -> RemoteUnavailableException. StatusRuntimeException за межі цього класу не виходить.
 */
public class GrpcAnalyticsAdapter implements AnalyticsPorts, AutoCloseable {

    private final ManagedChannel channel;
    private final Duration deadline;
    private final AnalyticsServiceGrpc.AnalyticsServiceBlockingStub stub;

    public GrpcAnalyticsAdapter(ManagedChannel channel, Duration deadline) {
        if (deadline == null || deadline.isZero() || deadline.isNegative()) {
            throw new IllegalArgumentException("integration.analytics.grpc.deadline must be positive");
        }
        this.channel = channel;
        this.deadline = deadline;
        this.stub = AnalyticsServiceGrpc.newBlockingStub(channel);
    }

    public static GrpcAnalyticsAdapter create(String target, Duration deadline) {
        ManagedChannel channel = ManagedChannelBuilder.forTarget(target).usePlaintext().build();
        return new GrpcAnalyticsAdapter(channel, deadline);
    }

    @Override
    public MarketPriceDto findPrice(String brand, String model, int year) {
        return call(s -> {
            var r = s.getMarketPrice(MarketPriceRequest.newBuilder().setBrand(brand).setModel(model).setYear(year).build());
            return new MarketPriceDto(r.getBrand(), r.getModel(), r.getYear(), new BigDecimal(r.getPrice()));
        }, "market price for " + brand + " " + model);
    }

    @Override
    public VinHistoryDto findHistory(String vin) {
        return call(s -> {
            var r = s.getVinHistory(VinHistoryRequest.newBuilder().setVin(vin).build());
            return new VinHistoryDto(r.getVin(), r.getAccidents(), r.getOwners(), r.getMileageRollbackSuspected());
        }, "VIN history " + vin);
    }

    @Override
    public PartStockDto findStock(String partNumber) {
        return call(s -> {
            var r = s.getPartStock(PartStockRequest.newBuilder().setPartNumber(partNumber).build());
            return new PartStockDto(r.getPartNumber(), r.getName(), r.getQuantity(), new BigDecimal(r.getUnitPrice()));
        }, "part " + partNumber);
    }

    private <T> T call(Function<AnalyticsServiceGrpc.AnalyticsServiceBlockingStub, T> request, String what) {
        try {
            // deadline рахується від моменту виклику, тому stub з deadline створюється щоразу
            return request.apply(stub.withDeadlineAfter(deadline.toMillis(), TimeUnit.MILLISECONDS));
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new RemoteNotFoundException("analytics-service has no " + what);
            }
            throw new RemoteUnavailableException("analytics-service (gRPC " + e.getStatus().getCode()
                    + ") unavailable while requesting " + what, e);
        } catch (NumberFormatException e) {
            throw new RemoteUnavailableException("analytics-service (gRPC) returned a malformed number for " + what, e);
        }
    }

    @Override
    public void close() {
        channel.shutdown();
        try {
            if (!channel.awaitTermination(2, TimeUnit.SECONDS)) {
                channel.shutdownNow();
            }
        } catch (InterruptedException e) {
            channel.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
