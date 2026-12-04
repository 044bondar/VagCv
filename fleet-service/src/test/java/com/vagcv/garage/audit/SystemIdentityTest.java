package com.vagcv.garage.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Фоновий код отримує власну особу на час виконання і не лишає її в потоці після себе. */
class SystemIdentityTest {

    private final CurrentAuditor auditor = new CurrentAuditor();

    @AfterEach
    void clean() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void backgroundCodeSeesSystemIdentity() {
        String seen = SystemIdentity.callAs(SystemIdentity.QUARTZ_STALE_REPAIR, auditor::require);

        assertThat(seen).isEqualTo("system:stale-repair-job");
    }

    @Test
    void contextIsRestoredAfterwards_noLeak() {
        SecurityContextHolder.clearContext();

        SystemIdentity.runAs(SystemIdentity.BATCH_IMPORT, () -> assertThat(auditor.current()).contains("system:batch-import"));

        assertThat(auditor.current()).isEmpty();
    }

    @Test
    void previousUserIsRestored() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("admin_user", null, List.of()));

        SystemIdentity.runAs(SystemIdentity.QUARTZ_FLEET_SNAPSHOT, () -> { });

        assertThat(auditor.current()).contains("admin_user");
    }

    @Test
    void contextIsRestoredEvenWhenActionFails() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(() -> SystemIdentity.runAs(SystemIdentity.BATCH_IMPORT, () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(auditor.current()).isEmpty();
    }
}
