package com.vagcv.garage.reporting;

import com.vagcv.garage.audit.CurrentAuditor;
import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.domain.VehicleStatus;
import com.vagcv.garage.repository.VehicleRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/** Адміністративний PDF-звіт по автопарку з лімітом рядків. */
@Service
public class FleetReportService {

    private final VehicleRepository vehicles;
    private final PdfRenderer renderer;
    private final ReportViewFactory views;
    private final ReportingProperties props;
    private final CurrentAuditor auditor;
    private final Clock clock;

    public FleetReportService(VehicleRepository vehicles, PdfRenderer renderer, ReportViewFactory views,
                              ReportingProperties props, CurrentAuditor auditor, Clock clock) {
        this.vehicles = vehicles;
        this.renderer = renderer;
        this.views = views;
        this.props = props;
        this.auditor = auditor;
        this.clock = clock;
    }

    /** @param status необов'язковий відбір за статусом */
    public byte[] pdf(VehicleStatus status) {
        long count = status == null ? vehicles.count() : vehicles.countByStatus(status);
        if (count > props.maxReportRows()) {
            throw new ReportTooLargeException(count, props.maxReportRows());      // до будь-якого читання й рендеру
        }
        List<Vehicle> list = status == null ? vehicles.findAllByOrderByIdAsc() : vehicles.findByStatusOrderByIdAsc(status);
        if (list.size() > props.maxReportRows()) {                                // рядків додалося між count і select
            throw new ReportTooLargeException(list.size(), props.maxReportRows());
        }
        FleetReportView view = views.fleetReport(list, status, clock.instant(), auditor.current().orElse("system"));
        return renderer.render("fleet-report.ftlh", view);
    }
}
