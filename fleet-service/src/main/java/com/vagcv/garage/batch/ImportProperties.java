package com.vagcv.garage.batch;

import jakarta.validation.constraints.Min;
import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** garage.import.* з application.yml. Жодних "магічних" чисел у коді job-а. */
@Validated
@ConfigurationProperties("garage.import")
public record ImportProperties(
        /* Єдина тека, з якої дозволено читати CSV. */
        @DefaultValue("./import-data") Path directory,
        /* Розмір chunk: стільки рядків читається/обробляється/записується в одній транзакції. */
        @DefaultValue("5") @Min(1) int chunkSize,
        /* Скільки "поганих" рядків можна пропустити; на (limit+1)-му крок падає (FAILED). */
        @DefaultValue("3") @Min(0) int skipLimit) {
}
