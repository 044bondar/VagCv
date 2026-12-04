package com.vagcv.garage.reporting;

import com.vagcv.garage.audit.CurrentAuditor;
import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.exception.NotFoundException;
import com.vagcv.garage.idempotency.IdempotencyException;
import com.vagcv.garage.repository.VehicleRepository;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Документи по одному авто: картка (генерується щоразу) і рахунок (генерується ОДИН раз на ключ і зберігається). */
@Service
public class VehicleDocumentService {

    private static final Logger log = LoggerFactory.getLogger(VehicleDocumentService.class);
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9._:-]{1,100}");

    private final VehicleRepository vehicles;
    private final GeneratedDocumentRepository documents;
    private final InvoiceNumberSequence sequence;
    private final PdfRenderer renderer;
    private final ReportViewFactory views;
    private final ReportingProperties props;
    private final CurrentAuditor auditor;
    private final Clock clock;

    public VehicleDocumentService(VehicleRepository vehicles, GeneratedDocumentRepository documents,
                                  InvoiceNumberSequence sequence, PdfRenderer renderer, ReportViewFactory views,
                                  ReportingProperties props, CurrentAuditor auditor, Clock clock) {
        this.vehicles = vehicles;
        this.documents = documents;
        this.sequence = sequence;
        this.renderer = renderer;
        this.views = views;
        this.props = props;
        this.auditor = auditor;
        this.clock = clock;
    }

    /** Картка авто: безпечна для повторення, тож не зберігається. */
    public byte[] vehicleCard(Long vehicleId) {
        Vehicle vehicle = load(vehicleId);
        return renderer.render("vehicle-card.ftlh", views.card(vehicle, clock.instant(), preparedBy()));
    }

    /**
     * Рахунок з ідемпотентністю. Перший виклик з ключем: рендер -> збереження в БД -> відповідь.
     * Повтор із тим самим ключем (навіть після перезапуску програми): повертаємо збережені байти,
     * нічого не генеруємо, номер рахунку не витрачається.
     */
    public StoredDocument issueInvoice(Long vehicleId, String key) {
        validate(key);
        Vehicle vehicle = load(vehicleId);

        Optional<GeneratedDocument> existing = find(vehicleId, key);
        if (existing.isPresent()) {
            log.info("Invoice replay: vehicle={} key={} number={} (stored document returned, nothing generated)",
                    vehicleId, key, existing.get().getDocumentNumber());
            return toStored(existing.get(), true);
        }

        Instant now = clock.instant();
        String number = "INV-" + now.atZone(ZoneId.of(props.zone())).getYear() + "-" + String.format("%06d", sequence.next());
        byte[] pdf = renderer.render("invoice.ftlh", views.invoice(vehicle, number, now, preparedBy()));

        GeneratedDocument doc = new GeneratedDocument();
        doc.setDocType(GeneratedDocument.INVOICE);
        doc.setVehicleId(vehicleId);
        doc.setIdemKey(key);
        doc.setDocumentNumber(number);
        doc.setSha256(sha256(pdf));
        doc.setContent(pdf);
        try {
            documents.saveAndFlush(doc);
        } catch (DataIntegrityViolationException e) {
            // Два одночасні запити з одним ключем: переміг інший - віддаємо його документ.
            GeneratedDocument winner = find(vehicleId, key).orElseThrow(() -> e);
            log.info("Invoice race: vehicle={} key={} lost to {}", vehicleId, key, winner.getDocumentNumber());
            return toStored(winner, true);
        }
        log.info("Invoice issued: vehicle={} key={} number={} bytes={}", vehicleId, key, number, pdf.length);
        return toStored(doc, false);
    }

    private Optional<GeneratedDocument> find(Long vehicleId, String key) {
        return documents.findByDocTypeAndVehicleIdAndIdemKey(GeneratedDocument.INVOICE, vehicleId, key);
    }

    private static StoredDocument toStored(GeneratedDocument d, boolean replayed) {
        return new StoredDocument(d.getDocumentNumber(), "invoice-" + d.getDocumentNumber() + ".pdf", d.getSha256(),
                d.getContent(), replayed);
    }

    private Vehicle load(Long id) {
        return vehicles.findById(id).orElseThrow(() -> new NotFoundException("Vehicle " + id + " not found"));
    }

    private String preparedBy() {
        return auditor.current().orElse("system");
    }

    private static void validate(String key) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IdempotencyException(HttpStatus.BAD_REQUEST,
                    "Header Idempotency-Key is required: 1-100 characters from [A-Za-z0-9._:-]");
        }
    }

    static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
