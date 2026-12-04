package com.vagcv.garage.repository;

import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.domain.VehicleStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    Optional<Vehicle> findByVin(String vin);

    boolean existsByVin(String vin);

    boolean existsByVinAndIdNot(String vin, Long id);

    List<Vehicle> findByStatus(VehicleStatus status);

    long countByStatus(VehicleStatus status);

    List<Vehicle> findAllByOrderByIdAsc();

    List<Vehicle> findByStatusOrderByIdAsc(VehicleStatus status);
}
