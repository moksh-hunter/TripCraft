package com.tripcraft.trip;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.account.AccountService;
import com.tripcraft.intelligence.Intelligence;
import com.tripcraft.intelligence.SnapshotReader;
import com.tripcraft.map.MapLocations;
import com.tripcraft.weather.PlanningWeather;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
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
@RequestMapping("/trips")
@Profile({"mysql", "mysql-test"})
class TripController {
    private final TripPersistence trips;
    private final AccountService accounts;
    private final MapLocations locations;
    private final SnapshotReader snapshots;
    private final Intelligence intelligence;
    private final PlanningWeather weather;

    TripController(TripPersistence trips, AccountService accounts, MapLocations locations, SnapshotReader snapshots,
                   Intelligence intelligence, PlanningWeather weather) {
        this.trips = trips;
        this.accounts = accounts;
        this.locations = locations;
        this.snapshots = snapshots;
        this.intelligence = intelligence;
        this.weather = weather;
    }

    @GetMapping
    String dashboard(@AuthenticationPrincipal AccountPrincipal actor,
                     @RequestParam(defaultValue = "false") boolean archived,
                     @RequestParam(required = false) Trip.Status status,
                     @RequestParam(defaultValue = "") String q,
                     @RequestParam(defaultValue = "START") TripPersistence.Order sort,
                     @RequestParam(defaultValue = "0") int page, Model model) {
        String search = q.strip();
        search = search.substring(0, Math.min(search.length(), 100));
        model.addAttribute("trips", trips.list(actor.accountId(), archived, status, search, sort, page));
        model.addAttribute("displayName", accounts.profile(actor.accountId()).name());
        model.addAttribute("archived", archived);
        model.addAttribute("status", status);
        model.addAttribute("q", search);
        model.addAttribute("sort", sort);
        model.addAttribute("statuses", Trip.Status.values());
        return "trip/index";
    }

    @GetMapping("/new")
    String newTrip(Model model) {
        model.addAttribute("tripForm", new TripForm("", "", "", "", null, null, null, "", null, null, false));
        return form(model, null);
    }

    @PostMapping
    String create(@AuthenticationPrincipal AccountPrincipal actor, @Valid @ModelAttribute TripForm tripForm,
                  BindingResult issues, Model model, RedirectAttributes feedback) {
        Trip.Details details = validate(tripForm, issues);
        if (issues.hasErrors()) {
            return form(model, null);
        }
        long id = trips.create(actor.accountId(), details);
        feedback.addFlashAttribute("notice", "Your trip was created.");
        return "redirect:/trips/" + id;
    }

    @GetMapping("/{id}")
    String detail(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model) {
        model.addAttribute("trip", trips.detail(actor.accountId(), id));
        var firstDay = locations.day(actor.accountId(), id, null);
        model.addAttribute("savedLocations", firstDay.pins().stream().filter(pin -> pin.point() != null).count());
        model.addAttribute("forecastLocation", firstDay.forecastPoint() != null);
        var snapshot = snapshots.read(actor.accountId(), id);
        model.addAttribute("readiness", intelligence.assess(snapshot, weather.assess(snapshot)));
        return "trip/detail";
    }

    @GetMapping("/{id}/edit")
    String edit(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model) {
        var trip = trips.detail(actor.accountId(), id);
        if (trip.archived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        model.addAttribute("tripForm", new TripForm(trip.name(), trip.destination(), trip.country(), trip.zone(),
                trip.start(), trip.end(), trip.budget().setScale(2), trip.notes(), trip.status(), trip.version(), false));
        return form(model, trip);
    }

    @PostMapping("/{id}/edit")
    String update(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id,
                  @Valid @ModelAttribute TripForm tripForm, BindingResult issues, Model model, RedirectAttributes feedback) {
        var trip = trips.detail(actor.accountId(), id);
        Trip.Details details = validate(tripForm, issues);
        if (!issues.hasErrors()) {
            try {
                trips.edit(actor.accountId(), id, tripForm.version(), details, tripForm.status(),
                        Boolean.TRUE.equals(tripForm.currencyConfirmed()));
                feedback.addFlashAttribute("notice", "Your trip was updated.");
                return "redirect:/trips/" + id;
            } catch (IllegalArgumentException invalid) {
                issues.reject("trip.update", invalid.getMessage());
            }
        }
        return form(model, trip);
    }

    @PostMapping("/{id}/duplicate")
    String duplicate(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @RequestParam Long version,
                     RedirectAttributes feedback) {
        long copy = trips.duplicate(actor.accountId(), id, version);
        feedback.addFlashAttribute("notice", "Your trip was duplicated.");
        return "redirect:/trips/" + copy;
    }

    @PostMapping("/{id}/archive")
    String archive(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @RequestParam Long version,
                   RedirectAttributes feedback) {
        trips.setArchived(actor.accountId(), id, version, true);
        feedback.addFlashAttribute("notice", "Your trip was archived.");
        return "redirect:/trips?archived=true";
    }

    @PostMapping("/{id}/restore")
    String restore(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @RequestParam Long version,
                   RedirectAttributes feedback) {
        trips.setArchived(actor.accountId(), id, version, false);
        feedback.addFlashAttribute("notice", "Your trip was restored.");
        return "redirect:/trips/" + id;
    }

    private static Trip.Details validate(TripForm form, BindingResult issues) {
        if (issues.hasErrors()) {
            return null;
        }
        try {
            return new Trip.Details(form.name(), form.destination(), form.country(), ZoneId.of(form.zone()),
                    form.start(), form.end(), form.budget(), form.notes());
        } catch (DateTimeException invalid) {
            issues.rejectValue("zone", "trip.zone", "Enter a valid IANA time zone, such as Asia/Kolkata.");
        } catch (IllegalArgumentException invalid) {
            issues.reject("trip.invalid", invalid.getMessage());
        }
        return null;
    }

    private static String form(Model model, TripPersistence.View trip) {
        model.addAttribute("trip", trip);
        if (trip != null) {
            model.addAttribute("statuses", Arrays.stream(Trip.Status.values()).filter(trip.status()::canBecome).toList());
        }
        return "trip/form";
    }

    record TripForm(@NotBlank @Size(max = 120) String name, @NotBlank @Size(max = 150) String destination,
                    @NotBlank @Size(min = 2, max = 2) String country, @NotBlank @Size(max = 64) String zone,
                    @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
                    @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
                    @NotNull @DecimalMin("0") @Digits(integer = 15, fraction = 2) BigDecimal budget,
                    @Size(max = 2000) String notes, Trip.Status status, Long version, Boolean currencyConfirmed) {
    }
}
