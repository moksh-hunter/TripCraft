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
import java.util.Objects;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "trip")
public class Trip {
    public enum Status { PLANNED, IN_PROGRESS, COMPLETED, CANCELLED }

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
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
    private Status status;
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
        this.owner = Objects.requireNonNull(owner);
        this.name = requireLabel(name, 120);
        this.destinationLabel = requireLabel(destinationLabel, 150);
        this.destinationCountryCode = destinationCountryCode;
        this.currencyCode = TripCurrency.forCountry(destinationCountryCode);
        this.zoneId = Objects.requireNonNull(zone).getId();
        if (!ZoneId.getAvailableZoneIds().contains(zoneId) || zoneId.length() > 64) {
            throw new IllegalArgumentException("Trip requires a named time zone");
        }
        this.startDate = Objects.requireNonNull(startDate);
        this.endDate = Objects.requireNonNull(endDate);
        if (startDate.getYear() < 1000 || endDate.getYear() > 9999 || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Invalid trip date range");
        }
        this.budget = Objects.requireNonNull(budget).setScale(4, RoundingMode.UNNECESSARY);
        if (this.budget.signum() < 0 || this.budget.precision() > 19 || budget.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Budget must be nonnegative and fit the currency and database precision");
        }
        this.status = Status.PLANNED;
    }

    private static String requireLabel(String value, int maxLength) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength) {
            throw new IllegalArgumentException("Invalid trip label");
        }
        return value.strip();
    }

    public Long getId() { return id; }

    public String getName() { return name; }

    public String getDestinationCountryCode() { return destinationCountryCode; }

    public TripCurrency getCurrencyCode() { return currencyCode; }

    public LocalDate getStartDate() { return startDate; }

    public LocalDate getEndDate() { return endDate; }

    public BigDecimal getBudget() { return budget; }

    public Instant getCreatedAt() { return createdAt; }
}
