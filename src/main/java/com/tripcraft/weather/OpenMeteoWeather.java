package com.tripcraft.weather;

import com.tripcraft.integration.ProviderCache;
import com.tripcraft.integration.ProviderHttp;
import com.tripcraft.map.Coordinates;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@Profile({"mysql", "mysql-test"})
class OpenMeteoWeather implements WeatherProvider {
    private static final String VARIABLES =
            "temperature_2m_min,temperature_2m_max,precipitation_probability_max,wind_speed_10m_max,weather_code";
    private final RestClient client;
    private final ProviderCache<Key, Forecast> cache;

    @Autowired
    OpenMeteoWeather(@Value("${TRIPCRAFT_WEATHER_NONCOMMERCIAL:false}") boolean enabled) {
        this(enabled ? ProviderHttp.client("https://api.open-meteo.com") : null, Clock.systemUTC());
    }

    OpenMeteoWeather(RestClient client, Clock clock) {
        this.client = client;
        cache = new ProviderCache<>(clock, Duration.ofSeconds(2), Duration.ofMinutes(20), Duration.ofHours(3), 150);
    }

    @Override
    public ProviderCache.Result<Forecast> forecast(Coordinates point, ZoneId zone) {
        if (client == null) return ProviderCache.Result.disabled();
        var key = key(point, zone);
        return cache.fetch(key, () -> parse(client.get().uri("""
                /v1/forecast?latitude={lat}&longitude={lng}&timezone={zone}&current=temperature_2m&daily={daily}&forecast_days=7
                """.strip(), key.latitude, key.longitude, key.zone.getId(), VARIABLES).retrieve().body(Map.class)));
    }

    @Override
    public Forecast freshForecast(Coordinates point, ZoneId zone) {
        return cache.freshValue(key(point, zone));
    }

    private static Key key(Coordinates point, ZoneId zone) {
        return new Key(Math.round(point.latitude() * 100) / 100.0, Math.round(point.longitude() * 100) / 100.0, zone);
    }

    static Forecast parse(Object payload) {
        var root = ProviderHttp.object(payload);
        var daily = ProviderHttp.object(root.get("daily"));
        var dates = ProviderHttp.list(daily.get("time"), 7);
        List<Day> result = new ArrayList<>();
        LocalDate previous = null;
        for (int i = 0; i < dates.size(); i++) {
            LocalDate date;
            try {
                date = LocalDate.parse(String.valueOf(dates.get(i)));
            } catch (java.time.DateTimeException invalid) {
                throw new IllegalArgumentException("Invalid forecast date");
            }
            if (previous != null && !date.isAfter(previous)) {
                throw new IllegalArgumentException("Unordered forecast date");
            }
            previous = date;
            Double low = value(daily, "temperature_2m_min", i, -100, 75);
            Double high = value(daily, "temperature_2m_max", i, -100, 75);
            if (low != null && high != null && low > high) {
                throw new IllegalArgumentException("Invalid forecast temperature range");
            }
            Double code = value(daily, "weather_code", i, 0, 99);
            result.add(new Day(date, low, high, value(daily, "precipitation_probability_max", i, 0, 100),
                    value(daily, "wind_speed_10m_max", i, 0, 500), code == null ? null : code.intValue()));
        }
        Object current = root.get("current");
        Object temperature = current instanceof Map<?, ?> fields ? fields.get("temperature_2m") : null;
        return new Forecast(temperature == null ? null : ProviderHttp.number(temperature, -100, 75),
                List.copyOf(result), "Open-Meteo");
    }

    private static Double value(Map<?, ?> day, String key, int index, int minimum, int maximum) {
        Object raw = day.get(key);
        if (raw == null) return null;
        List<?> values = ProviderHttp.list(raw, 7);
        return index >= values.size() || values.get(index) == null ? null
                : ProviderHttp.number(values.get(index), minimum, maximum);
    }

    private record Key(double latitude, double longitude, ZoneId zone) { }
}
