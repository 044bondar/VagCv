package com.vagcv.garage.reporting;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GeneratedDocumentRepository extends JpaRepository<GeneratedDocument, Long> {
    Optional<GeneratedDocument> findByDocTypeAndVehicleIdAndIdemKey(String docType, Long vehicleId, String idemKey);
}
