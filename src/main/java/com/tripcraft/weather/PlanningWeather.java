package com.tripcraft.weather;

import com.tripcraft.intelligence.Intelligence;
import com.tripcraft.intelligence.TripSnapshot;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"mysql", "mysql-test"})
public class PlanningWeather {
    private final WeatherProvider provider;
    private final WeatherAdvisories advisories;

    PlanningWeather(WeatherProvider provider, WeatherAdvisories advisories) {
        this.provider = provider;
        this.advisories = advisories;
    }

    public Map<LocalDate, Intelligence.WeatherSignal> assess(TripSnapshot trip) {
        if (!trip.bounded()) return Map.of();
        LocalDate today = LocalDate.now(trip.zone());
        Map<LocalDate, Intelligence.WeatherSignal> result = new HashMap<>();
        for (var day : trip.stops().stream().filter(stop -> stop.active() && stop.category().equals("OUTDOORS"))
                .map(TripSnapshot.Stop::day).distinct().filter(date -> !date.isBefore(today) && date.isBefore(today.plusDays(7))).toList()) {
            var point = trip.destination();
            if (point == null) {
                point = trip.stops().stream().filter(stop -> stop.day().equals(day) && stop.point() != null)
                        .min(Comparator.comparingLong(TripSnapshot.Stop::displayOrder).thenComparingLong(TripSnapshot.Stop::id))
                        .map(TripSnapshot.Stop::point).orElse(null);
            }
            if (point == null) continue;
            var forecast = provider.freshForecast(point, trip.zone());
            if (forecast == null) continue;
            forecast.days().stream().filter(entry -> entry.date().equals(day)).findFirst().ifPresent(entry -> {
                var risks = advisories.forDay(entry, true).stream().filter(message -> !message.equals("Some advisory inputs are unavailable.")).toList();
                result.put(day, new Intelligence.WeatherSignal(entry.high() != null && entry.wind() != null && entry.rain() != null, risks));
            });
        }
        return Map.copyOf(result);
    }
}
