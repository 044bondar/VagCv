package com.vagcv.garage.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vagcv.garage.audit.CurrentAuditor;
import com.vagcv.garage.exception.NotFoundException;
import com.vagcv.garage.idempotency.IdempotencyException;
import com.vagcv.garage.repository.VehicleRepository;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VehicleDocumentServiceTest {

    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final GeneratedDocumentRepository documents = mock(GeneratedDocumentRepository.class);
    private final PdfRenderer renderer = mock(PdfRenderer.class);
    private final AtomicLong seq = new AtomicLong();
    private final List<GeneratedDocument> db = new ArrayList<>();
    private VehicleDocumentService service;

    @BeforeEach
    void setUp() {
        when(vehicles.findById(1L)).thenReturn(Optional.of(ReportTestSupport.vehicle(1, "Audi", "A4", 1000, "10000")));
        when(documents.findByDocTypeAndVehicleIdAndIdemKey(any(), any(), any()))
                .thenAnswer(i -> db.stream().filter(d -> d.getVehicleId().equals(i.getArgument(1))
                        && d.getIdemKey().equals(i.getArgument(2))).findFirst());
        when(documents.saveAndFlush(any())).thenAnswer(i -> {
            db.add(i.getArgument(0));
            return i.getArgument(0);
        });
        when(renderer.render(eq("invoice.ftlh"), any())).thenAnswer(i -> ("%PDF-fake-" + seq.incrementAndGet()).getBytes());
        CurrentAuditor auditor = mock(CurrentAuditor.class);
        when(auditor.current()).thenReturn(Optional.of("admin_user"));
        service = new VehicleDocumentService(vehicles, documents, seq::incrementAndGet, renderer,
                ReportTestSupport.viewFactory(200), ReportTestSupport.props(200), auditor,
                Clock.fixed(ReportTestSupport.NOW, ZoneOffset.UTC));
    }

    @Test
    void sameKeyReturnsStoredDocumentWithoutRendering() {
        StoredDocument first = service.issueInvoice(1L, "key-1");
        StoredDocument second = service.issueInvoice(1L, "key-1");

        assertThat(first.replayed()).isFalse();
        assertThat(second.replayed()).isTrue();
        assertThat(second.content()).isEqualTo(first.content());
        assertThat(second.number()).isEqualTo(first.number());
        assertThat(second.sha256()).isEqualTo(first.sha256());
        verify(renderer, times(1)).render(eq("invoice.ftlh"), any());     // другий раз НЕ генерували
        assertThat(db).hasSize(1);
    }

    @Test
    void differentKeyMakesNewInvoiceWithNewNumber() {
        StoredDocument a = service.issueInvoice(1L, "key-1");
        StoredDocument b = service.issueInvoice(1L, "key-2");
        assertThat(b.number()).isNotEqualTo(a.number());
        assertThat(db).hasSize(2);
    }

    @Test
    void invoiceNumberHasYearAndPaddedSequence() {
        assertThat(service.issueInvoice(1L, "k").number()).matches("INV-2026-\\d{6}");
    }

    @Test
    void missingOrBadKeyIsRejectedBeforeAnyWork() {
        assertThatThrownBy(() -> service.issueInvoice(1L, null)).isInstanceOf(IdempotencyException.class);
        assertThatThrownBy(() -> service.issueInvoice(1L, "bad key!")).isInstanceOf(IdempotencyException.class);
        verify(renderer, never()).render(any(), any());
    }

    @Test
    void unknownVehicleIs404AndRenderFailureStoresNothing() {
        assertThatThrownBy(() -> service.issueInvoice(99L, "k")).isInstanceOf(NotFoundException.class);

        when(renderer.render(eq("invoice.ftlh"), any())).thenThrow(new ReportRenderException("boom"));
        assertThatThrownBy(() -> service.issueInvoice(1L, "k")).isInstanceOf(ReportRenderException.class);
        assertThat(db).isEmpty();                                           // зламаний документ не зберігається
    }
}
