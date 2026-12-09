package com.tripcraft.map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import com.tripcraft.integration.ProviderCache.State;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class MapProviderTests {
    @Test
    void validatesCoordinatePairsAndAvoidsBridgingMissingStops() {
        var start = new Coordinates(0, 179);
        var end = new Coordinates(0, -179);
        assertThat(start.kilometersTo(end)).isCloseTo(222.39, within(.05));
        assertThat(TripRoutes.straightLine(Arrays.asList(start, null, end))).isNull();
        assertThat(TripRoutes.straightLine(List.of(start, end))).isCloseTo(222.39, within(.05));
        assertThat(Coordinates.optional(null, null)).isNull();
        assertThatIllegalArgumentException().isThrownBy(() -> Coordinates.optional(BigDecimal.ZERO, null));
        assertThatIllegalArgumentException().isThrownBy(() -> Coordinates.optional(new BigDecimal("90.0000001"), BigDecimal.ZERO));
        assertThatIllegalArgumentException().isThrownBy(() -> new Coordinates(Double.NaN, 0));
    }

    @Test
    void explicitSearchMapsAndCachesUntrustedProviderText() {
        var builder = RestClient.builder().baseUrl("https://places.example.test");
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://places.example.test/search?format=jsonv2&limit=8&q=City%20hall"))
                .andRespond(withSuccess("""
                        [{"lat":"28.6","lon":"77.2","display_name":"<b>City hall</b>"}]
                        """, MediaType.APPLICATION_JSON));
        var provider = new PlaceSearch(builder.build(), null, Clock.systemUTC());
        var result = provider.search(" City hall ");
        assertThat(result.state()).isEqualTo(State.AVAILABLE);
        assertThat(result.value()).containsExactly(new PlaceSearch.Place("<b>City hall</b>", new Coordinates(28.6, 77.2)));
        assertThat(provider.search("city hall")).isEqualTo(result);
        assertThat(provider.nearby(null, PlaceSearch.Category.ATTRACTIONS).state()).isEqualTo(State.DISABLED);
        assertThatIllegalArgumentException().isThrownBy(() -> provider.search("A"));
        assertThatIllegalArgumentException().isThrownBy(() -> PlaceSearch.parseSearch(List.of(Map.of("lat", "nan"))));
        server.verify();
    }

    @Test
    void mapsRouteCoordinatesInGeoJsonOrder() {
        var summary = Map.of("distance", 1020, "duration", 330);
        var geometry = Map.of("type", "LineString", "coordinates", List.of(List.of(77.2, 28.6), List.of(77.21, 28.61)));
        var route = TripRoutes.parse(Map.of("features", List.of(Map.of("geometry", geometry, "properties", Map.of("summary", summary)))));
        assertThat(route.geometry()).containsExactly(new Coordinates(28.6, 77.2), new Coordinates(28.61, 77.21));
        assertThat(route.kilometers()).isEqualTo(1.02);
        assertThat(route.minutes()).isEqualTo(5.5);
        assertThat(TripRoutes.parse(Map.of("features", List.of()))).isNull();
        assertThatIllegalArgumentException().isThrownBy(() -> TripRoutes.parse(Map.of("features", List.of(Map.of("geometry", Map.of())))));
    }

    @Test
    void sendsOnlyRequestedModeAndOrderedCoordinates() {
        var builder = RestClient.builder().baseUrl("https://routing.example.test");
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://routing.example.test/v2/directions/cycling-regular/geojson"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"coordinates\":[[77.2,28.6],[77.21,28.61]]}"))
                .andRespond(withSuccess("""
                        {"features":[{"geometry":{"type":"LineString","coordinates":[[77.2,28.6],[77.21,28.61]]},
                        "properties":{"summary":{"distance":1020,"duration":330}}}]}
                        """, MediaType.APPLICATION_JSON));
        var planner = new MapLocations.Day(LocalDate.of(2026, 12, 9), List.of(
                new MapLocations.Pin(MapLocations.Kind.ACTIVITY, 1, 0, "First", new Coordinates(28.6, 77.2)),
                new MapLocations.Pin(MapLocations.Kind.ACTIVITY, 2, 0, "Second", new Coordinates(28.61, 77.21))));
        var service = new TripRoutes(builder.build());
        assertThat(service.calculate(planner, TripRoutes.Mode.CYCLING, false).route()).isNull();
        var routed = service.calculate(planner, TripRoutes.Mode.CYCLING, true);
        assertThat(routed.state()).isEqualTo(State.AVAILABLE);
        assertThat(routed.route().kilometers()).isEqualTo(1.02);
        server.verify();
    }

    @Test
    void nearbyShowsActualNamedNodesAndTreatsMissingDataAsUnavailable() {
        var builder = RestClient.builder().baseUrl("https://nearby.example.test");
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(request -> {
                    assertThat(request.getURI().getPath()).isEqualTo("/api/interpreter");
                    assertThat(request.getURI().getQuery())
                            .isEqualTo("data=[out:json][timeout:3];node(around:1500,28.6,77.2)[amenity=restaurant][name];out 12;");
                })
                .andRespond(withSuccess("""
                        {"elements":[{"type":"node","lat":28.6,"lon":77.2,"tags":{"name":"Fixture cafe"}}]}
                        """, MediaType.APPLICATION_JSON));
        var discovery = new PlaceSearch(null, builder.build(), Clock.systemUTC());
        assertThat(discovery.nearby(null, PlaceSearch.Category.FOOD).state()).isEqualTo(State.UNAVAILABLE);
        assertThat(discovery.nearby(new Coordinates(28.6, 77.2), PlaceSearch.Category.FOOD).value())
                .containsExactly(new PlaceSearch.Place("Fixture cafe", new Coordinates(28.6, 77.2)));
        assertThatIllegalArgumentException().isThrownBy(() -> PlaceSearch.parseNearby(Map.of()));
        server.verify();
    }
}
