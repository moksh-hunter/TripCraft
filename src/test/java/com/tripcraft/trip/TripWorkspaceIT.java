package com.tripcraft.trip;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("mysql-test")
class TripWorkspaceIT {
    @DynamicPropertySource
    static void isolatedDatabase(DynamicPropertyRegistry registry) {
        MySqlPersistenceIT.isolatedDatabase(registry);
    }

    @LocalServerPort int port;
    @Autowired JdbcTemplate database;
    @Autowired TripRepository trips;
    @Autowired TransactionTemplate transaction;
    private final List<String> fixtures = new ArrayList<>();

    @AfterEach
    void deleteFixtures() {
        for (String email : fixtures) {
            database.update("DELETE FROM trip WHERE owner_id = (SELECT id FROM app_user WHERE normalized_email = ?)", email);
            database.update("DELETE FROM app_user WHERE normalized_email = ?", email);
        }
    }

    @Test
    void registrationLoginSessionFixationProfilePasswordAndLogout() throws Exception {
        Browser browser = new Browser();
        var forbidden = browser.post("/register", Map.of());
        assertThat(forbidden.statusCode()).isEqualTo(403);
        assertThat(browser.get("/trips").statusCode()).isEqualTo(302);
        String email = email();
        String password = password();
        String registration = browser.get("/register").body();
        var invalid = browser.post("/register", csrf(registration,
                Map.of("name", "", "email", "invalid", "password", "bad", "confirmPassword", "different")));
        assertThat(invalid.statusCode()).isEqualTo(200);
        assertThat(invalid.body()).contains("Review the form", "passwords must match").doesNotContain("value=\"different\"");
        assertThat(location(browser.post("/register", csrf(registration, registration(email.toUpperCase(Locale.ROOT), password)))))
                .endsWith("/login?registered");
        assertThat(database.queryForObject("SELECT password_hash FROM app_user WHERE normalized_email = ?", String.class, email))
                .startsWith("$2").isNotEqualTo(password);
        var duplicate = browser.post("/register", csrf(browser.get("/register").body(), registration(email, password)));
        assertThat(duplicate.body()).contains("create an account with those details");
        String login = browser.get("/login").body();
        assertThat(location(browser.post("/login", csrf(login, Map.of("email", email, "password", password()))))).endsWith("/login?error");
        String originalSession = browser.sessionId();
        assertThat(location(browser.post("/login", csrf(login, Map.of("email", email, "password", password, "redirect", "https://example.test")))))
                .endsWith("/trips");
        assertThat(browser.sessionId()).isNotEqualTo(originalSession);
        String profile = browser.get("/account").body();
        assertThat(profile).contains(email);
        assertThat(location(browser.post("/account", csrf(profile, Map.of("name", "Updated Traveler", "email", "ignored@example.test")))))
                .endsWith("/account");
        assertThat(browser.get("/account").body()).contains("Updated Traveler", email);
        var secondSession = new Browser();
        signIn(secondSession, email, password);
        String newPassword = password();
        String changeForm = browser.get("/account/password").body();
        assertThat(browser.post("/account/password", csrf(changeForm, Map.of(
                "currentPassword", password(), "password", newPassword, "confirmPassword", newPassword))).body())
                .contains("current password did not match");
        assertThat(location(browser.post("/account/password", csrf(changeForm, Map.of(
                "currentPassword", password, "password", newPassword, "confirmPassword", newPassword)))))
                .endsWith("/login?passwordChanged");
        assertThat(location(secondSession.get("/trips"))).endsWith("/login?expired");
        signIn(browser, email, newPassword);
        assertThat(browser.get("/logout").statusCode()).isEqualTo(403);
        assertThat(location(browser.post("/logout", csrf(browser.get("/trips").body(), Map.of())))).endsWith("/login?logout");
        assertThat(browser.get("/trips").statusCode()).isEqualTo(302);
    }

