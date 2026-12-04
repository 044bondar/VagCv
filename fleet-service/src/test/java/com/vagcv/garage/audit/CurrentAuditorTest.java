package com.vagcv.garage.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** П.2-3: автор береться з SecurityContext; без користувача - чітка відмова, а не порожнє поле. */
class CurrentAuditorTest {

    private final CurrentAuditor auditor = new CurrentAuditor();

    @AfterEach
    void clean() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void usesNameOfAuthenticatedUser() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("mechanic_user", null, List.of()));

        assertThat(auditor.getCurrentAuditor()).contains("mechanic_user");
    }

    @Test
    void noUserAtAll_isRejected() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(auditor::getCurrentAuditor)
                .isInstanceOf(MissingAuditorException.class)
                .hasMessageContaining("No authenticated user");
        assertThat(auditor.current()).isEmpty();
    }

    @Test
    void anonymousIsNotAnAuthor() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        assertThatThrownBy(auditor::require).isInstanceOf(MissingAuditorException.class);
    }

    @Test
    void notAuthenticatedTokenIsNotAnAuthor() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.unauthenticated("someone", "pw"));

        assertThat(auditor.current()).isEmpty();
    }
}
