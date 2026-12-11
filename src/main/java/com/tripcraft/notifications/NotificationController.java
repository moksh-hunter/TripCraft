package com.tripcraft.notifications;

import com.tripcraft.account.AccountPrincipal;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/notifications")
@Profile({"mysql", "mysql-test"})
class NotificationController {
    private final Notifications inbox;

    NotificationController(Notifications inbox) {
        this.inbox = inbox;
    }

    @GetMapping
    String list(@AuthenticationPrincipal AccountPrincipal actor, @RequestParam(defaultValue = "ALL") Notifications.Filter filter,
                @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("notifications", inbox.list(actor.accountId(), filter, page));
        model.addAttribute("filter", filter);
        model.addAttribute("filters", Notifications.Filter.values());
        model.addAttribute("page", Math.clamp(page, 0, 1000));
        return "collaboration/notifications";
    }

    @PostMapping("/{id}/read")
    String mark(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id,
                @RequestParam(defaultValue = "true") boolean read) {
        inbox.mark(actor.accountId(), id, read);
        return "redirect:/notifications";
    }

    @PostMapping("/read-all")
    String readAll(@AuthenticationPrincipal AccountPrincipal actor) {
        inbox.markAll(actor.accountId());
        return "redirect:/notifications";
    }
}
