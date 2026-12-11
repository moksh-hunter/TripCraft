package com.tripcraft.intelligence;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.budget.SmartBudget;
import com.tripcraft.itinerary.ActivityService;
import com.tripcraft.optimization.RouteIQ;
import com.tripcraft.personalization.TravelDna;
import com.tripcraft.replanning.PlanB;
import com.tripcraft.trip.TripPersistence;
import com.tripcraft.trip.EntryPages;
import com.tripcraft.weather.PlanningWeather;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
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
@Profile({"mysql", "mysql-test"})
@RequestMapping("/trips/{id}")
class PlanningController {
    private final TripPersistence trips;
    private final SnapshotReader snapshots;
    private final Intelligence intelligence;
    private final SmartBudget budget;
    private final RouteIQ route;
    private final PlanningWeather weather;
    private final TravelDna dna;
    private final PlanB planB;
    private final ActivityService activities;
    private final ProposalTickets tickets;
    private final PlanningChanges changes;

    PlanningController(TripPersistence trips, SnapshotReader snapshots, Intelligence intelligence, SmartBudget budget,
                       RouteIQ route, PlanningWeather weather, TravelDna dna, PlanB planB,
                       ActivityService activities, ProposalTickets tickets, PlanningChanges changes) {
        this.trips = trips;
        this.snapshots = snapshots;
        this.intelligence = intelligence;
        this.budget = budget;
        this.route = route;
        this.weather = weather;
        this.dna = dna;
        this.planB = planB;
        this.activities = activities;
        this.tickets = tickets;
        this.changes = changes;
    }

    @GetMapping("/intelligence")
    String dashboard(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model) {
        var current = populate(actor.accountId(), id, model);
        var signals = weather.assess(current);
        var assessment = intelligence.assess(current, signals);
        model.addAttribute("assessment", assessment);
        model.addAttribute("forecast", budget.baseline(current.ledger(), current.reserve()));
        var day = current.stops().stream().filter(TripSnapshot.Stop::active).map(TripSnapshot.Stop::day).findFirst()
                .orElse(current.start());
        model.addAttribute("route", route.preview(current, day));
        model.addAttribute("disruption", PlanB.detected(assessment, current));
        return "planning/intelligence";
    }

    @GetMapping("/smart-budget")
    String budget(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model) {
        var current = populate(actor.accountId(), id, model);
        model.addAttribute("assumptions", new SmartBudget.Assumptions(null, null, null, null, null, null, null, null, null, null));
        model.addAttribute("baseline", budget.baseline(current.ledger(), current.reserve()));
        return "planning/budget";
    }

    @PostMapping("/smart-budget")
    String budgetPreview(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id,
                         @ModelAttribute("assumptions") SmartBudget.Assumptions assumptions, BindingResult errors,
                         HttpSession session, Model model) {
        long owner = actor.accountId();
        var access = trips.detail(owner, id);
        EntryPages.editable(access);
        var current = populate(owner, id, model);
        model.addAttribute("baseline", budget.baseline(current.ledger(), current.reserve()));
        if (!errors.hasErrors()) {
            try {
                var result = budget.preview(current.ledger(), current.reserve(), assumptions);
                model.addAttribute("simulation", result);
                if (access.isOwner() && (result.budget().compareTo(current.ledger().totals().budget()) != 0
                        || result.reserve().compareTo(current.reserve()) != 0)) {
                    model.addAttribute("ticket", tickets.issue(session, owner, current,
                            List.of(new ProposalTickets.Budget(assumptions))).getFirst());
                }
            } catch (IllegalArgumentException invalid) {
                errors.reject("planning.scenario", invalid.getMessage());
            }
        }
        return "planning/budget";
    }

    @GetMapping("/route-iq")
    String route(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        var current = populate(actor.accountId(), id, model);
        addRoute(model, current, day == null ? current.start() : day, false);
        return "planning/route";
    }

