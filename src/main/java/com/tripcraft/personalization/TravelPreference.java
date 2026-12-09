package com.tripcraft.personalization;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
class TravelPreference {
    @Id
    private Long userId;
    private String pace;
    private String travelStyle;
    private String budgetStyle;
    private String categories;
    private String dietary;
    private String accessibility;
    @Version
    private long version;
    @UpdateTimestamp
    private Instant updatedAt;

    protected TravelPreference() { }

    TravelPreference(long owner, PreferenceForm form) {
        userId = owner;
        update(form);
    }

    void update(PreferenceForm form) {
        pace = form.pace().name();
        travelStyle = form.style().name();
        budgetStyle = form.budget().name();
        categories = String.join(",", form.categoryNames());
        dietary = form.dietary().name();
        accessibility = form.accessibility() == null ? "" : form.accessibility().strip();
    }

    PreferenceForm form() {
        return new PreferenceForm(PreferenceForm.Pace.valueOf(pace), PreferenceForm.Style.valueOf(travelStyle),
                PreferenceForm.Budget.valueOf(budgetStyle), categories.isEmpty() ? java.util.List.of() : java.util.List.of(categories.split(",")),
                PreferenceForm.Dietary.valueOf(dietary), accessibility, version);
    }
}
