package com.tripcraft.showcase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.tripcraft.showcase.SampleItinerary.Journey;
import com.tripcraft.showcase.SampleItinerary.Activity;
import com.tripcraft.showcase.SampleItinerary.Day;
import com.tripcraft.showcase.SampleItinerary.Payment;
import com.tripcraft.showcase.SampleItinerary.Stay;

final class InternationalSample {

    private InternationalSample() {
    }

    static SampleItinerary itinerary() {
        var start = LocalDate.of(2027, 2, 12);
        return new SampleItinerary("Tokyo weekend", "Tokyo", start, start.plusDays(2),
                "Test itinerary", "/images/kyoto.jpg", "JP", new BigDecimal("300.00"),
                List.of(new Day(start, List.of(new Activity(LocalTime.NOON, "Walk", "Tokyo", BigDecimal.ZERO)))),
                new Stay("Test stay", start, start.plusDays(2), new BigDecimal("50.00")),
                List.of(new Journey("Train", "Airport", "Tokyo", start.atTime(9, 0),
                        start.atTime(10, 0), new BigDecimal("20.00"))),
                List.of(new Payment("Stay payment", new BigDecimal("90.00"))));
    }
}
