package com.tripcraft.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Locale;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "app_user")
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 254)
    private String normalizedEmail;
    @Column(nullable = false, length = 255)
    private String passwordHash;
    @Column(nullable = false, length = 100)
    private String displayName;
    @Version
    private long version;
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected UserAccount() {
    }

    public UserAccount(String email, String encodedPassword, String displayName) {
        this.normalizedEmail = normalizeEmail(email);
        this.passwordHash = requireText(encodedPassword, 255);
        this.displayName = requireText(displayName, 100).strip();
    }

    public static String normalizeEmail(String email) {
        String normalized = requireText(email, 254).strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > 254 || !normalized.matches("[^@\\s]+@[^@\\s]+")) {
            throw new IllegalArgumentException("Invalid email identifier");
        }
        return normalized;
    }

    private static String requireText(String value, int maxLength) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw new IllegalArgumentException("Invalid account field");
        }
        return value;
    }

    public Long getId() { return id; }

    public String getNormalizedEmail() { return normalizedEmail; }

    public String getDisplayName() { return displayName; }

    public Instant getCreatedAt() { return createdAt; }

    String passwordHash() { return passwordHash; }

    void rename(String name) { this.displayName = requireText(name, 100).strip(); }

    void changePasswordHash(String hash) { this.passwordHash = requireText(hash, 255); }
}
