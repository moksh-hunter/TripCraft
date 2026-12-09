package com.tripcraft.weather;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class WeatherAdvisories {
    private final int rain;
    private final int heat;
    private final int wind;

    WeatherAdvisories(@Value("${TRIPCRAFT_WEATHER_RAIN:60}") int rain, @Value("${TRIPCRAFT_WEATHER_HEAT:35}") int heat,
                      @Value("${TRIPCRAFT_WEATHER_WIND:45}") int wind) {
        this.rain = Math.clamp(rain, 0, 100);
        this.heat = Math.clamp(heat, 20, 75);
        this.wind = Math.clamp(wind, 10, 500);
    }

    List<String> forDay(WeatherProvider.Day day, boolean outdoors) {
        List<String> messages = new ArrayList<>();
        if (outdoors && day.rain() != null && day.rain() >= rain) messages.add("Rain is possible during outdoor plans.");
        if (day.high() != null && day.high() >= heat) messages.add("High temperatures are forecast.");
        if (day.wind() != null && day.wind() >= wind) messages.add("Strong winds are forecast.");
        if (day.high() == null || day.wind() == null || outdoors && day.rain() == null) messages.add("Some advisory inputs are unavailable.");
        return List.copyOf(messages);
    }
}
