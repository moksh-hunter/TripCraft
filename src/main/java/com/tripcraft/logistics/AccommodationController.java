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
@RequestMapping("/trips/{tripId}/accommodation")
@Profile({"mysql", "mysql-test"})
class AccommodationController {
    private final LogisticsService logistics;
    private final TripPersistence trips;

    AccommodationController(LogisticsService logistics, TripPersistence trips) {
        this.logistics = logistics;
        this.trips = trips;
    }

    @ModelAttribute(value = "trip", binding = false)
    TripPersistence.View trip(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long tripId) {
        return trips.detail(actor.accountId(), tripId);
    }

    @GetMapping
    String list(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip, Model model) {
        model.addAttribute("stays", logistics.stays(actor.accountId(), trip.id()));
        return "logistics/stays";
    }

    @GetMapping("/new")
    String newEntry(@ModelAttribute("trip") TripPersistence.View trip, Model model) {
        EntryPages.editable(trip);
        model.addAttribute("stayForm", StayForm.blank(trip.start()));
        return form(model, null);
    }

    @GetMapping("/{id}/edit")
    String edit(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                @PathVariable long id, Model model) {
        EntryPages.editable(trip);
        model.addAttribute("stayForm", logistics.stay(actor.accountId(), trip.id(), id));
        return form(model, id);
    }

    @PostMapping({"", "/{id}/edit"})
    String save(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                @PathVariable(required = false) Long id, @Valid @ModelAttribute StayForm stayForm,
                BindingResult issues, Model model, RedirectAttributes feedback) {
        EntryPages.editable(trip);
        if (id != null) {
            logistics.stay(actor.accountId(), trip.id(), id);
        }
        if (!issues.hasErrors()) {
            try {
                logistics.saveStay(actor.accountId(), trip.id(), id, stayForm);
                feedback.addFlashAttribute("notice", "Stay saved.");
                return redirect(trip);
            } catch (IllegalArgumentException invalid) {
                issues.reject("stay.invalid", invalid.getMessage());
            }
        }
        return form(model, id);
    }

    @GetMapping("/{id}/remove")
    String confirm(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                   @PathVariable long id, Model model) {
        var draft = logistics.stay(actor.accountId(), trip.id(), id);
        return EntryPages.confirm(model, trip, "accommodation", id, draft.version(), draft.title());
    }

    @PostMapping("/{id}/remove")
    String remove(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                  @PathVariable long id, @RequestParam long version, RedirectAttributes feedback) {
        logistics.removeStay(actor.accountId(), trip.id(), id, version);
        feedback.addFlashAttribute("notice", "Stay removed.");
        return redirect(trip);
    }

    private static String redirect(TripPersistence.View trip) {
        return "redirect:/trips/" + trip.id() + "/accommodation";
    }

    private static String form(Model model, Long id) {
        model.addAttribute("entryId", id);
        model.addAttribute("kinds", Accommodation.Kind.values());
        model.addAttribute("states", BookingState.values());
        return "logistics/stay-form";
    }
}
