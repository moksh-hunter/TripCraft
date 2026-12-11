package com.tripcraft.notifications;

import java.time.Instant;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Profile({"mysql", "mysql-test"})
class ReminderScheduler {
    private final Notifications notifications;
    private long next;

    ReminderScheduler(Notifications notifications) {
        this.notifications = notifications;
    }

    @Scheduled(fixedDelayString = "${tripcraft.notifications.reminder-delay-ms:300000}",
            initialDelayString = "${tripcraft.notifications.reminder-delay-ms:300000}")
    void scan() {
        next = notifications.generateReminders(next, Instant.now());
    }
}
