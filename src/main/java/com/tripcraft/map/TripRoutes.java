package com.tripcraft.map;

import com.tripcraft.integration.ProviderCache;
import com.tripcraft.integration.ProviderHttp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
@Profile({"mysql", "mysql-test"})
class TripRoutes {
    enum Mode {
        WALKING("foot-walking", "Walking"), CYCLING("cycling-regular", "Cycling"), DRIVING("driving-car", "Driving");
        private final String provider;
        private final String label;
        Mode(String provider, String label) { this.provider = provider; this.label = label; }
        public String getLabel() { return label; }
    }

    @FunctionalInterface
    interface RoutingProvider {
        Routed route(Mode mode, List<Coordinates> stops);
    }

    private final RoutingProvider provider;
    private final ProviderCache<Mode, Routed> requests =
            new ProviderCache<>(Clock.systemUTC(), Duration.ofSeconds(2), Duration.ZERO, Duration.ZERO, 100);

    @Autowired
    TripRoutes(@Value("${TRIPCRAFT_ROUTER_ORIGIN:}") String origin,
               @Value("${TRIPCRAFT_ROUTER_KEY:}") String key) {
        this(configuredClient(origin, key));
    }

    private static RestClient configuredClient(String origin, String key) {
        if (!origin.isBlank() && List.of("api.openrouteservice.org", "api.heigit.org")
                .contains(String.valueOf(java.net.URI.create(origin).getHost()).toLowerCase(Locale.ROOT).replaceFirst("\\.$", ""))) {
            throw new IllegalArgumentException("Configure an operator-approved private routing endpoint.");
        }
        var builder = origin.isBlank() ? null : ProviderHttp.client(origin).mutate();
        if (builder != null && !key.isBlank()) {
            builder.defaultHeader("Authorization", key);
        }
        return builder == null ? null : builder.build();
    }

    TripRoutes(RestClient client) {
        provider = client == null ? null : (mode, points) -> parse(client.post()
                .uri("/v2/directions/{profile}/geojson", mode.provider).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("coordinates", points.stream().map(p -> List.of(p.longitude(), p.latitude())).toList()))
                .retrieve().body(Map.class));
    }

    Summary calculate(MapLocations.Day day, Mode mode, boolean externalRequested) {
        List<MapLocations.Pin> activities = day.activities();
        List<Coordinates> points = activities.stream().map(MapLocations.Pin::point)
                .filter(java.util.Objects::nonNull).toList();
        boolean partial = points.size() < activities.size();
        Double line = straightLine(activities.stream().map(MapLocations.Pin::point).toList());
        if (!externalRequested || provider == null || points.size() < 2 || points.size() > 20 || partial) {
            return new Summary(mode, line, partial, null, !externalRequested ? null : provider == null
                    ? ProviderCache.State.DISABLED : ProviderCache.State.UNAVAILABLE);
        }
        var response = requests.fetch(mode, () -> provider.route(mode, points));
        return new Summary(mode, line, partial, response.value(), response.state());
    }

    static Double straightLine(List<Coordinates> stops) {
        double distance = 0;
        boolean found = false;
        for (int i = 1; i < stops.size(); i++) {
            if (stops.get(i - 1) != null && stops.get(i) != null) {
                distance += stops.get(i - 1).kilometersTo(stops.get(i));
                found = true;
            }
        }
        return found ? distance : null;
    }

    static Routed parse(Object document) {
        var list = ProviderHttp.list(ProviderHttp.object(document).get("features"), 5);
        if (list.isEmpty()) {
            return null;
        }
        var feature = ProviderHttp.object(list.getFirst());
        var geometry = ProviderHttp.object(feature.get("geometry"));
        if (!"LineString".equals(geometry.get("type"))) {
            throw new IllegalArgumentException("Invalid route geometry");
        }
        List<Coordinates> points = ProviderHttp.list(geometry.get("coordinates"), 10000).stream().map(position -> {
            var pair = ProviderHttp.list(position, 3);
            if (pair.size() < 2) {
                throw new IllegalArgumentException("Invalid route coordinate");
            }
            return new Coordinates(ProviderHttp.number(pair.get(1), -90, 90), ProviderHttp.number(pair.get(0), -180, 180));
        }).toList();
        if (points.size() < 2) {
            throw new IllegalArgumentException("Missing route geometry");
        }
        var summary = ProviderHttp.object(ProviderHttp.object(feature.get("properties")).get("summary"));
        return new Routed(ProviderHttp.number(summary.get("distance"), 0, 50_000_000) / 1000,
                ProviderHttp.number(summary.get("duration"), 0, 5_000_000) / 60, points);
    }

    record Summary(Mode mode, Double line, boolean partial, Routed route, ProviderCache.State state) { }
    record Routed(double kilometers, double minutes, List<Coordinates> geometry) { }
}
