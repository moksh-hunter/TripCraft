package com.tripcraft.account;

import com.tripcraft.notifications.Notifications;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
@Profile({"mysql", "mysql-test"})
class WorkspaceNavigation {
    private final Notifications notifications;

    WorkspaceNavigation(Notifications notifications) {
        this.notifications = notifications;
    }

    @ModelAttribute("workspaceAvailable")
    boolean available() { return true; }

    @ModelAttribute("workspaceSignedIn")
    boolean signedIn(@AuthenticationPrincipal AccountPrincipal actor) { return actor != null; }

    @ModelAttribute("unreadNotifications")
    long unread(@AuthenticationPrincipal AccountPrincipal actor) {
        return actor == null ? 0 : notifications.unread(actor.accountId());
    }
}
