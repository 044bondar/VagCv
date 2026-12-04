package com.vagcv.garage.audit;

import java.util.Optional;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Хто автор зміни - з SecurityContext (для JWT це preferred_username із Keycloak).
 *
 * Політика "нема користувача": fail-closed. Якщо автентифікованого користувача немає (порожній контекст
 * або anonymous), {@link #getCurrentAuditor()} кидає {@link MissingAuditorException}, транзакція відкочується,
 * і поля created_by/updated_by (NOT NULL) ніколи не лишаються порожніми. Фонові процеси (Quartz, Batch)
 * мають власну явну особу: {@link SystemIdentity}.
 */
@Component
public class CurrentAuditor implements AuditorAware<String> {

    @Override
    public Optional<String> getCurrentAuditor() {
        return Optional.of(require());
    }

    /** @return ім'я поточного користувача або виняток, якщо його немає. */
    public String require() {
        return current().orElseThrow(MissingAuditorException::new);
    }

    /** Те саме, але без винятку - для місць, де відсутність користувача допустима (напр. запис ревізії). */
    public Optional<String> current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        String name = auth.getName();
        return (name == null || name.isBlank()) ? Optional.empty() : Optional.of(name);
    }
}
