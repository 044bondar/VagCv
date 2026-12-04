package com.vagcv.garage.web.api;

import com.vagcv.garage.domain.VehicleStatus;
import com.vagcv.garage.reporting.FleetCsvExporter;
import com.vagcv.garage.reporting.FleetReportService;
import com.vagcv.garage.reporting.StoredDocument;
import com.vagcv.garage.reporting.VehicleDocumentService;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** ЛР 12: PDF-документи та експорт. Документ формується повністю в пам'яті - при помилці йде ProblemDetail, а не файл. */
@RestController
@RequiredArgsConstructor
public class ReportRestController {

    private final VehicleDocumentService documents;
    private final FleetReportService fleetReport;
    private final FleetCsvExporter csv;
    private final Clock clock;

    @GetMapping("/api/vehicles/{id}/card.pdf")
    public ResponseEntity<byte[]> card(@PathVariable Long id) {
        return pdf(HttpStatus.OK, "vehicle-" + id + "-card.pdf").body(documents.vehicleCard(id));
    }

    /** Рахунок: перший виклик з ключем - 201 і генерація; повтор (в т.ч. після перезапуску) - 200 і збережений файл. */
    @PostMapping("/api/vehicles/{id}/invoice")
    public ResponseEntity<byte[]> invoice(@PathVariable Long id,
                                          @RequestHeader(name = "Idempotency-Key", required = false) String key) {
        StoredDocument doc = documents.issueInvoice(id, key);
        return pdf(doc.replayed() ? HttpStatus.OK : HttpStatus.CREATED, doc.fileName())
                .header("X-Document-Replayed", String.valueOf(doc.replayed()))
                .header("X-Document-Sha256", doc.sha256())
                .header("X-Invoice-Number", doc.number())
                .body(doc.content());
    }

    @GetMapping("/api/admin/reports/vehicles.pdf")
    public ResponseEntity<byte[]> fleetPdf(@RequestParam(required = false) VehicleStatus status) {
        return pdf(HttpStatus.OK, "fleet-report.pdf").body(fleetReport.pdf(status));
    }

    @GetMapping("/api/admin/reports/vehicles.csv")
    public ResponseEntity<StreamingResponseBody> fleetCsv(@RequestParam(required = false) VehicleStatus status) {
        StreamingResponseBody body = out -> csv.write(out, status);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("fleet-" + clock.instant().toEpochMilli() + ".csv").build().toString())
                .body(body);
    }

    private static ResponseEntity.BodyBuilder pdf(HttpStatus status, String fileName) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(fileName).build().toString());
    }
}
