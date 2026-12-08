package com.tripcraft.trip;

import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.dao.OptimisticLockingFailureException;

@MappedSuperclass
public abstract class TripEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false, updatable = false)
    private Trip trip;
    @Version
    private long version;
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected TripEntry() {
    }

    protected TripEntry(Trip trip) {
        this.trip = trip;
    }

    public Long getId() {
        return id;
    }

    public long getVersion() {
        return version;
    }

    public void requireVersion(Long expected) {
        if (expected == null || version != expected) {
            throw new OptimisticLockingFailureException("Trip entry changed");
        }
    }
}
