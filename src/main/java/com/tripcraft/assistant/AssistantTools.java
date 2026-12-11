package com.tripcraft.assistant;

import com.tripcraft.budget.BudgetLedger;
import com.tripcraft.budget.SmartBudget;
import com.tripcraft.intelligence.Intelligence;
import com.tripcraft.intelligence.SnapshotReader;
import com.tripcraft.intelligence.TripSnapshot;
import com.tripcraft.optimization.RouteIQ;
import com.tripcraft.replanning.PlanB;
import com.tripcraft.settlement.Settlements;
import com.tripcraft.weather.PlanningWeather;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile({"mysql", "mysql-test"})
class AssistantTools {
    record Answer(String heading, List<String> facts, String link, String linkText) { }
    private final SnapshotReader snapshots;
    private final Intelligence intelligence;
    private final SmartBudget budget;
    private final RouteIQ route;
    private final PlanB planB;
    private final PlanningWeather weather;
    private final Settlements settlements;

    AssistantTools(SnapshotReader snapshots, Intelligence intelligence, SmartBudget budget, RouteIQ route,
                   PlanB planB, PlanningWeather weather, Settlements settlements) {
        this.snapshots = snapshots;
        this.intelligence = intelligence;
        this.budget = budget;
        this.route = route;
        this.planB = planB;
        this.weather = weather;
        this.settlements = settlements;
    }

    Answer read(long account, long trip, AssistantModel.Topic topic, LocalDate selectedDay) {
        TripSnapshot data = snapshots.read(account, trip);
        LocalDate day = selectedDay == null ? data.start() : selectedDay;
        if (day.isBefore(data.start()) || day.isAfter(data.end())) {
            return new Answer("Choose a date on this trip", List.of(data.start() + " to " + data.end()),
                    "itinerary", "Open itinerary");
        }
        if (topic == null) {
            return new Answer("What I can look up", List.of("Ask about saved budgets, itinerary, conflicts, readiness, "
                    + "forecast evidence, routes, group balances, or Plan B."), "intelligence", "Open TripCraft Intelligence");
        }
        return switch (topic) {
            case BUDGET -> spending(data);
            case READINESS, CONFLICTS -> readiness(data, topic == AssistantModel.Topic.CONFLICTS);
            case ITINERARY -> itinerary(data, day);
            case SCENARIO -> scenario(data);
            case ROUTE -> route(data, day);
            case WEATHER -> weather(data);
            case PREFERENCES -> preferences(data);
            case GROUP -> group(account, data);
            case ALTERNATIVES -> alternatives(data);
        };
    }

    private Answer spending(TripSnapshot data) {
        var total = data.ledger().totals();
        List<String> rows = new ArrayList<>(List.of("Budget " + money(data, total.budget()) + " · Actual spending "
                + money(data, total.actual()) + " · Remaining " + money(data, total.remaining()),
                "Estimated spending " + money(data, total.estimated()) + " · Planned headroom " + money(data, total.headroom())));
        for (var category : BudgetLedger.Category.values()) {
            var row = data.ledger().line(category);
            if (row.actual().signum() > 0) rows.add(category.name() + " recorded " + money(data, row.actual()));
        }
        return new Answer("Saved budget and expenses", List.copyOf(rows), "budget", "Open budget ledger");
    }

    private Answer readiness(TripSnapshot data, boolean conflictsOnly) {
        var assessment = intelligence.assess(data, weather.assess(data));
        List<String> facts = new ArrayList<>();
        facts.add((assessment.readiness() == null ? "Insufficient readiness evidence" : assessment.readiness() + "% ready")
                + " · " + assessment.coverage() + "% evidence coverage");
        assessment.findings().stream().filter(finding -> finding.status() == Intelligence.Status.CONFLICT
                        || !conflictsOnly && finding.status() == Intelligence.Status.WARNING)
                .filter(finding -> !conflictsOnly || finding.dimension() == Intelligence.Dimension.SCHEDULE)
                .limit(8).forEach(finding -> facts.add(finding.explanation()));
        if (facts.size() == 1) facts.add("No matching issue was found in the available evidence.");
        return new Answer(conflictsOnly ? "Schedule conflicts" : "Readiness assessment",
                List.copyOf(facts), "intelligence", "Open readiness evidence");
    }

