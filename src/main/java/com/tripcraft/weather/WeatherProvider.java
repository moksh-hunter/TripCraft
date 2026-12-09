package com.tripcraft.weather;

import com.tripcraft.integration.ProviderCache;
import com.tripcraft.map.Coordinates;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

interface WeatherProvider {
    ProviderCache.Result<Forecast> forecast(Coordinates point, ZoneId zone);

    default Forecast freshForecast(Coordinates point, ZoneId zone) { return null; }

    record Forecast(Double currentTemperature, List<Day> days, String source) { }

    record Day(LocalDate date, Double low, Double high, Double rain, Double wind, Integer code) {
        public String description() {
            if (code == null) return "Conditions unavailable";
            return switch (code) {
                case 0 -> "Clear";
                case 1, 2, 3 -> "Partly cloudy or overcast";
                case 45, 48 -> "Fog";
                case 51, 53, 55, 56, 57 -> "Drizzle";
                case 61, 63, 65, 66, 67, 80, 81, 82 -> "Rain";
                case 71, 73, 75, 77, 85, 86 -> "Snow";
                case 95, 96, 99 -> "Thunderstorms";
                default -> "Conditions unavailable";
            };
        }

        public String icon() {
            return switch (description()) {
                case "Clear" -> "☀";
                case "Partly cloudy or overcast", "Fog" -> "☁";
                case "Rain", "Drizzle" -> "☂";
                case "Snow" -> "❄";
                case "Thunderstorms" -> "⚡";
                default -> "—";
            };
        }
    }
}
