package com.tripcraft.weather;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import com.tripcraft.integration.ProviderCache.State;
import com.tripcraft.map.Coordinates;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class WeatherProviderTests {
    @Test
    void forecastUsesDestinationTimezoneAndFallsBackAfterRateLimit() {
        var builder = RestClient.builder().baseUrl("https://weather.example.test");
        var server = MockRestServiceServer.bindTo(builder).build();
        String request = "https://weather.example.test/v1/forecast?latitude=28.61&longitude=77.23&timezone=Asia%2FKolkata"
                + "&current=temperature_2m&daily=temperature_2m_min%2Ctemperature_2m_max%2Cprecipitation_probability_max%2Cwind_speed_10m_max%2Cweather_code&forecast_days=7";
        server.expect(requestTo(request)).andRespond(withSuccess("""
                {"daily":{"time":["2026-12-10"], "temperature_2m_min":[21], "temperature_2m_max":[36],
                "precipitation_probability_max":[60], "wind_speed_10m_max":[50], "weather_code":[95]},
                "current":{"temperature_2m":24}}
                """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(request)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "90"));
        server.expect(requestTo(request)).andRespond(withException(new java.net.SocketTimeoutException("fixture timeout")));
        var clock = new TestClock();
        var weather = new OpenMeteoWeather(builder.build(), clock);
        var point = new Coordinates(28.61234, 77.23234);
        var zone = ZoneId.of("Asia/Kolkata");
        var initial = weather.forecast(point, zone);
        assertThat(initial.state()).isEqualTo(State.AVAILABLE);
        assertThat(initial.value().currentTemperature()).isEqualTo(24.0);
        var forecast = initial.value().days().getFirst();
        assertThat(forecast.date().toString()).isEqualTo("2026-12-10");
        assertThat(forecast.description()).isEqualTo("Thunderstorms");
        assertThat(new WeatherAdvisories(60, 35, 45).forDay(forecast, true)).hasSize(3);
        clock.now = clock.now.plus(Duration.ofMinutes(21));
        var stale = weather.forecast(point, zone);
        assertThat(stale.state()).isEqualTo(State.STALE);
        assertThat(stale.fetchedAt()).isEqualTo(initial.fetchedAt());
        assertThat(weather.forecast(point, zone)).isEqualTo(stale);
        clock.now = clock.now.plus(Duration.ofHours(3));
        assertThat(weather.forecast(point, zone).state()).isEqualTo(State.UNAVAILABLE);
        server.verify();
    }

    @Test
    void disabledAndMissingDataStayExplicit() {
        var weather = new OpenMeteoWeather(false);
        assertThat(weather.forecast(new Coordinates(0, 0), ZoneOffset.UTC).state()).isEqualTo(State.DISABLED);
        var onlyDate = OpenMeteoWeather.parse(Map.of("daily", Map.of("time", List.of("2026-12-10"))));
        var day = onlyDate.days().getFirst();
        assertThat(day.description()).isEqualTo("Conditions unavailable");
        assertThat(new WeatherAdvisories(60, 35, 45).forDay(day, true)).containsExactly("Some advisory inputs are unavailable.");
        assertThatIllegalArgumentException().isThrownBy(() -> OpenMeteoWeather.parse(Map.of("daily", Map.of("time", List.of("invalid")))));
    }

    static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-09T20:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
