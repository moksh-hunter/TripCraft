package com.tripcraft.personalization;

import static org.assertj.core.api.Assertions.*;

import com.tripcraft.itinerary.ActivityService;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class TravelDnaTests {
    @Test
    void rankingExplainsEvidenceAndIgnoresSensitiveOrMissingSignals() {
        var original = new ActivityService.Suggestion(5, "Gallery", "CULTURE", "", LocalTime.of(9, 0), LocalTime.of(10, 0),
                "HIGH", BigDecimal.ZERO);
        var form = new PreferenceForm(PreferenceForm.Pace.RELAXED, PreferenceForm.Style.CULTURE,
                PreferenceForm.Budget.ECONOMY, List.of("CULTURE"), PreferenceForm.Dietary.JAIN, "Private", null);
        var ranked = TravelDna.rank(original, form, new BigDecimal("1000"));
        assertThat(ranked.score()).isEqualTo(10);
        assertThat(ranked.reasons()).containsExactly("Matches a preferred activity category", "Matches your travel style",
                "Duration fits your preferred pace", "You gave this activity high priority");
        assertThat(TravelDna.rank(original, PreferenceForm.empty(null), BigDecimal.ZERO).reasons())
                .containsExactly("Previously saved for this destination");
    }
}
