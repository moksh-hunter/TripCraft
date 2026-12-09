package com.tripcraft.map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import com.tripcraft.integration.ProviderCache.State;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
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
}
