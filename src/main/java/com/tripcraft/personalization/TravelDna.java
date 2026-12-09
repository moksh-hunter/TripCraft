package com.tripcraft.personalization;

import com.tripcraft.itinerary.ActivityService;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "mysql-test"})
public class TravelDna {
    private final TripScope scope;
    private final PreferenceRepository preferences;
    private final ActivityService activities;
    private final JdbcTemplate sql;

    TravelDna(TripScope scope, PreferenceRepository preferences, ActivityService activities, JdbcTemplate sql) {
        this.scope = scope;
        this.preferences = preferences;
        this.activities = activities;
        this.sql = sql;
    }

    @Transactional(readOnly = true)
    PreferenceForm preferences(long owner) {
        return preferences.findById(owner).map(TravelPreference::form).orElseGet(() -> PreferenceForm.empty(null));
    }

    @Transactional
    void save(long owner, PreferenceForm form) {
        sql.queryForObject("SELECT id FROM app_user WHERE id=? FOR UPDATE", Long.class, owner);
        var current = preferences.findById(owner).orElse(null);
        Long existing = current == null ? null : current.form().version();
        if (!java.util.Objects.equals(existing, form.version())) {
            throw new OptimisticLockingFailureException("Preferences changed");
        }
        if (current == null) {
            preferences.save(new TravelPreference(owner, form));
        } else {
            current.update(form);
        }
    }

    @Transactional(readOnly = true)
    public List<Recommendation> recommendations(long owner, long tripId) {
        var trip = scope.read(owner, tripId);
        var form = preferences(owner);
        var candidates = activities.suggestions(owner, tripId);
        var matches = new LinkedHashMap<String, Recommendation>();
        candidates.stream().map(candidate -> rank(candidate, form, trip.getBudget()))
                .sorted(Comparator.comparingInt(Recommendation::score).reversed()
                        .thenComparing(item -> item.activity().title().toLowerCase(Locale.ROOT))
                        .thenComparingLong(item -> item.activity().id()))
                .forEach(item -> matches.putIfAbsent(item.activity().key(), item));
        return matches.values().stream().limit(12).toList();
    }

    static Recommendation rank(ActivityService.Suggestion activity, PreferenceForm form, BigDecimal budget) {
        List<String> reasons = new ArrayList<>();
        int score = 0;
        if (form.categoryNames().contains(activity.category())) {
            score += 4;
            reasons.add("Matches a preferred activity category");
        }
        if (switch (form.style()) {
            case CULTURE -> activity.category().equals("CULTURE") || activity.category().equals("SIGHTSEEING");
            case NATURE, ADVENTURE -> activity.category().equals("OUTDOORS");
            case FOOD -> activity.category().equals("FOOD");
            case UNSET -> false;
        }) {
            score += 3;
            reasons.add("Matches your travel style");
        }
        long minutes = Duration.between(activity.start(), activity.end()).toMinutes();
        if (form.pace() == PreferenceForm.Pace.RELAXED && minutes <= 90
                || form.pace() == PreferenceForm.Pace.ACTIVE && minutes >= 60
                || form.pace() == PreferenceForm.Pace.BALANCED && minutes >= 45 && minutes <= 150) {
            score += 2;
            reasons.add("Duration fits your preferred pace");
        }
        if (form.budget() == PreferenceForm.Budget.ECONOMY && budget.signum() > 0 && activity.cost().signum() > 0
                && activity.cost().compareTo(budget.movePointLeft(1)) <= 0) {
            score++;
            reasons.add("Saved estimate is within 10% of the trip budget");
        }
        if (score > 0 && "HIGH".equals(activity.priority())) {
            score++;
            reasons.add("You gave this activity high priority");
        }
        if (reasons.isEmpty()) {
            reasons.add("Previously saved for this destination");
        }
        return new Recommendation(activity, score, List.copyOf(reasons));
    }

    void apply(long owner, long trip, long source, LocalDate date) {
        activities.applySuggestion(owner, trip, source, date);
    }

    public record Recommendation(ActivityService.Suggestion activity, int score, List<String> reasons) { }
}
