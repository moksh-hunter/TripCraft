package com.tripcraft.budget;

import com.tripcraft.trip.Trip;
import com.tripcraft.trip.TripEntry;
import com.tripcraft.trip.TripInputs;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Entity
class Expense extends TripEntry {
    enum Kind {
        PLANNED_EXTRA("Extra estimate"), ACTUAL("Actual payment");
        private final String label;
        Kind(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    enum Category {
        ACCOMMODATION("Accommodation"), TRANSPORTATION("Transportation"), FOOD("Food"),
        ACTIVITIES("Activities"), SHOPPING("Shopping"), EMERGENCY("Emergency"), MISCELLANEOUS("Miscellaneous");
        private final String label;
        Category(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    private String title;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Kind kind;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Category category;
    private LocalDate incurredOn;
    @Column(precision = 19, scale = 4)
    private BigDecimal amount;
    private String notes;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, updatable = false)
    private String submissionId;
    private Long activityId;
    private Long accommodationId;
    private Long transportationId;
    private String sourceLabel;
    private Instant voidedAt;
    private Long payerId;
    private String splitMethod;

    protected Expense() {
    }

    Expense(Trip trip, ExpenseForm form, BudgetLinks.Link link) {
        super(trip);
        kind = form.kind();
        submissionId = form.submission().toString();
        sourceLabel = "";
        apply(form, link);
    }

    void apply(ExpenseForm form, BudgetLinks.Link link) {
        if (kind == null || kind != form.kind() || form.category() == null) {
            throw new IllegalArgumentException("Choose a category. A ledger entry keeps its original type after creation.");
        }
        if (kind != Kind.ACTUAL && link.id() != null) {
            throw new IllegalArgumentException("Only actual payments may link to a travel record.");
        }
        BigDecimal proposed = TripInputs.amount(form.amount());
        if (proposed.signum() == 0) {
            throw new IllegalArgumentException("Enter an amount greater than zero.");
        }
        title = TripInputs.text(form.title(), 120, true);
        notes = TripInputs.text(form.notes(), 2000, false);
        category = form.category();
        incurredOn = TripInputs.date(form.date());
        amount = proposed;
        Long nextActivity = link.idFor(BudgetLinks.Source.ACTIVITY);
        Long nextStay = link.idFor(BudgetLinks.Source.ACCOMMODATION);
        Long nextJourney = link.idFor(BudgetLinks.Source.TRANSPORTATION);
        if (!Objects.equals(activityId, nextActivity) || !Objects.equals(accommodationId, nextStay)
                || !Objects.equals(transportationId, nextJourney)) {
            sourceLabel = link.label();
        }
        activityId = nextActivity;
        accommodationId = nextStay;
        transportationId = nextJourney;
    }

    boolean sameSubmission(Expense other) {
        return title.equals(other.title) && kind == other.kind && category == other.category
                && incurredOn.equals(other.incurredOn) && amount.compareTo(other.amount) == 0
                && notes.equals(other.notes) && Objects.equals(activityId, other.activityId)
                && Objects.equals(accommodationId, other.accommodationId)
                && Objects.equals(transportationId, other.transportationId)
                && Objects.equals(payerId, other.payerId) && Objects.equals(splitMethod, other.splitMethod);
    }

    ExpenseForm form() {
        return new ExpenseForm(title, kind, category, incurredOn, amount.setScale(2), notes, linkValue(),
                java.util.UUID.fromString(submissionId), getVersion());
    }

    String sourceLabel() { return sourceLabel; }
    Long payerId() { return payerId; }
    boolean shared() { return payerId != null; }

    void allocateTo(long payer, com.tripcraft.settlement.GroupMoney.Method method) {
        if (kind != Kind.ACTUAL) throw new IllegalArgumentException("Only an actual expense can be shared.");
        payerId = payer;
        splitMethod = method.name();
    }

    void requireIndividual() {
        if (shared()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Manage shared expenses in Settlements.");
    }

    void requireVisible() {
        if (voidedAt != null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    void remove() {
        voidedAt = Instant.now();
    }

    private String linkValue() {
        if (activityId != null) {
            return BudgetLinks.Source.ACTIVITY + ":" + activityId;
        }
        if (accommodationId != null) {
            return BudgetLinks.Source.ACCOMMODATION + ":" + accommodationId;
        }
        if (transportationId != null) {
            return BudgetLinks.Source.TRANSPORTATION + ":" + transportationId;
        }
        return "";
    }
}
