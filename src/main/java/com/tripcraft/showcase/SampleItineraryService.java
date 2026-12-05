package com.tripcraft.showcase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.tripcraft.showcase.SampleItinerary.Activity;
import com.tripcraft.showcase.SampleItinerary.Day;
import com.tripcraft.showcase.SampleItinerary.Journey;
import com.tripcraft.showcase.SampleItinerary.Payment;
import com.tripcraft.showcase.SampleItinerary.Stay;

@Service
public class SampleItineraryService {

    private final SampleItinerary itinerary = createItinerary();

    public SampleItinerary getItinerary() {
        return itinerary;
    }

    private SampleItinerary createItinerary() {
        LocalDate arrival = LocalDate.of(2027, 2, 12);
        LocalDate secondDay = arrival.plusDays(1);
        LocalDate departure = arrival.plusDays(2);

        return new SampleItinerary(
                "Three days in the Pink City", "Jaipur", arrival, departure,
                "A long weekend of sandstone landmarks, old-city markets and lakeside walks.",
                "/images/jaipur.jpg", "IN", new BigDecimal("15000.00"),
                List.of(
                        new Day(arrival, List.of(
                                freeActivity(12, 30, "See Hawa Mahal from the street", "Badi Chaupar"),
                                freeActivity(16, 0, "Walk through Johari Bazaar", "Old city"))),
                        new Day(secondDay, List.of(
                                freeActivity(9, 0, "Walk past Maota Lake", "Amer"),
                                freeActivity(16, 30, "Watch the light change at Jal Mahal", "Man Sagar Lake"))),
                        new Day(departure, List.of(
                                freeActivity(8, 30, "Stroll through Central Park", "C-Scheme"),
                                freeActivity(11, 0, "Browse the stalls at Bapu Bazaar", "Old city")))),
                new Stay("Sample guesthouse in Bani Park", arrival, departure, new BigDecimal("2500.00")),
                List.of(new Journey("Train", "Delhi", "Jaipur", arrival.atTime(6, 30),
                        arrival.atTime(10, 55), new BigDecimal("1000.00"))),
                List.of(new Payment("Guesthouse payment", new BigDecimal("4500.00"))));
    }

    private Activity freeActivity(int hour, int minute, String title, String location) {
        return new Activity(LocalTime.of(hour, minute), title, location, BigDecimal.ZERO);
    }
}
