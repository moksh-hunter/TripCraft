package com.tripcraft.assistant;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.trip.TripScope;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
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
@Profile({"mysql", "mysql-test"})
@RequestMapping("/trips/{id}/assistant")
class AssistantController {
    private final TripScope scope;
    private final AssistantTools tools;
    private final ObjectProvider<AssistantModel> modelProvider;

    AssistantController(TripScope scope, AssistantTools tools, ObjectProvider<AssistantModel> modelProvider) {
        this.scope = scope;
        this.tools = tools;
        this.modelProvider = modelProvider;
    }

    @GetMapping
    String page(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model,
                HttpServletResponse response) {
        context(actor, id, model, response);
        return "assistant/index";
    }

    @PostMapping
    String ask(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @RequestParam String question,
               @RequestParam(required = false) LocalDate day, Model model, HttpServletResponse response) {
        context(actor, id, model, response);
        String trimmed = question.strip();
        if (trimmed.isBlank() || trimmed.length() > 400) {
            model.addAttribute("problem", "Enter a question between 1 and 400 characters.");
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return "assistant/index";
        }
        model.addAttribute("question", trimmed);
        if (day != null) model.addAttribute("day", day);
        var local = modelProvider.getIfAvailable();
        Optional<AssistantModel.Topic> modelTopic = local == null ? Optional.empty() : local.select(trimmed);
        var topic = modelTopic.orElseGet(() -> rule(trimmed));
        var answer = tools.read(actor.accountId(), id, topic, day);
        model.addAttribute("mode", modelTopic.isPresent() ? "Local model routing · verified TripCraft data"
                : local == null ? "Rule-based assistance" : "Rule-based assistance · local model unavailable or no valid tool returned");
        model.addAttribute("answer", answer);
        return "assistant/index";
    }

    private void context(AccountPrincipal actor, long id, Model model, HttpServletResponse response) {
        var trip = scope.read(actor.accountId(), id);
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("trip", trip);
        model.addAttribute("day", trip.getStartDate());
        model.addAttribute("mode", modelProvider.getIfAvailable() == null ? "Rule-based assistance" : "Optional local model enabled");
    }

    static AssistantModel.Topic rule(String question) {
        String text = question.toLowerCase(Locale.ROOT);
        if (text.contains("owes") || text.contains("repay") || text.contains("settlement")) return AssistantModel.Topic.GROUP;
        if (text.contains("weather") || text.contains("forecast affect")) return AssistantModel.Topic.WEATHER;
        if (text.contains("conflict") || text.contains("overlap")) return AssistantModel.Topic.CONFLICTS;
        if (text.contains("readiness") || text.contains("ready")) return AssistantModel.Topic.READINESS;
        if (text.contains("route") || text.contains("optim")) return AssistantModel.Topic.ROUTE;
        if (text.contains("plan b") || text.contains("alternative") || text.contains("cancelled")) return AssistantModel.Topic.ALTERNATIVES;
        if (text.contains("preference") || text.contains("interest")) return AssistantModel.Topic.PREFERENCES;
        if (text.contains("project") || text.contains("reduce") || text.contains("accommodation cost")
                || text.contains("increase") || text.contains("scenario")) return AssistantModel.Topic.SCENARIO;
        if (text.contains("budget") || text.contains("spent") || text.contains("expense") || text.contains("money")) return AssistantModel.Topic.BUDGET;
        if (text.contains("itinerary") || text.contains("activities") || text.contains("schedule")) return AssistantModel.Topic.ITINERARY;
        return null;
    }
}
