package com.tripcraft.personalization;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.trip.TripPersistence;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile({"mysql", "mysql-test"})
class TravelDnaController {
    private final TravelDna dna;
    private final TripPersistence trips;

    TravelDnaController(TravelDna dna, TripPersistence trips) {
        this.dna = dna;
        this.trips = trips;
    }

    @GetMapping("/account/travel-dna")
    String profile(@AuthenticationPrincipal AccountPrincipal actor, Model model) {
        model.addAttribute("preferenceForm", dna.preferences(actor.accountId()));
        return form(model);
    }

    @PostMapping("/account/travel-dna")
    String update(@AuthenticationPrincipal AccountPrincipal actor, @Valid @ModelAttribute PreferenceForm preferenceForm,
                  BindingResult errors, RedirectAttributes feedback, Model model) {
        if (!errors.hasErrors()) {
            try {
                dna.save(actor.accountId(), preferenceForm);
                feedback.addFlashAttribute("notice", "Travel preferences saved.");
                return "redirect:/account/travel-dna";
            } catch (IllegalArgumentException invalid) {
                errors.reject("preferences.invalid", invalid.getMessage());
            }
        }
        return form(model);
    }

    @PostMapping("/account/travel-dna/clear")
    String clear(@AuthenticationPrincipal AccountPrincipal actor, @RequestParam(required = false) Long version,
                 RedirectAttributes feedback) {
        dna.save(actor.accountId(), PreferenceForm.empty(version));
        feedback.addFlashAttribute("notice", "Travel preferences cleared.");
        return "redirect:/account/travel-dna";
    }

    @GetMapping("/trips/{id}/recommendations")
    String recommendations(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model) {
        model.addAttribute("trip", trips.detail(actor.accountId(), id));
        model.addAttribute("recommendations", dna.recommendations(actor.accountId(), id));
        return "personalization/recommendations";
    }

    @PostMapping("/trips/{id}/recommendations/{source}")
    String apply(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @PathVariable long source,
                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, RedirectAttributes feedback) {
        try {
            dna.apply(actor.accountId(), id, source, date);
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("notice", invalid.getMessage());
            return "redirect:/trips/" + id + "/recommendations";
        }
        feedback.addFlashAttribute("notice", "Activity added. Review the selected itinerary day.");
        feedback.addAttribute("day", date.toString());
        return "redirect:/trips/" + id + "/itinerary";
    }

    private static String form(Model model) {
        model.addAttribute("paces", PreferenceForm.Pace.values());
        model.addAttribute("styles", PreferenceForm.Style.values());
        model.addAttribute("budgets", PreferenceForm.Budget.values());
        model.addAttribute("diets", PreferenceForm.Dietary.values());
        model.addAttribute("categories", PreferenceForm.CATEGORIES);
        return "personalization/preferences";
    }
}
