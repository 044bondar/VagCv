package com.vagcv.garage.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vagcv.garage.audit.CurrentAuditor;
import com.vagcv.garage.domain.VehicleStatus;
import com.vagcv.garage.repository.VehicleRepository;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FleetReportServiceTest {

    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final PdfRenderer renderer = mock(PdfRenderer.class);
    private final CurrentAuditor auditor = mock(CurrentAuditor.class);

    private FleetReportService service(int limit) {
        when(auditor.current()).thenReturn(Optional.of("admin_user"));
        return new FleetReportService(vehicles, renderer, ReportTestSupport.viewFactory(limit), ReportTestSupport.props(limit),
                auditor, Clock.fixed(ReportTestSupport.NOW, ZoneOffset.UTC));
    }

    @Test
    void overLimitFailsBeforeLoadingOrRendering() {
        when(vehicles.count()).thenReturn(201L);
        assertThatThrownBy(() -> service(200).pdf(null))
                .isInstanceOfSatisfying(ReportTooLargeException.class, e -> {
                    assertThat(e.rows()).isEqualTo(201);
                    assertThat(e.limit()).isEqualTo(200);
                });
        verify(vehicles, never()).findAllByOrderByIdAsc();
        verify(renderer, never()).render(any(), any());
    }

    @Test
    void exactlyAtLimitIsAllowed() {
        when(vehicles.count()).thenReturn(1L);
        when(vehicles.findAllByOrderByIdAsc()).thenReturn(List.of(ReportTestSupport.vehicle(1, "Audi", "A4", 1, "1000")));
        when(renderer.render(any(), any())).thenReturn(new byte[]{1});
        assertThat(service(1).pdf(null)).hasSize(1);
    }

    @Test
    void statusFilterUsesFilteredCount() {
        when(vehicles.countByStatus(VehicleStatus.SOLD)).thenReturn(500L);
        assertThatThrownBy(() -> service(200).pdf(VehicleStatus.SOLD)).isInstanceOf(ReportTooLargeException.class);
    }
}
