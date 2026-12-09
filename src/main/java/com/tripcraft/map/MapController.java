package com.tripcraft.map;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.integration.ProviderCache;
import com.tripcraft.trip.TripPersistence;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Profile({"mysql", "mysql-test"})
class MapController {
    private final TripPersistence trips;
    private final MapLocations locations;
    private final TripRoutes routes;
    private final PlaceSearch places;
    private final boolean tiles;

    MapController(TripPersistence trips, MapLocations locations, TripRoutes routes, PlaceSearch places,
                  @Value("${TRIPCRAFT_OSM_TILES:false}") boolean tiles) {
        this.trips = trips;
        this.locations = locations;
        this.routes = routes;
        this.places = places;
        this.tiles = tiles;
    }

    @GetMapping("/trips/{trip}/map")
    String map(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip,
               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
               @RequestParam(required = false) String pin,
               @RequestParam(defaultValue = "WALKING") TripRoutes.Mode mode,
               @RequestParam(defaultValue = "false") boolean route, Model model) {
        model.addAttribute("selectedPin", pin == null ? "" : pin);
        return populate(actor.accountId(), trip, day, mode, route, model).view();
    }

    @PostMapping("/trips/{trip}/map/search")
    String search(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
                  @RequestParam String q, Model model) {
        var page = populate(actor.accountId(), trip, day, TripRoutes.Mode.WALKING, false, model);
        try {
            model.addAttribute("results", places.search(q));
        } catch (IllegalArgumentException invalid) {
            model.addAttribute("mapError", invalid.getMessage());
        }
        return page.view();
    }

    @PostMapping("/trips/{trip}/map/nearby")
    String nearby(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
                  @RequestParam PlaceSearch.Category category, Model model) {
        var page = populate(actor.accountId(), trip, day, TripRoutes.Mode.WALKING, false, model);
        model.addAttribute("results", places.nearby(page.day().forecastPoint(), category));
        return page.view();
    }

    @PostMapping("/trips/{trip}/map/{kind}/{id}")
    String update(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip,
                  @PathVariable MapLocations.Kind kind, @PathVariable long id,
                  @RequestParam long version,
                  @RequestParam(required = false) BigDecimal latitude,
                  @RequestParam(required = false) BigDecimal longitude,
                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
                  RedirectAttributes feedback) {
        try {
            var point = Coordinates.optional(latitude, longitude);
            locations.update(actor.accountId(), trip, kind, id, version, point);
            feedback.addFlashAttribute("notice", point == null ? "Coordinates cleared." : "Coordinates saved.");
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("mapError", invalid.getMessage());
        }
        feedback.addAttribute("day", day.toString());
        feedback.addAttribute("pin", kind.name() + "-" + id);
        return "redirect:/trips/" + trip + "/map";
    }

    private Page populate(long owner, long tripId, LocalDate day, TripRoutes.Mode mode, boolean route, Model model) {
        var trip = trips.detail(owner, tripId);
        var planner = locations.day(owner, tripId, day);
        model.addAttribute("trip", trip);
        model.addAttribute("planner", planner);
        model.addAttribute("route", routes.calculate(planner, mode, route));
        model.addAttribute("modes", TripRoutes.Mode.values());
        model.addAttribute("categories", PlaceSearch.Category.values());
        model.addAttribute("tiles", tiles);
        return new Page(planner, "map/index");
    }

    private record Page(MapLocations.Day day, String view) { }
}
