package com.vagcv.garage.reporting;

import com.vagcv.garage.audit.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Збережений згенерований документ (ЛР 12, п.7-8). Байти PDF лежать у БД (bytea), тож переживають
 * перезапуск програми. Унікальність (doc_type, vehicle_id, idem_key) = ідемпотентність: той самий ключ
 * завжди віддає ТОЙ САМИЙ документ (той самий номер, час і SHA-256), а не новий.
 */
@Entity
@Table(name = "generated_documents")
@Getter
@Setter
public class GeneratedDocument extends AuditableEntity {

    public static final String INVOICE = "INVOICE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "doc_type", nullable = false, length = 30)
    private String docType;

    /** Без FK: виданий рахунок лишається в архіві, навіть якщо авто пізніше видалили. */
    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    @Column(name = "idem_key", nullable = false, length = 100)
    private String idemKey;

    @Column(name = "document_number", nullable = false, length = 40)
    private String documentNumber;

    @Column(name = "sha256", nullable = false, length = 64)
    private String sha256;

    @Column(name = "content", nullable = false)
    private byte[] content;
}
