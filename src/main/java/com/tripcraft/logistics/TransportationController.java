package com.tripcraft.logistics;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.trip.EntryPages;
import com.tripcraft.trip.TripPersistence;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/trips/{tripId}/transportation")
@Profile({"mysql", "mysql-test"})
class TransportationController {
    private final LogisticsService logistics;
    private final TripPersistence trips;

    TransportationController(LogisticsService logistics, TripPersistence trips) {
        this.logistics = logistics;
        this.trips = trips;
    }

    @ModelAttribute(value = "trip", binding = false)
    TripPersistence.View trip(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long tripId) {
        return trips.detail(actor.accountId(), tripId);
    }

    @GetMapping
    String list(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip, Model model) {
        model.addAttribute("journeys", logistics.journeys(actor.accountId(), trip.id()));
        return "logistics/journeys";
    }

    @GetMapping("/new")
    String newEntry(@ModelAttribute("trip") TripPersistence.View trip, Model model) {
        EntryPages.editable(trip);
        model.addAttribute("journeyForm", JourneyForm.blank(trip.zone()));
        return form(model, null);
    }

    @GetMapping("/{id}/edit")
    String edit(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                @PathVariable long id, Model model) {
        EntryPages.editable(trip);
        model.addAttribute("journeyForm", logistics.journey(actor.accountId(), trip.id(), id));
        return form(model, id);
    }

    @PostMapping({"", "/{id}/edit"})
    String save(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                @PathVariable(required = false) Long id, @Valid @ModelAttribute JourneyForm journeyForm,
                BindingResult issues, Model model, RedirectAttributes feedback) {
        EntryPages.editable(trip);
        if (id != null) {
            logistics.journey(actor.accountId(), trip.id(), id);
        }
        if (!issues.hasErrors()) {
            try {
                logistics.saveJourney(actor.accountId(), trip.id(), id, journeyForm);
                feedback.addFlashAttribute("notice", "Journey saved.");
                return redirect(trip);
            } catch (IllegalArgumentException invalid) {
                issues.reject("journey.invalid", invalid.getMessage());
            }
        }
        return form(model, id);
    }

    @GetMapping("/{id}/remove")
    String confirm(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                   @PathVariable long id, Model model) {
        var draft = logistics.journey(actor.accountId(), trip.id(), id);
        return EntryPages.confirm(model, trip, "transportation", id, draft.version(), draft.origin() + " → " + draft.destination());
    }

    @PostMapping("/{id}/remove")
    String remove(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                  @PathVariable long id, @RequestParam long version, RedirectAttributes feedback) {
        logistics.removeJourney(actor.accountId(), trip.id(), id, version);
        feedback.addFlashAttribute("notice", "Journey removed.");
        return redirect(trip);
    }

    private static String redirect(TripPersistence.View trip) {
        return "redirect:/trips/" + trip.id() + "/transportation";
    }

    private static String form(Model model, Long id) {
        model.addAttribute("entryId", id);
        model.addAttribute("modes", Transportation.Mode.values());
        model.addAttribute("states", BookingState.values());
        return "logistics/journey-form";
    }
}
