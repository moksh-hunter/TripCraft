package com.tripcraft.trip;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tripcraft.TripCraftApplication;
import com.tripcraft.account.UserAccount;
import com.tripcraft.account.UserAccountRepository;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("mysql-test")
class MySqlPersistenceIT {
    private static final LocalDate START = LocalDate.of(2027, 2, 12);
    private static final String TEST_URL = required("TRIPCRAFT_DB_TEST_URL");
    private static final String TEST_USER = required("TRIPCRAFT_DB_TEST_USERNAME");
    private static final String TEST_PASSWORD = required("TRIPCRAFT_DB_TEST_PASSWORD");
    private static final BigDecimal BUDGET = new BigDecimal("123456789012345.67");

    @DynamicPropertySource
    static void isolatedDatabase(DynamicPropertyRegistry registry) {
        var properties = connectionProperties();
        verifyIsolatedTarget();
        properties.forEach((key, value) -> registry.add(key, () -> value));
    }

    private static void verifyIsolatedTarget() {
        String catalog = TEST_URL.substring(TEST_URL.lastIndexOf('/') + 1);
        try (var connection = DriverManager.getConnection(TEST_URL, TEST_USER, TEST_PASSWORD);
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT DATABASE(), CURRENT_USER(), VERSION()")) {
            if (!result.next() || !catalog.equals(result.getString(1))
                    || !result.getString(2).startsWith(TEST_USER + "@") || !result.getString(3).startsWith("8.4.")) {
                throw new IllegalStateException("The MySQL server did not confirm the expected test schema, user and version");
            }
        } catch (SQLException error) {
            throw new IllegalStateException("Unable to verify the isolated MySQL target, SQL state " + error.getSQLState());
        }
    }

