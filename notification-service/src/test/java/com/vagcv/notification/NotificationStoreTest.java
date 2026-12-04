package com.vagcv.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.vagcv.common.dto.NotificationMessage;
import org.junit.jupiter.api.Test;

class NotificationStoreTest {

    private final NotificationStore store = new NotificationStore();

    @Test
    void storesAcceptedMessages() {
        store.accept(new NotificationMessage("mechanic_user", "Car ready", "Golf is ready for sale"));

        assertThat(store.all()).hasSize(1);
        assertThat(store.all().get(0).subject()).isEqualTo("Car ready");
    }

    @Test
    void rejectsMessageWithoutRecipient() {
        assertThatThrownBy(() -> store.accept(new NotificationMessage(" ", "subject", "body")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(store.all()).isEmpty();
    }
}
