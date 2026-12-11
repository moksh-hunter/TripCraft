package com.tripcraft.assistant;

import java.util.Locale;
import java.util.Optional;

interface AssistantModel {
    enum Topic {
        BUDGET("Read exact saved budget and recorded spending."),
        READINESS("Explain readiness and evidence coverage."),
        CONFLICTS("Find overlapping saved schedule entries."),
        ITINERARY("Read activities on the selected trip day."),
        SCENARIO("Explain projected spending and accommodation costs."),
        ROUTE("Compare a read-only route preview for the selected day."),
        WEATHER("Check for fresh cached forecast evidence."),
        PREFERENCES("Find saved activities matching the requesting traveler's preferences."),
        GROUP("Read shared balances and suggested repayments."),
        ALTERNATIVES("Review safe replanning options from saved trip records.");

        final String description;
        Topic(String description) { this.description = description; }
        String tool() { return "trip_" + name().toLowerCase(Locale.ROOT); }
    }

    Optional<Topic> select(String question);
}
