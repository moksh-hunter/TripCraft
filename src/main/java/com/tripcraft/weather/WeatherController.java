package com.tripcraft.weather;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.map.MapLocations;
import com.tripcraft.trip.TripPersistence;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@Profile({"mysql", "mysql-test"})
class WeatherController {
    private final TripPersistence trips;
    private final MapLocations locations;
    private final WeatherProvider provider;
    private final WeatherAdvisories advisories;

    WeatherController(TripPersistence trips, MapLocations locations, WeatherProvider provider, WeatherAdvisories advisories) {
        this.trips = trips;
        this.locations = locations;
        this.provider = provider;
        this.advisories = advisories;
    }

    @GetMapping("/trips/{id}/weather")
    String weather(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
                   @RequestParam(defaultValue = "false") boolean load, Model model) {
        var trip = trips.detail(actor.accountId(), id);
        var zone = ZoneId.of(trip.zone());
        LocalDate today = LocalDate.now(zone);
        LocalDate initial = today.isBefore(trip.start()) || today.isAfter(trip.end()) ? trip.start() : today;
        var places = locations.day(actor.accountId(), id, day == null ? initial : day);
        var location = places.forecastLocation();
        boolean inHorizon = !places.day().isBefore(today) && places.day().isBefore(today.plusDays(7));
        model.addAttribute("trip", trip);
        model.addAttribute("day", places.day());
        model.addAttribute("forecastLocation", location);
        model.addAttribute("inHorizon", inHorizon);
        if (load && location != null && inHorizon) {
            var result = provider.forecast(location.point(), zone);
            model.addAttribute("result", result);
            if (result.value() != null) {
                var days = result.value().days().stream().filter(item -> !item.date().isBefore(trip.start())
                        && !item.date().isAfter(trip.end())).toList();
                model.addAttribute("forecasts", days);
                var selected = days.stream().filter(item -> item.date().equals(places.day())).findFirst().orElse(null);
                model.addAttribute("selected", selected);
                if (selected != null) {
                    model.addAttribute("advisories", advisories.forDay(selected, locations.outdoors(actor.accountId(), id, places.day())));
                }
            }
        }
        return "weather/index";
    }
}