    @PostMapping("/route-iq")
    String routePreview(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day, HttpSession session) {
        long owner = actor.accountId();
        EntryPages.editable(trips.detail(owner, id));
        var current = populate(owner, id, model);
        var preview = addRoute(model, current, day, true);
        if (preview != null && preview.improved()) {
            model.addAttribute("ticket", tickets.issue(session, owner, current, List.of(new ProposalTickets.Route(day))).getFirst());
        }
        return "planning/route";
    }

    private RouteIQ.Preview addRoute(Model model, TripSnapshot current, LocalDate day, boolean preview) {
        model.addAttribute("day", day);
        model.addAttribute("stops", current.day(day));
        try {
            var result = route.preview(current, day);
            if (preview) model.addAttribute("route", result);
            return result;
        } catch (IllegalArgumentException invalid) {
            model.addAttribute("notice", invalid.getMessage());
            return null;
        }
    }

    @PostMapping("/route-iq/lock/{stop}")
    String lock(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @PathVariable long stop,
                @RequestParam long version, @RequestParam boolean locked,
                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day, RedirectAttributes feedback) {
        activities.lockRoute(actor.accountId(), id, stop, version, locked);
        feedback.addAttribute("day", day.toString());
        feedback.addFlashAttribute("notice", locked ? "Activity fixed for planning." : "Activity unlocked for planning.");
        return "redirect:/trips/" + id + "/route-iq";
    }

    @GetMapping("/plan-b")
    String planB(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, Model model) {
        var current = populate(actor.accountId(), id, model);
        addPlanB(model, current);
        return "planning/plan-b";
    }

    @PostMapping("/plan-b")
    String planBPreview(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id,
                        @ModelAttribute("report") PlanB.Report report, BindingResult errors, Model model, HttpSession session) {
        long owner = actor.accountId();
        EntryPages.editable(trips.detail(owner, id));
        var current = populate(owner, id, model);
        addPlanB(model, current);
        if (!errors.hasErrors()) {
            try {
                List<TravelDna.Recommendation> saved = current.bounded() ? dna.recommendations(owner, id) : List.of();
                var result = planB.preview(current, weather.assess(current), saved, report);
                model.addAttribute("alternative", result);
                if (!result.alternatives().isEmpty()) {
                    model.addAttribute("tickets", tickets.issue(session, owner, current, result.alternatives().stream()
                            .map(candidate -> new ProposalTickets.Alternative(result.issue(), candidate)).toList()));
                }
            } catch (IllegalArgumentException invalid) {
                errors.reject("planning.report", invalid.getMessage());
            }
        }
        return "planning/plan-b";
    }

    private static void addPlanB(Model model, TripSnapshot trip) {
        if (!model.containsAttribute("report")) model.addAttribute("report", new PlanB.Report(null, null, null));
        model.addAttribute("issues", PlanB.Issue.values());
        model.addAttribute("activities", trip.stops());
    }

    @PostMapping("/intelligence/apply")
    String apply(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @RequestParam String ticket,
                 HttpSession session, RedirectAttributes feedback) {
        long owner = actor.accountId();
        trips.detail(owner, id);
        var selection = tickets.consume(session, owner, id, ticket);
        try {
            String next = changes.apply(owner, id, selection);
            feedback.addFlashAttribute("notice", "Approved change applied.");
            return "redirect:/trips/" + id + "/" + next;
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("notice", invalid.getMessage());
            return "redirect:/trips/" + id + "/intelligence";
        }
    }

    @PostMapping("/plan-b/dismiss")
    String dismiss(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id, @RequestParam String ticket,
                   HttpSession session, RedirectAttributes feedback) {
        trips.detail(actor.accountId(), id);
        tickets.consume(session, actor.accountId(), id, ticket);
        feedback.addFlashAttribute("notice", "Preview dismissed.");
        return "redirect:/trips/" + id + "/plan-b";
    }

    private TripSnapshot populate(long owner, long id, Model model) {
        model.addAttribute("trip", trips.detail(owner, id));
        var current = snapshots.read(owner, id);
        model.addAttribute("snapshot", current);
        return current;
    }
}
