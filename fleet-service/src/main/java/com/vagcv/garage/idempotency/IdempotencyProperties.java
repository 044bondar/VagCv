package com.vagcv.garage.idempotency;

import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** idempotency.ttl - скільки зберігаються ключі; після цього їх видаляє запланований purge-метод. */
@Component
@ConfigurationProperties(prefix = "idempotency")
@Getter
@Setter
public class IdempotencyProperties {
    private Duration ttl = Duration.ofHours(24);
}