    @Test
    void tripLifecycleUsesOwnerScopedReadsWritesAndOptimisticVersions() throws Exception {
        Browser owner = registeredBrowser();
        Browser stranger = registeredBrowser();
        String create = owner.get("/trips/new").body();
        assertThat(create).contains("Create trip");
        assertThat(owner.post("/trips", csrf(create, trip("Invalid", "ZZ", "10.00"))).body()).contains("uppercase ISO");
        var reversed = new LinkedHashMap<>(trip("Invalid dates", "IN", "10.00"));
        reversed.put("end", "2027-01-01");
        assertThat(owner.post("/trips", csrf(create, reversed)).body()).contains("valid date range");
        String path = location(owner.post("/trips", csrf(create, trip("Jaipur journal", "IN", "12500.25"))));
        assertThat(path).matches("/trips/[0-9]+");
        String overview = owner.get(path).body();
        assertThat(overview).contains("Jaipur journal", "12,500.25", "INR", "&lt;script&gt;");
        assertThat(stranger.get(path).statusCode()).isEqualTo(404);
        String strangerToken = stranger.get("/trips/new").body();
        for (String action : List.of("/edit", "/duplicate", "/archive", "/restore")) {
            assertThat(stranger.post(path + action, csrf(strangerToken, Map.of("version", "0"))).statusCode()).isEqualTo(404);
        }
        assertThat(stranger.get("/trips").body()).doesNotContain("Jaipur journal");
        assertThat(owner.post(path + "/archive", Map.of("version", "0")).statusCode()).isEqualTo(403);
        String edit = owner.get(path + "/edit").body();
        var replacement = new LinkedHashMap<>(trip("Japan journal", "JP", "1234.56"));
        replacement.put("version", "0");
        replacement.put("status", "IN_PROGRESS");
        assertThat(owner.post(path + "/edit", csrf(edit, replacement)).body()).contains("confirm the new currency");
        replacement.put("currencyConfirmed", "true");
        assertThat(location(owner.post(path + "/edit", csrf(edit, replacement)))).endsWith(path);
        assertThat(owner.get(path).body()).contains("Japan journal", "1,234.56", "USD", "Ongoing");
        assertThat(owner.post(path + "/edit", csrf(edit, replacement)).statusCode()).isEqualTo(409);
        String copy = location(owner.post(path + "/duplicate", csrf(overview, Map.of("version", "1"))));
        assertThat(owner.get(copy).body()).contains("Japan journal (copy)", "Upcoming");
        assertThat(location(owner.post(path + "/archive", csrf(overview, Map.of("version", "1"))))).endsWith("/trips?archived=true");
        assertThat(owner.get("/trips?archived=true").body()).contains("Japan journal", "Archived trips");
        assertThat(owner.get(path + "/edit").statusCode()).isEqualTo(409);
        assertThat(location(owner.post(path + "/restore", csrf(overview, Map.of("version", "2"))))).endsWith(path);
        assertThat(owner.get("/trips?archived=true").body()).doesNotContain("Japan journal");
        assertThat(owner.get("/actuator/env").statusCode()).isEqualTo(404);
        assertThat(owner.get("/actuator/health").body()).isEqualTo("{\"status\":\"UP\"}");
    }

    @Test
    void listSearchSortFilterAndPaginationKeepOwnerBoundary() throws Exception {
        Browser browser = registeredBrowser();
        Browser another = registeredBrowser();
        String create = browser.get("/trips/new").body();
        for (int i = 9; i >= 0; i--) {
            assertThat(browser.post("/trips", csrf(create, trip("Coast " + i, "US", "10.00"))).statusCode()).isEqualTo(302);
        }
        assertThat(another.get("/trips?q=Coast").body()).contains("No matching trips").doesNotContain("Coast 9");
        String first = browser.get("/trips?q=Coast&sort=TITLE&status=PLANNED").body();
        assertThat(first).contains("Coast 0", "Coast 7", "Next").doesNotContain("Coast 8", "Coast 9");
        assertThat(first.indexOf("Coast 0")).isLessThan(first.indexOf("Coast 7"));
        assertThat(browser.get("/trips?q=Coast&sort=TITLE&status=PLANNED&page=1").body())
                .contains("Coast 8", "Coast 9", "Previous").doesNotContain("Coast 0");
        assertThat(browser.get("/trips?status=COMPLETED").body()).contains("No matching trips");
    }

