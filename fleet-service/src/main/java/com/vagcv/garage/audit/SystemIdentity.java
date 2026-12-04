package com.vagcv.garage.audit;

import java.util.List;
import java.util.function.Supplier;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Явна "особа" для коду без HTTP-запиту (Quartz-jobs, Spring Batch). Виставляє SecurityContext
 * лише на час виконання і ЗАВЖДИ повертає попередній стан - потік пулу не "забуває" чужу особу.
 */
public final class SystemIdentity {

    public static final String QUARTZ_STALE_REPAIR = "system:stale-repair-job";
    public static final String QUARTZ_FLEET_SNAPSHOT = "system:fleet-snapshot-job";
    public static final String BATCH_IMPORT = "system:batch-import";

    private SystemIdentity() {
    }

    public static void runAs(String identity, Runnable action) {
        callAs(identity, () -> {
            action.run();
            return null;
        });
    }

    public static <T> T callAs(String identity, Supplier<T> action) {
        SecurityContext previous = SecurityContextHolder.getContext();
        try {
            SecurityContextHolder.setContext(contextOf(identity));
            return action.get();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    /** Новий контекст з автентифікованою системною особою (для listener-ів Batch, де потрібні окремі begin/end). */
    public static SecurityContext contextOf(String identity) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                identity, null, List.of(new SimpleGrantedAuthority("ROLE_SYSTEM"))));
        return context;
    }
}
