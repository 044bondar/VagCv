package com.vagcv.garage.web.api;

import com.vagcv.garage.batch.ImportLaunchResponse;
import com.vagcv.garage.batch.ImportStatusDto;
import com.vagcv.garage.batch.VehicleImportService;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** ЛР 11: запуск імпорту CSV та статус. /api/admin/** - лише ADMIN. */
@RestController
@RequestMapping("/api/admin/imports")
@RequiredArgsConstructor
public class ImportRestController {

    private final VehicleImportService service;

    /** 202 Accepted: запуск прийнято, job працює у фоні. Прогрес - GET /api/admin/imports/{executionId}. */
    @PostMapping("/vehicles")
    public ResponseEntity<ImportLaunchResponse> launch(@RequestParam("file") String file,
                                                       @RequestParam(name = "rerun", defaultValue = "false") boolean rerun) {
        ImportLaunchResponse response = service.launch(file, rerun);
        return ResponseEntity.accepted().location(URI.create(response.statusUrl())).body(response);
    }

    @GetMapping("/{executionId}")
    public ImportStatusDto status(@PathVariable long executionId) {
        return service.status(executionId);
    }
}
