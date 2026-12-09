package com.tripcraft.personalization;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

record PreferenceForm(@NotNull Pace pace, @NotNull Style style, @NotNull Budget budget,
                      @Size(max = 6) List<String> categories, @NotNull Dietary dietary,
                      @Size(max = 300) String accessibility, Long version) {
    enum Pace { UNSET, RELAXED, BALANCED, ACTIVE }
    enum Style { UNSET, CULTURE, NATURE, ADVENTURE, FOOD }
    enum Budget { UNSET, ECONOMY, BALANCED, PREMIUM }
    enum Dietary { UNSET, VEGETARIAN, JAIN, VEGAN, OTHER }

    static final List<String> CATEGORIES = List.of("SIGHTSEEING", "FOOD", "OUTDOORS", "CULTURE", "SHOPPING", "OTHER");

    static PreferenceForm empty(Long version) {
        return new PreferenceForm(Pace.UNSET, Style.UNSET, Budget.UNSET, List.of(), Dietary.UNSET, "", version);
    }

    List<String> categoryNames() {
        if (categories == null) return List.of();
        if (!CATEGORIES.containsAll(categories)) {
            throw new IllegalArgumentException("Choose supported activity categories.");
        }
        return CATEGORIES.stream().filter(categories::contains).toList();
    }
}
