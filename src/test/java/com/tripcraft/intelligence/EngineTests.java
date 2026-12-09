package com.tripcraft.intelligence;

import static org.assertj.core.api.Assertions.*;

import com.tripcraft.budget.BudgetLedger;
import com.tripcraft.budget.BudgetTotals;
import com.tripcraft.budget.SmartBudget;
import com.tripcraft.map.Coordinates;
import com.tripcraft.optimization.RouteIQ;
import com.tripcraft.replanning.PlanB;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EngineTests {
    static final LocalDate DAY = LocalDate.of(2027, 2, 12);
    static final BigDecimal ZERO = BigDecimal.ZERO;
    private final SmartBudget budget = new SmartBudget();
    private final Intelligence engine = new Intelligence(budget);
    private final RouteIQ route = new RouteIQ();

    @Test
    void incompletePlanDoesNotReceiveAReadinessScore() {
        var report = engine.assess(trip(List.of()), Map.of());
        assertThat(report.readiness()).isNull();
        assertThat(report.coverage()).isLessThan(80);
        assertThat(finding(report, "activity-overlap").status()).isEqualTo(Intelligence.Status.UNKNOWN);
        assertThat(finding(report, "outdoor-weather").status()).isEqualTo(Intelligence.Status.NOT_APPLICABLE);
    }

    @Test
    void overlappingActivitiesReportTheDayAndRecordAndWeatherStaysUnknown() {
        var original = trip(List.of(stop(1, 9, .1, false), stop(2, 9, .15, false)));
        var report = engine.assess(original, Map.of());
        var overlap = finding(report, "activity-overlap");
        assertThat(overlap.day()).isEqualTo(DAY);
        assertThat(overlap.record()).isEqualTo(2);
        assertThat(overlap.severity()).isEqualTo(Intelligence.Severity.CRITICAL);
        assertThat(finding(report, "outdoor-weather").status()).isEqualTo(Intelligence.Status.UNKNOWN);
        assertThat(finding(report, "stay-coverage").status()).isEqualTo(Intelligence.Status.WARNING);
        assertThat(engine.assess(original, Map.of())).isEqualTo(report);
        var weather = engine.assess(original, Map.of(DAY, new Intelligence.WeatherSignal(true, List.of("Strong winds are forecast."))));
        assertThat(finding(weather, "outdoor-weather").status()).isEqualTo(Intelligence.Status.WARNING);
        assertThat(weather.coverage()).isGreaterThan(report.coverage());
    }

    @Test
    void scoringWeightsPenalizeWarningAndExcludeUnknownMeasurements() {
        var schedule = Intelligence.Dimension.SCHEDULE;
        assertThat(Intelligence.score(List.of(rule(schedule, Intelligence.Status.PASS, 3),
                rule(schedule, Intelligence.Status.WARNING, 1), rule(schedule, Intelligence.Status.NOT_APPLICABLE, 8))))
                .satisfies(result -> {
                    assertThat(result.coverage()).isEqualTo(100);
                    assertThat(result.readiness()).isEqualTo(88);
                });
        assertThat(Intelligence.score(List.of(rule(schedule, Intelligence.Status.PASS, 3),
                rule(schedule, Intelligence.Status.UNKNOWN, 2))))
                .satisfies(result -> {
                    assertThat(result.coverage()).isEqualTo(60);
                    assertThat(result.readiness()).isNull();
                    assertThat(result.dimensions().getFirst().readiness()).isEqualTo(100);
                });
    }

    @Test
    void routeImprovesStraightLineWithoutMovingTheFixedSlot() {
        var original = List.of(stop(1, 9, .25, true), stop(2, 10, .03, false), stop(3, 11, .22, false), stop(4, 12, .05, false));
        var trip = trip(original);
        var result = route.preview(trip, DAY);
        assertThat(result.improved()).isTrue();
        assertThat(result.proposedKm()).isLessThan(result.originalKm());
        assertThat(result.proposed().getFirst()).isEqualTo(original.getFirst());
        assertThat(result.proposed()).extracting(TripSnapshot.Stop::id).containsExactlyInAnyOrder(1L, 2L, 3L, 4L);
        assertThat(result.proposed()).allMatch(stop -> stop.duration().toMinutes() == 45);
        assertThat(route.preview(trip, DAY)).isEqualTo(result);
        assertThat(trip.stops()).isEqualTo(original);
    }

    @Test
    void routeRefusesMissingCoordinatesOverlapsAndOversizedDays() {
        assertThat(route.preview(trip(List.of()), DAY).proposed()).isEmpty();
        assertThat(route.preview(trip(List.of(stop(1, 9, null, false), stop(2, 10, .01, false))), DAY).originalKm()).isNull();
        assertThat(route.preview(trip(List.of(stop(1, 9, .1, false), stop(2, 9, .01, false))), DAY).improved()).isFalse();
        var many = java.util.stream.LongStream.range(1, 22).mapToObj(id -> stop(id, 9, id / 200.0, false)).toList();
        assertThat(route.preview(trip(many), DAY).explanation()).contains("20");
    }

    @Test
    void planBUsesOnlyKnownActivitiesAndLeavesFixedActivitiesAlone() {
        var planner = new PlanB(engine, route, budget);
        var current = trip(List.of(stop(1, 9, .1, false)));
        var signal = Map.of(DAY, new Intelligence.WeatherSignal(true, List.of("Heavy rain advisory.")));
        var preview = planner.preview(current, signal, List.of(), new PlanB.Report(null, null, null));
        assertThat(preview.issue()).isEqualTo(PlanB.Issue.WEATHER);
        assertThat(preview.alternatives()).isNotEmpty()
                .allMatch(candidate -> candidate.saved() == null);
        assertThat(preview.alternatives().getFirst().after().day()).isEqualTo(DAY.plusDays(1));
        var fixed = trip(List.of(stop(1, 9, .1, true)));
        assertThat(planner.preview(fixed, signal, List.of(), new PlanB.Report(PlanB.Issue.CANCELLATION, 1L, null))
                .alternatives()).isEmpty();
        var cancelled = planner.preview(current, Map.of(), List.of(), new PlanB.Report(PlanB.Issue.CANCELLATION, 1L, 0));
        assertThat(cancelled.source()).isEqualTo("Traveler report");
        assertThat(cancelled.alternatives()).allMatch(PlanB.Candidate::skip);
        assertThat(current.stops().getFirst().state()).isEqualTo("PLANNED");
    }

    @Test
    void invalidPreviewParametersAndMissingAlternativesStayExplicit() {
        var planner = new PlanB(engine, route, budget);
        var current = trip(List.of(stop(1, 9, .1, false)));
        assertThatIllegalArgumentException().isThrownBy(() -> planner.preview(current, Map.of(), List.of(),
                new PlanB.Report(PlanB.Issue.TRANSPORT_DELAY, 1L, 1000)));
        assertThat(planner.preview(current, Map.of(), List.of(), new PlanB.Report(PlanB.Issue.SCHEDULING, null, null))
                .alternatives()).isEmpty();
        assertThat(planner.preview(current, Map.of(), List.of(), new PlanB.Report(PlanB.Issue.WEATHER, 1L, null)))
                .satisfies(preview -> {
                    assertThat(preview.alternatives()).isEmpty();
                    assertThat(preview.source()).isEqualTo("Forecast evidence unavailable");
                });
    }

    @Test
    void skippingAPlannedCostRecalculatesTheBudgetConflictWithoutChangingActuals() {
        var optional = new TripSnapshot.Stop(1, 0, DAY, LocalTime.of(9, 0), LocalTime.of(9, 45),
                "Optional stop", "PLANNED", "CULTURE", "LOW", false, 0, null, BigDecimal.valueOf(20));
        var ledger = new BudgetLedger.Summary(new BudgetTotals(BigDecimal.TEN, BigDecimal.valueOf(20), ZERO),
                Map.of(BudgetLedger.Category.ACTIVITIES, new BudgetLedger.Line(BigDecimal.valueOf(20), ZERO, ZERO)));
        var current = new TripSnapshot(1, 0, ZoneId.of("Asia/Kolkata"), DAY, DAY, "INR", ZERO, null,
                List.of(optional), List.of(), List.of(), ledger, Set.of(), true);
        var preview = new PlanB(engine, route, budget).preview(current, Map.of(), List.of(), new PlanB.Report(null, null, null));
        var skip = preview.alternatives().getFirst();
        assertThat(preview.issue()).isEqualTo(PlanB.Issue.BUDGET);
        assertThat(skip.plannedHeadroom()).isEqualByComparingTo("10");
        assertThat(skip.conflicts()).isZero();
        assertThat(skip.readiness()).isNull();
        assertThat(ledger.totals().actual()).isZero();
        assertThat(current.stops().getFirst()).isEqualTo(optional);
    }

    private static Intelligence.Finding rule(Intelligence.Dimension area, Intelligence.Status status, int weight) {
        return new Intelligence.Finding("test", area, Intelligence.Severity.INFO, status, null, null, "", "", "", weight);
    }

    private static Intelligence.Finding finding(Intelligence.Assessment report, String id) {
        return report.findings().stream().filter(item -> item.id().equals(id)).findFirst().orElseThrow();
    }

    private static TripSnapshot trip(List<TripSnapshot.Stop> stops) {
        return new TripSnapshot(1, 0, ZoneId.of("Asia/Kolkata"), DAY, DAY.plusDays(2), "INR", ZERO, null,
                stops, List.of(), List.of(), new BudgetLedger.Summary(new BudgetTotals(BigDecimal.valueOf(100), ZERO, ZERO), Map.of()),
                Set.of("OUTDOORS"), true);
    }

    private static TripSnapshot.Stop stop(long id, int hour, Double lng, boolean locked) {
        return new TripSnapshot.Stop(id, 0, DAY, LocalTime.of(hour, 0), LocalTime.of(hour, 45),
                "Activity " + id, "PLANNED", "OUTDOORS", "NORMAL", locked, id, lng == null ? null : new Coordinates(0, lng),
                BigDecimal.TEN);
    }
}
