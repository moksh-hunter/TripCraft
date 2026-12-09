package com.tripcraft.map;

import com.tripcraft.integration.ProviderCache;
import com.tripcraft.integration.ProviderHttp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
@Profile({"mysql", "mysql-test"})
class PlaceSearch {
    enum Category {
        ATTRACTIONS("Attractions", "[tourism=attraction]"), FOOD("Restaurants", "[amenity=restaurant]"),
        STAYS("Accommodation", "[tourism~\"^(hotel|hostel|guest_house)$\"]"),
        TRANSPORT("Transport", "[public_transport=station]"),
        ESSENTIALS("Essential services", "[amenity~\"^(pharmacy|hospital|clinic)$\"]");

        private final String label;
        private final String filter;
        Category(String label, String filter) { this.label = label; this.filter = filter; }
        public String getLabel() { return label; }
    }

    @FunctionalInterface
    interface GeocodingProvider {
        List<Place> lookup(String query);
    }

    @FunctionalInterface
    interface PlaceDiscoveryProvider {
        List<Place> discover(Coordinates point, Category category);
    }

    private final GeocodingProvider search;
    private final PlaceDiscoveryProvider nearby;
    private final ProviderCache<String, List<Place>> searches;
    private final ProviderCache<Nearby, List<Place>> places;

    @Autowired
    PlaceSearch(@Value("${TRIPCRAFT_GEOCODER_ORIGIN:}") String searchOrigin,
                @Value("${TRIPCRAFT_DISCOVERY_ORIGIN:}") String discoveryOrigin,
                @Value("${TRIPCRAFT_PROVIDER_CONTACT:}") String contact) {
        this(client(searchOrigin, contact), client(discoveryOrigin, contact), Clock.systemUTC());
    }

    PlaceSearch(RestClient search, RestClient nearby, Clock clock) {
        this(search == null ? null : query -> parseSearch(search.get()
                        .uri("/search?format=jsonv2&limit=8&q={query}", query).retrieve().body(List.class)),
                nearby == null ? null : (point, category) -> {
                    String query = "[out:json][timeout:3];node(around:1500," + point.latitude() + "," + point.longitude()
                            + ")" + category.filter + "[name];out 12;";
                    return parseNearby(nearby.get().uri("/api/interpreter?data={query}", query).retrieve().body(Map.class));
                }, clock);
    }

    private PlaceSearch(GeocodingProvider search, PlaceDiscoveryProvider nearby, Clock clock) {
        this.search = search;
        this.nearby = nearby;
        searches = new ProviderCache<>(clock, Duration.ofSeconds(1), Duration.ofHours(24), Duration.ofHours(24), 100);
        places = new ProviderCache<>(clock, Duration.ofSeconds(3), Duration.ofMinutes(20), Duration.ofMinutes(20), 100);
    }

    private static RestClient client(String origin, String contact) {
        if (origin.isBlank() || contact.isBlank()) {
            return null;
        }
        var parsed = java.net.URI.create(origin);
        if (List.of("nominatim.openstreetmap.org", "overpass-api.de", "www.overpass-api.de")
                .contains(String.valueOf(parsed.getHost()).toLowerCase(Locale.ROOT).replaceFirst("\\.$", ""))) {
            throw new IllegalArgumentException("Configure an operator-approved private geographic endpoint.");
        }
        if (contact.length() > 150 || !contact.matches("[A-Za-z0-9@._:/+ -]+")) {
            throw new IllegalArgumentException("Configure a valid provider contact.");
        }
        return ProviderHttp.client(origin).mutate().defaultHeader("User-Agent", "TripCraft/1.0 (" + contact + ")").build();
    }

    ProviderCache.Result<List<Place>> search(String query) {
        String term = query == null ? "" : query.strip();
        if (term.length() < 2 || term.length() > 100 || term.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Enter a public place name from 2 to 100 characters.");
        }
        if (search == null) {
            return ProviderCache.Result.disabled();
        }
        return searches.fetch(term.toLowerCase(Locale.ROOT), () -> search.lookup(term));
    }

    ProviderCache.Result<List<Place>> nearby(Coordinates point, Category category) {
        if (nearby == null) {
            return ProviderCache.Result.disabled();
        }
        if (point == null || category == null) {
            return ProviderCache.Result.unavailable();
        }
        return places.fetch(new Nearby(point, category), () -> nearby.discover(point, category));
    }

    static List<Place> parseSearch(Object payload) {
        return ProviderHttp.list(payload, 8).stream().map(ProviderHttp::object)
                .map(row -> place(row.get("display_name"), row.get("lat"), row.get("lon"))).distinct().toList();
    }

    static List<Place> parseNearby(Object payload) {
        return ProviderHttp.list(ProviderHttp.object(payload).get("elements"), 12).stream().map(ProviderHttp::object)
                .map(row -> place(ProviderHttp.object(row.get("tags")).get("name"), row.get("lat"), row.get("lon")))
                .distinct().toList();
    }

    private static Place place(Object label, Object latitude, Object longitude) {
        if (!(label instanceof String text) || text.isBlank() || text.length() > 500) {
            throw new IllegalArgumentException("Invalid provider label");
        }
        return new Place(text, new Coordinates(ProviderHttp.number(latitude, -90, 90),
                ProviderHttp.number(longitude, -180, 180)));
    }

    record Place(String label, Coordinates point) { }
    private record Nearby(Coordinates point, Category category) { }
}