    private static Map<String, String> connectionProperties() {
        if (!TEST_URL.matches("jdbc:mysql://(?:localhost|127\\.0\\.0\\.1)(?::[0-9]+)?/tripcraft_test(?:_[a-z0-9_]+)?")
                || !TEST_USER.matches("tripcraft_test(?:_[a-z0-9_]+)?")) {
            throw new IllegalArgumentException("Integration tests require a dedicated loopback tripcraft_test schema and test user");
        }
        return Map.of("spring.datasource.url", TEST_URL, "spring.datasource.username", TEST_USER,
                "spring.datasource.password", TEST_PASSWORD);
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set " + key + " for the isolated MySQL integration suite");
        }
        return value;
    }

    @Autowired DataSource dataSource;
    @Autowired Flyway flyway;
    @Autowired JdbcTemplate sql;
    @Autowired UserAccountRepository users;
    @Autowired TripRepository trips;
    @Autowired TripPersistence persistence;
    @Autowired TransactionTemplate transaction;

    @Test
    void connectsToMySql84WithHikariAndValidatesRepeatableStartup() throws Exception {
        assertThat(dataSource).isInstanceOf(HikariDataSource.class);
        try (var connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getDatabaseProductVersion()).startsWith("8.4.");
        }
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("3");
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }

    @Test
    void persistsOwnedTripsAndRestartsAgainstCommittedData() {
        UserAccount owner = users.save(account());
        try {
            Trip india = trips.save(trip(owner, "IN", BUDGET));
            Trip japan = trips.save(trip(owner, "JP", BigDecimal.ZERO));
            assertThat(users.findByNormalizedEmail(owner.getNormalizedEmail())).isPresent();
            assertThat(persistence.findOwnedTrip(india.getId(), Long.MAX_VALUE)).isEmpty();
            assertThat(persistence.findOwnedTrip(japan.getId(), owner.getId()).orElseThrow().currency()).isEqualTo(TripCurrency.USD);
            try (var restarted = new SpringApplicationBuilder(TripCraftApplication.class)
                    .web(WebApplicationType.NONE).profiles("mysql-test")
                    .initializers(context -> TestPropertyValues.of(connectionProperties()).applyTo(context))
                    .run()) {
                var reloaded = restarted.getBean(TripRepository.class).findByIdAndOwnerId(india.getId(), owner.getId()).orElseThrow();
                assertThat(reloaded.getCurrencyCode()).isEqualTo(TripCurrency.INR);
                assertThat(reloaded.getDestinationCountryCode()).isEqualTo("IN");
                assertThat(reloaded.getBudget()).isEqualTo(BUDGET.setScale(4));
                assertThat(reloaded.getStartDate()).isEqualTo(START);
                assertThat(reloaded.getEndDate()).isEqualTo(START.plusDays(2));
                assertThat(reloaded.getCreatedAt()).isEqualTo(india.getCreatedAt().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
            }
        } finally {
            sql.update("DELETE FROM trip WHERE owner_id = ?", owner.getId());
            sql.update("DELETE FROM app_user WHERE id = ?", owner.getId());
        }
    }

    @Test
    void rejectsDuplicatesBrokenReferencesAndInvalidCheckConstraints() {
        transaction.executeWithoutResult(tx -> {
            tx.setRollbackOnly();
            UserAccount owner = users.save(account());
            Trip trip = trips.save(trip(owner, "IN", BigDecimal.ONE));
            assertThatThrownBy(() -> sql.update("""
                    INSERT INTO app_user (normalized_email, password_hash, display_name, created_at, updated_at)
                    SELECT normalized_email, password_hash, display_name, created_at, updated_at FROM app_user WHERE id = ?
                    """, owner.getId())).isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> sql.update("DELETE FROM app_user WHERE id = ?", owner.getId()))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> sql.update("UPDATE trip SET owner_id = ? WHERE id = ?", Long.MAX_VALUE, trip.getId()))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> sql.update("UPDATE trip SET currency_code = 'USD' WHERE id = ?", trip.getId()))
                    .hasRootCauseInstanceOf(SQLException.class).hasMessageContaining("ck_trip_country_currency");
            assertThatThrownBy(() -> sql.update("UPDATE trip SET budget = 1.2345 WHERE id = ?", trip.getId()))
                    .hasRootCauseInstanceOf(SQLException.class).hasMessageContaining("ck_trip_budget");
            assertThatThrownBy(() -> sql.update("UPDATE trip SET end_date = ? WHERE id = ?", START.minusDays(1), trip.getId()))
                    .hasRootCauseInstanceOf(SQLException.class).hasMessageContaining("ck_trip_dates");
        });
    }

    @Test
    void rollsBackAccountAndTripTogetherAfterFailure() {
        UserAccount owner = account();
        assertThatThrownBy(() -> transaction.executeWithoutResult(tx -> {
            users.save(owner);
            trips.save(trip(owner, "US", BigDecimal.TEN));
            throw new IllegalStateException("synthetic failure");
        })).isInstanceOf(IllegalStateException.class).hasMessage("synthetic failure");
        assertThat(users.findByNormalizedEmail(owner.getNormalizedEmail())).isEmpty();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM trip WHERE owner_id = ?", Long.class, owner.getId())).isZero();
    }

    @Test
    void rejectsInvalidDomainInputsBeforeWriting() {
        UserAccount owner = account();
        assertThatThrownBy(() -> trip(owner, "ZZ", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> trip(owner, "IN", new BigDecimal("2.001"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> trip(owner, "JP", new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UserAccount("invalid email", "fixture", "Fixture")).isInstanceOf(IllegalArgumentException.class);
    }

    private static UserAccount account() {
        return new UserAccount(UUID.randomUUID() + "@example.test", "fixture-encoded-value", "Fixture");
    }

    private static Trip trip(UserAccount owner, String country, BigDecimal budget) {
        return new Trip(owner, "Test itinerary", "Test destination", country, ZoneId.of("Asia/Kolkata"),
                START, START.plusDays(2), budget);
    }
}