    @Test
    void simultaneousVersionedWritesAcceptExactlyOneCommit() throws Exception {
        Browser browser = registeredBrowser();
        String ownerEmail = fixtures.getLast();
        long owner = database.queryForObject("SELECT id FROM app_user WHERE normalized_email = ?", Long.class, ownerEmail);
        String path = location(browser.post("/trips", csrf(browser.get("/trips/new").body(), trip("Original", "IN", "10"))));
        long tripId = Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
        var loaded = new CyclicBarrier(2);
        try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = workers.submit(() -> attemptConcurrentEdit(owner, tripId, "First", loaded));
            var second = workers.submit(() -> attemptConcurrentEdit(owner, tripId, "Second", loaded));
            assertThat(List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(database.queryForObject("SELECT version FROM trip WHERE id = ?", Long.class, tripId)).isEqualTo(1L);
        assertThat(database.queryForObject("SELECT name FROM trip WHERE id = ?", String.class, tripId)).isIn("First", "Second");
    }

    private boolean attemptConcurrentEdit(long owner, long tripId, String name, CyclicBarrier loaded) {
        try {
            transaction.executeWithoutResult(tx -> {
                Trip trip = trips.findByIdAndOwnerId(tripId, owner).orElseThrow();
                try {
                    loaded.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(error);
                } catch (java.util.concurrent.BrokenBarrierException | java.util.concurrent.TimeoutException error) {
                    throw new IllegalStateException(error);
                }
                trip.edit(new Trip.Details(name, "Destination", "IN", ZoneId.of("Asia/Kolkata"),
                        LocalDate.of(2027, 2, 12), LocalDate.of(2027, 2, 14), BigDecimal.TEN, ""),
                        Trip.Status.PLANNED, false);
            });
            return true;
        } catch (OptimisticLockingFailureException conflict) {
            return false;
        }
    }

    private Browser registeredBrowser() throws Exception {
        var browser = new Browser();
        String email = email();
        String password = password();
        assertThat(browser.post("/register", csrf(browser.get("/register").body(), registration(email, password))).statusCode())
                .isEqualTo(302);
        signIn(browser, email, password);
        return browser;
    }

    private static void signIn(Browser browser, String email, String password) throws Exception {
        assertThat(location(browser.post("/login", csrf(browser.get("/login").body(),
                Map.of("email", email, "password", password))))).endsWith("/trips");
    }

    private static Map<String, String> registration(String email, String password) {
        return Map.of("name", "Test Traveler", "email", email, "password", password, "confirmPassword", password);
    }

    private static Map<String, String> trip(String name, String country, String budget) {
        return Map.of("name", name, "destination", "Destination", "country", country, "zone", "Asia/Kolkata",
                "start", "2027-02-12", "end", "2027-02-14", "budget", budget, "notes", "<script>",
                "ownerId", "999999", "currencyCode", "INVALID");
    }

    private String email() {
        String email = UUID.randomUUID() + "@example.test";
        fixtures.add(email);
        return email;
    }

    private static String password() { return UUID.randomUUID().toString(); }

    private static Map<String, String> csrf(String html, Map<String, String> form) {
        var match = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(html);
        assertThat(match.find()).as("HTML form contains a CSRF token").isTrue();
        Map<String, String> data = new LinkedHashMap<>(form);
        data.put("_csrf", match.group(1));
        return data;
    }

    private static String location(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(302);
        return response.headers().firstValue("Location").orElseThrow();
    }

    private final class Browser {
        private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        private final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();

        HttpResponse<String> get(String path) throws Exception {
            return send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build());
        }

        HttpResponse<String> post(String path, Map<String, String> data) throws Exception {
            String form = data.entrySet().stream().map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                    .collect(Collectors.joining("&"));
            return send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build());
        }

        String sessionId() {
            return cookies.getCookieStore().getCookies().stream().filter(cookie -> cookie.getName().equals("JSESSIONID"))
                    .findFirst().orElseThrow().getValue();
        }

        private HttpResponse<String> send(HttpRequest request) throws Exception {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    }
}
