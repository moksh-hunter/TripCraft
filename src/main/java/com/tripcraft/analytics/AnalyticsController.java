package com.tripcraft.analytics;

import com.tripcraft.account.AccountPrincipal;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@Profile({"mysql", "mysql-test"})
class AnalyticsController {
    private final TravelAnalytics analytics;

    AnalyticsController(TravelAnalytics analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/trips/analytics")
    String dashboard(@AuthenticationPrincipal AccountPrincipal account,
                     @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
                     @RequestParam(required = false) Long trip, @RequestParam(defaultValue = "0") int page,
                     Model model, HttpServletResponse response) {
        LocalDate first = from == null ? LocalDate.now().minusDays(180) : from;
        LocalDate last = to == null ? LocalDate.now().plusDays(90) : to;
        int current = Math.max(0, Math.min(10000, page));
        var dashboard = analytics.dashboard(account.accountId(), first, last, trip, current);
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("dashboard", dashboard);
        model.addAttribute("from", first);
        model.addAttribute("to", last);
        model.addAttribute("selected", trip);
        model.addAttribute("page", current);
        model.addAttribute("pageTrips", dashboard.trips().stream().limit(12).toList());
        return "analytics/dashboard";
    }
}
