package com.vagcv.analytics;

import com.vagcv.common.dto.MarketPriceDto;
import com.vagcv.common.dto.PartStockDto;
import com.vagcv.common.dto.VinHistoryDto;
import com.vagcv.contracts.analytics.AnalyticsServiceGrpc;
import com.vagcv.contracts.analytics.MarketPriceRequest;
import com.vagcv.contracts.analytics.MarketPriceResponse;
import com.vagcv.contracts.analytics.PartStockRequest;
import com.vagcv.contracts.analytics.PartStockResponse;
import com.vagcv.contracts.analytics.VinHistoryRequest;
import com.vagcv.contracts.analytics.VinHistoryResponse;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * gRPC-спосіб отримати ті самі дані. Використовує ті самі сервіси даних, що й REST-контролер.
 * Відсутній елемент -> статус gRPC NOT_FOUND; некоректний вхід -> INVALID_ARGUMENT.
 */
@Component
public class AnalyticsGrpcService extends AnalyticsServiceGrpc.AnalyticsServiceImplBase {

    private final MarketCatalog catalog;
    private final VinRegistry vinRegistry;
    private final PartsInventory inventory;

    public AnalyticsGrpcService(MarketCatalog catalog, VinRegistry vinRegistry, PartsInventory inventory) {
        this.catalog = catalog;
        this.vinRegistry = vinRegistry;
        this.inventory = inventory;
    }

    @Override
    public void getMarketPrice(MarketPriceRequest request, StreamObserver<MarketPriceResponse> observer) {
        reply(observer, () -> catalog.find(request.getBrand(), request.getModel(), request.getYear()),
                "No market price for " + request.getBrand() + " " + request.getModel(),
                (MarketPriceDto d) -> MarketPriceResponse.newBuilder()
                        .setBrand(d.brand()).setModel(d.model()).setYear(d.year())
                        .setPrice(d.price().toPlainString()).build());
    }

    @Override
    public void getVinHistory(VinHistoryRequest request, StreamObserver<VinHistoryResponse> observer) {
        reply(observer, () -> vinRegistry.find(request.getVin()),
                "VIN " + request.getVin() + " not found",
                (VinHistoryDto d) -> VinHistoryResponse.newBuilder()
                        .setVin(d.vin()).setAccidents(d.accidents()).setOwners(d.owners())
                        .setMileageRollbackSuspected(d.mileageRollbackSuspected()).build());
    }

    @Override
    public void getPartStock(PartStockRequest request, StreamObserver<PartStockResponse> observer) {
        reply(observer, () -> inventory.find(request.getPartNumber()),
                "Part " + request.getPartNumber() + " not found",
                (PartStockDto d) -> PartStockResponse.newBuilder()
                        .setPartNumber(d.partNumber()).setName(d.name()).setQuantity(d.quantity())
                        .setUnitPrice(d.unitPrice().toPlainString()).build());
    }

    private static <D, R> void reply(StreamObserver<R> observer, Supplier<Optional<D>> source,
                                     String notFoundMessage, Function<D, R> mapper) {
        try {
            Optional<D> found = source.get();
            if (found.isEmpty()) {
                observer.onError(Status.NOT_FOUND.withDescription(notFoundMessage).asRuntimeException());
                return;
            }
            observer.onNext(mapper.apply(found.get()));
            observer.onCompleted();
        } catch (IllegalArgumentException e) {
            observer.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        }
    }
}
