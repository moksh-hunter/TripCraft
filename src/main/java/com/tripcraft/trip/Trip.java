package com.tripcraft.trip;

import com.tripcraft.account.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "trip")
public class Trip {
    public enum Status {
        PLANNED("Upcoming"), IN_PROGRESS("Ongoing"), COMPLETED("Completed"), CANCELLED("Cancelled");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        boolean canBecome(Status next) {
            return this == next || this == PLANNED && (next == IN_PROGRESS || next == CANCELLED)
                    || this == IN_PROGRESS && (next == COMPLETED || next == CANCELLED);
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private UserAccount owner;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false, length = 150)
    private String destinationLabel;
    @Column(nullable = false, length = 2, columnDefinition = "CHAR(2)")
    private String destinationCountryCode;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3, columnDefinition = "CHAR(3)")
    private TripCurrency currencyCode;
    @Column(nullable = false, length = 64)
    private String zoneId;
    @Column(nullable = false)
    private LocalDate startDate;
    @Column(nullable = false)
    private LocalDate endDate;
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal budget;
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal emergencyReserve = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
    private Status status;
    @Column(nullable = false, length = 2000)
    private String notes;
    private Instant archivedAt;
    @Version
    private long version;
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected Trip() {
    }

    public Trip(UserAccount owner, String name, String destinationLabel, String destinationCountryCode,
                ZoneId zone, LocalDate startDate, LocalDate endDate, BigDecimal budget) {
        this(owner, new Details(name, destinationLabel, destinationCountryCode, zone, startDate, endDate, budget, ""));
    }

    Trip(UserAccount owner, Details details) {
        this.owner = Objects.requireNonNull(owner);
        apply(details);
        this.status = Status.PLANNED;
    }

    private void apply(Details details) {
        name = details.name();
        destinationLabel = details.destination();
        destinationCountryCode = details.country();
        currencyCode = details.currency();
        zoneId = details.zone().getId();
        startDate = details.start();
        endDate = details.end();
        budget = details.budget();
        notes = details.notes();
    }

    void edit(Details details, Status next, boolean currencyConfirmed) {
        if (archivedAt != null) {
            throw new IllegalArgumentException("Restore this trip before editing it.");
        }
        if (!status.canBecome(next)) {
            throw new IllegalArgumentException("That status change is unavailable for this trip.");
        }
        if (currencyCode != details.currency() && !currencyConfirmed) {
            throw new IllegalArgumentException("Review the budget and confirm the new currency. Amounts are never converted.");
        }
        if (emergencyReserve.compareTo(details.budget()) > 0
                || emergencyReserve.signum() > 0 && currencyCode != details.currency()) {
            throw new IllegalArgumentException("Adjust the emergency reserve in SmartBudget before changing the budget or currency.");
        }
        apply(details);
        status = next;
    }

    Trip duplicate() {
        final String suffix = " (copy)";
        int end = Math.min(name.length(), 120 - suffix.length());
        if (Character.isHighSurrogate(name.charAt(end - 1))) {
            end--;
        }
        return new Trip(owner, new Details(name.substring(0, end).stripTrailing() + suffix, destinationLabel,
                destinationCountryCode, ZoneId.of(zoneId), startDate, endDate, budget, notes));
    }

    void archive(Instant now) {
        if (archivedAt == null) {
            archivedAt = now.truncatedTo(ChronoUnit.MICROS);
        }
    }

    void restore() {
        archivedAt = null;
    }

    record Details(String name, String destination, String country, ZoneId zone, LocalDate start, LocalDate end,
                   BigDecimal budget, String notes) {
        Details {
            name = requireLabel(name, 120);
            destination = requireLabel(destination, 150);
            TripCurrency.forCountry(country);
            if (zone == null || !ZoneId.getAvailableZoneIds().contains(zone.getId()) || zone.getId().length() > 64) {
                throw new IllegalArgumentException("Select a named time zone.");
            }
            if (start == null || end == null || start.getYear() < 1000 || end.getYear() > 9999 || end.isBefore(start)) {
                throw new IllegalArgumentException("Enter a valid date range with an end date on or after the start.");
            }
            if (budget == null || budget.signum() < 0 || budget.stripTrailingZeros().scale() > 2
                    || (long) budget.precision() - budget.scale() > 15) {
                throw new IllegalArgumentException("Enter a nonnegative budget with at most 15 whole and 2 decimal digits.");
            }
            budget = budget.setScale(4, RoundingMode.UNNECESSARY);
            notes = notes == null ? "" : notes.strip();
            if (notes.length() > 2000) {
                throw new IllegalArgumentException("Notes must contain at most 2,000 characters.");
            }
        }

        TripCurrency currency() {
            return TripCurrency.forCountry(country);
        }
    }

    private static String requireLabel(String value, int maxLength) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength) {
            throw new IllegalArgumentException("Invalid trip label");
        }
        return value.strip();
    }

    public Long getId() { return id; }

    public long ownerId() { return owner.getId(); }

    public String getName() { return name; }

    public String getDestinationCountryCode() { return destinationCountryCode; }

    public TripCurrency getCurrencyCode() { return currencyCode; }

    public LocalDate getStartDate() { return startDate; }

    public LocalDate getEndDate() { return endDate; }

    public BigDecimal getBudget() { return budget; }

    public BigDecimal getEmergencyReserve() { return emergencyReserve; }

    public long getVersion() { return version; }

    public void applyBudget(BigDecimal amount, BigDecimal reserve) {
        BigDecimal next = TripInputs.amount(amount);
        BigDecimal allocation = TripInputs.amount(reserve);
        if (allocation.compareTo(next) > 0) {
            throw new IllegalArgumentException("The emergency reserve must fit within the trip budget.");
        }
        budget = next;
        emergencyReserve = allocation;
    }

    public Instant getCreatedAt() { return createdAt; }

    String destination() { return destinationLabel; }
    String zone() { return zoneId; }
    public ZoneId getZoneId() { return ZoneId.of(zoneId); }
    public boolean isArchived() { return archivedAt != null; }
    String notes() { return notes; }
    Status status() { return status; }
    long version() { return version; }
    boolean archived() { return archivedAt != null; }
}
