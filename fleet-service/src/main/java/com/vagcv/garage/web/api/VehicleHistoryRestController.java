package com.vagcv.garage.web.api;

import com.vagcv.garage.exception.NotFoundException;
import com.vagcv.garage.history.VehicleHistoryService;
import com.vagcv.garage.history.VehicleRevisionDto;
import com.vagcv.garage.history.VehicleVersionDto;
import com.vagcv.garage.history.VehicleVersionRepository;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** ЛР 11: історія змін авто. Тільки ADMIN (/api/admin/** у SecurityFilterChain + @PreAuthorize у сервісі). */
@RestController
@RequestMapping("/api/admin/vehicles/{id}")
@RequiredArgsConstructor
public class VehicleHistoryRestController {

    private final VehicleHistoryService history;
    private final VehicleVersionRepository versions;

    /** Hibernate Envers: усі версії, автор і час кожної. */
    @GetMapping("/history")
    public List<VehicleRevisionDto> history(@PathVariable Long id) {
        return history.history(id);
    }

    /** Бонус: версії, записані тригером БД. */
    @GetMapping("/db-versions")
    public List<VehicleVersionDto> dbVersions(@PathVariable Long id) {
        return versions.findAll(id);
    }

    /** Бонус: стан авто на момент ?at=2026-12-04T10:00:00Z (функція БД fn_vehicle_at). */
    @GetMapping("/db-versions/at")
    public VehicleVersionDto dbVersionAt(@PathVariable Long id, @RequestParam OffsetDateTime at) {
        return versions.findAt(id, at).orElseThrow(() -> new NotFoundException(
                "Vehicle " + id + " had no version at " + at));
    }
}
