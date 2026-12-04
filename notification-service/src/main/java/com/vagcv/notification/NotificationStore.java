package com.vagcv.notification;

import com.vagcv.common.dto.NotificationMessage;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Service;

/** Проста реалізація "відправлення": зберігає повідомлення в пам'яті (у ЛР 8 тут з'явиться брокер повідомлень). */
@Service
public class NotificationStore {

    private final List<NotificationMessage> messages = new CopyOnWriteArrayList<>();

    public void accept(NotificationMessage message) {
        if (message == null || isBlank(message.recipient()) || isBlank(message.subject())) {
            throw new IllegalArgumentException("recipient and subject are required");
        }
        messages.add(message);
    }

    public List<NotificationMessage> all() {
        return List.copyOf(messages);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