    private Answer itinerary(TripSnapshot data, LocalDate day) {
        if (!data.bounded()) return new Answer("Itinerary exceeds the assistant record limit", List.of(), "itinerary", "Open itinerary");
        var items = data.day(day).stream().limit(12)
                .map(stop -> stop.start() + "–" + stop.end() + " · " + stop.title()).toList();
        return new Answer("Activities on " + day,
                items.isEmpty() ? List.of("No active activities saved on this date.") : items, "itinerary", "Open itinerary");
    }

    private Answer scenario(TripSnapshot data) {
        var forecast = budget.baseline(data.ledger(), data.reserve());
        var accommodation = data.ledger().line(BudgetLedger.Category.ACCOMMODATION).estimate();
        List<String> facts = new ArrayList<>(List.of(
                "Already recorded " + money(data, forecast.actual()) + " · Projected trip cost " + money(data, forecast.projected()),
                "Saved accommodation estimate " + money(data, accommodation)));
        var increased = accommodation.multiply(new BigDecimal("1.10")).setScale(2, RoundingMode.HALF_UP);
        if (accommodation.signum() > 0 && increased.precision() - increased.scale() <= 15) {
            // Supply the category total as one pricing unit to the existing replacement calculation.
            var example = budget.preview(data.ledger(), data.reserve(),
                    new SmartBudget.Assumptions(null, increased, 1, null, null, null, null, null, null, null));
            facts.add("Example with accommodation estimates 10% higher: projected trip cost "
                    + money(data, example.projected()) + " · Discretionary budget " + money(data, example.discretionary()));
        }
        facts.add("Open SmartBudget to compare your own assumptions. It credits recorded payments already linked to the plan.");
        return new Answer("SmartBudget scenario", List.copyOf(facts), "smart-budget", "Compare a scenario");
    }

    private Answer route(TripSnapshot data, LocalDate day) {
        var preview = route.preview(data, day);
        return new Answer("RouteIQ · " + day, List.of(preview.explanation(),
                "RouteIQ uses saved coordinates and straight-line distances."), "route-iq", "Open route preview");
    }

    private Answer weather(TripSnapshot data) {
        var evidence = weather.assess(data);
        var rows = evidence.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).limit(7)
                .map(entry -> entry.getKey() + " · " + (entry.getValue().advisories().isEmpty()
                        ? entry.getValue().complete() ? "No advisory in fresh cached data" : "Some inputs are unavailable"
                        : String.join("; ", entry.getValue().advisories()))).toList();
        return new Answer("Open-Meteo forecast evidence", rows.isEmpty()
                ? List.of("No fresh saved forecast applies to the outdoor activities on this trip.")
                : rows, "weather", "Open forecast and freshness details");
    }

    private Answer preferences(TripSnapshot data) {
        var items = data.stops().stream().filter(TripSnapshot.Stop::active)
                .filter(stop -> data.interests().contains(stop.category())).limit(10).map(TripSnapshot.Stop::title).toList();
        return new Answer("Saved activities matching your interests", items.isEmpty()
                ? List.of("No active saved activities match your recorded interests.")
                : items, "recommendations", "Open recommendations");
    }

    private Answer group(long account, TripSnapshot data) {
        var group = settlements.dashboard(account, data.id(), 0);
        var names = new java.util.HashMap<Long, String>();
        group.balances().forEach(balance -> names.put(balance.user(), balance.name()));
        var transfers = group.suggestions().stream().limit(12)
                .map(item -> names.get(item.payer()) + " pays " + names.get(item.recipient())
                        + " · " + money(data, item.amount())).toList();
        return new Answer("Group settlement suggestions", transfers.isEmpty()
                ? List.of("There are no outstanding group repayments.") : transfers, "settlements", "Open group settlements");
    }

    private Answer alternatives(TripSnapshot data) {
        var preview = planB.preview(data, weather.assess(data), List.of(), new PlanB.Report(null, null, null));
        List<String> facts = new ArrayList<>();
        facts.add(preview.guidance());
        preview.alternatives().stream().limit(4).map(PlanB.Candidate::title).forEach(facts::add);
        return new Answer("Adaptive Plan B preview", List.copyOf(facts), "plan-b", "Open Plan B for review");
    }

    private String money(TripSnapshot data, BigDecimal value) {
        return String.format(Locale.ROOT, "%s %s", data.currency(), value.setScale(2, RoundingMode.UNNECESSARY).toPlainString());
    }
}
