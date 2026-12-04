package com.vagcv.garage.web.api;

import com.vagcv.garage.dto.VehicleRequestDto;
import com.vagcv.garage.dto.VehicleResponseDto;
import com.vagcv.garage.idempotency.IdempotencyService;
import com.vagcv.garage.service.VehicleService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vehicles")
@RequiredArgsConstructor
public class VehicleRestController {

    private final VehicleService service;
    private final IdempotencyService idempotency;

    @GetMapping
    public List<VehicleResponseDto> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public VehicleResponseDto get(@PathVariable Long id) {
        return service.findById(id);
    }

    /**
     * ЛР 10: створення авто з необов'язковим заголовком Idempotency-Key.
     * З ключем повторний запит (того ж користувача) отримує ту саму відповідь 201, а авто вдруге не створюється;
     * відповідь-повтор позначена заголовком Idempotent-Replayed: true. Без ключа - звичайна поведінка.
     */
    @PostMapping
    public ResponseEntity<VehicleResponseDto> create(@Valid @RequestBody VehicleRequestDto request, Authentication auth,
                                                     @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        var result = idempotency.execute(auth.getName(), idempotencyKey, request, VehicleResponseDto.class,
                HttpStatus.CREATED.value(), () -> service.create(request, auth.getName()));
        ResponseEntity.BodyBuilder response = ResponseEntity.status(result.status());
        if (result.replayed()) {
            response.header("Idempotent-Replayed", "true");
        }
        return response.body(result.body());
    }

    @PutMapping("/{id}")
    public VehicleResponseDto update(@PathVariable Long id, @Valid @RequestBody VehicleRequestDto request,
                                     Authentication auth) {
        return service.update(id, request, auth.getName());
    }

    @PostMapping("/{id}/ready-for-sale")
    public VehicleResponseDto markReadyForSale(@PathVariable Long id, Authentication auth) {
        return service.markReadyForSale(id, auth.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);     // @PreAuthorize("hasRole('ADMIN')") усередині сервісу
    }
}
