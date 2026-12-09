package com.tripcraft.itinerary;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.trip.EntryPages;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/trips/{tripId}/itinerary")
@Profile({"mysql", "mysql-test"})
class ActivityController {
    private final ActivityService activities;
    private final TripPersistence trips;

    ActivityController(ActivityService activities, TripPersistence trips) {
        this.activities = activities;
        this.trips = trips;
    }

    @ModelAttribute(value = "trip", binding = false)
    TripPersistence.View trip(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long tripId) {
        return trips.detail(actor.accountId(), tripId);
    }

    @GetMapping
    String itinerary(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day, Model model) {
        try {
            model.addAttribute("day", activities.day(actor.accountId(), trip.id(), day));
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return "itinerary/index";
    }

    @GetMapping("/new")
    String newActivity(@ModelAttribute("trip") TripPersistence.View trip,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day, Model model) {
        EntryPages.editable(trip);
        LocalDate selected = day == null ? trip.start() : day;
        if (selected.isBefore(trip.start()) || selected.isAfter(trip.end())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        model.addAttribute("activityForm", ActivityForm.blank(selected));
        return form(model, null);
    }

    @GetMapping("/{id}/edit")
    String edit(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                @PathVariable long id, Model model) {
        EntryPages.editable(trip);
        model.addAttribute("activityForm", activities.editForm(actor.accountId(), trip.id(), id));
        return form(model, id);
    }

    @PostMapping({"", "/{id}/edit"})
    String save(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                @PathVariable(required = false) Long id, @Valid @ModelAttribute ActivityForm activityForm,
                BindingResult issues, Model model, RedirectAttributes feedback) {
        EntryPages.editable(trip);
        if (id != null) {
            activities.editForm(actor.accountId(), trip.id(), id);
        }
        if (!issues.hasErrors()) {
            try {
                activities.save(actor.accountId(), trip.id(), id, activityForm);
                feedback.addFlashAttribute("notice", "Activity saved.");
                return redirect(trip.id(), activityForm.day(), feedback);
            } catch (IllegalArgumentException invalid) {
                issues.reject("activity.invalid", invalid.getMessage());
            }
        }
        return form(model, id);
    }

    @GetMapping("/{id}/remove")
    String confirm(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                   @PathVariable long id, Model model) {
        var form = activities.editForm(actor.accountId(), trip.id(), id);
        return EntryPages.confirm(model, trip, "itinerary", id, form.version(), form.title());
    }

    @PostMapping("/{id}/remove")
    String remove(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                  @PathVariable long id, @RequestParam long version, RedirectAttributes feedback) {
        var day = activities.remove(actor.accountId(), trip.id(), id, version);
        feedback.addFlashAttribute("notice", "Activity removed.");
        return redirect(trip.id(), day, feedback);
    }

    @PostMapping("/{id}/reorder")
    String reorder(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                   @PathVariable long id, @RequestParam long version, @RequestParam ActivityService.Direction direction,
                   RedirectAttributes feedback) {
        return redirect(trip.id(), activities.move(actor.accountId(), trip.id(), id, version, direction), feedback);
    }

    private static String redirect(long trip, LocalDate day, RedirectAttributes feedback) {
        feedback.addAttribute("day", day.toString());
        return "redirect:/trips/" + trip + "/itinerary";
    }

    private static String form(Model model, Long id) {
        model.addAttribute("entryId", id);
        model.addAttribute("categories", Activity.Category.values());
        model.addAttribute("priorities", Activity.Priority.values());
        model.addAttribute("states", Activity.State.values());
        return "itinerary/form";
    }
}
