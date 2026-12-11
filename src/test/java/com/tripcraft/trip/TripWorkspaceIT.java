package com.tripcraft.trip;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripcraft.TripCraftApplication;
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
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.util.TestPropertyValues;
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
    @Autowired org.springframework.context.ApplicationEventPublisher events;
    @Autowired com.tripcraft.notifications.Notifications inbox;
    @Autowired com.tripcraft.budget.OfflineExpenses offlineExpenses;
    private final List<String> fixtures = new ArrayList<>();

    @AfterEach
    void deleteFixtures() {
        for (String email : fixtures) {
            for (String table : List.of("offline_expense_operation", "notification", "expense_share", "settlement", "trip_invitation", "trip_member",
                    "expense", "activity", "accommodation", "transportation")) {
                database.update("DELETE FROM " + table + " WHERE trip_id IN "
                        + "(SELECT t.id FROM trip t JOIN app_user u ON u.id=t.owner_id WHERE u.normalized_email=?)", email);
            }
            database.update("DELETE FROM trip WHERE owner_id = (SELECT id FROM app_user WHERE normalized_email = ?)", email);
        }
        for (String email : fixtures) {
            database.update("DELETE FROM notification WHERE user_id = (SELECT id FROM app_user WHERE normalized_email = ?)", email);
            database.update("DELETE FROM travel_preference WHERE user_id = (SELECT id FROM app_user WHERE normalized_email = ?)", email);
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

    @Test
    void itineraryOrdersMovesWarnsAndRejectsInvalidOrStaleChanges() throws Exception {
        Browser owner = registeredBrowser();
        String trip = coreTrip(owner, "Itinerary");
        String itinerary = trip + "/itinerary";
        var first = activity("Museum morning", "2027-02-12", "09:00", "10:30", "10.25");
        var second = activity("Market walk", "2027-02-12", "10:00", "11:00", "20.50");
        assertThat(save(owner, itinerary, first).statusCode()).isEqualTo(302);
        assertThat(save(owner, itinerary, second).statusCode()).isEqualTo(302);
        assertThat(save(owner, itinerary, activity("Out of range", "2027-02-11", "09:00", "10:00", "0")).body())
                .contains("Choose a day within this trip");
        assertThat(save(owner, itinerary, activity("Zero length", "2027-02-12", "09:00", "09:00", "0")).body())
                .contains("must end later on the same day");
        String list = owner.get(itinerary).body();
        assertThat(list).contains("Some activities overlap", "30.75", "Museum morning", "Market walk");
        long museum = entryId(trip, "activity", "title", "Museum morning");
        long market = entryId(trip, "activity", "title", "Market walk");
        assertThat(owner.post(itinerary + "/" + market + "/reorder", csrf(list, Map.of("version", "0", "direction", "UP"))).statusCode())
                .isEqualTo(302);
        String reordered = owner.get(itinerary).body();
        assertThat(reordered.indexOf("Market walk")).isLessThan(reordered.indexOf("Museum morning"));
        var moved = new LinkedHashMap<>(second);
        moved.put("day", "2027-02-13");
        moved.put("state", "SKIPPED");
        moved.put("version", "0");
        assertThat(owner.post(itinerary + "/" + market + "/edit", csrf(reordered, moved)).statusCode()).isEqualTo(409);
        moved.put("version", "1");
        assertThat(owner.post(itinerary + "/" + market + "/edit", csrf(reordered, moved)).statusCode()).isEqualTo(302);
        assertThat(owner.get(itinerary).body()).doesNotContain("Some activities overlap", "Market walk");
        assertThat(owner.get(itinerary + "?day=2027-02-13").body()).contains("Market walk", "Skipped");
        String remove = itinerary + "/" + museum + "/remove";
        String confirm = owner.get(remove).body();
        assertThat(confirm).contains("Remove entry?");
        assertThat(owner.post(remove, csrf(confirm, Map.of("version", "1"))).statusCode()).isEqualTo(302);
        assertThat(owner.get(itinerary).body()).contains("No activities yet");
    }

    @Test
    void logisticsUsesOccupiedNightsExactRatesAndEndpointTimeZones() throws Exception {
        Browser owner = registeredBrowser();
        String trip = coreTrip(owner, "Travel logistics");
        String accommodation = trip + "/accommodation";
        String transportation = trip + "/transportation";
        var stay = stay("Palace stay", "2027-02-12", "2027-02-14", "100.25");
        assertThat(save(owner, accommodation, stay).statusCode()).isEqualTo(302);
        assertThat(save(owner, accommodation, stay("Second stay", "2027-02-14", "2027-02-15", "50")).statusCode()).isEqualTo(302);
        assertThat(save(owner, accommodation, stay("No nights", "2027-02-12", "2027-02-12", "10")).body())
                .contains("by at least one night");
        assertThat(owner.get(accommodation).body()).contains("2 nights", "200.50", "Second stay");

        var journey = journey("Jaipur", "Dubai", "2027-02-12T13:00", "2027-02-12T12:00", "Asia/Dubai", "25.75");
        assertThat(save(owner, transportation, journey).statusCode()).isEqualTo(302);
        assertThat(owner.get(transportation).body()).contains("Dubai", "12:00", "Asia/Dubai", "25.75");
        assertThat(save(owner, transportation,
                journey("Jaipur", "Dubai", "2027-02-12T13:00", "2027-02-12T11:00", "Asia/Dubai", "25.75")).body())
                .contains("Arrival must occur after departure");
        long stayId = entryId(trip, "accommodation", "title", "Palace stay");
        long journeyId = entryId(trip, "transportation", "origin", "Jaipur");
        var stayEdit = new LinkedHashMap<>(stay);
        stayEdit.put("version", "998");
        var journeyEdit = new LinkedHashMap<>(journey);
        journeyEdit.put("version", "998");
        assertThat(owner.post(accommodation + "/" + stayId + "/edit", csrf(owner.get(accommodation).body(), stayEdit)).statusCode()).isEqualTo(409);
        assertThat(owner.post(transportation + "/" + journeyId + "/edit", csrf(owner.get(transportation).body(), journeyEdit)).statusCode()).isEqualTo(409);
        var shorter = new LinkedHashMap<>(trip("No early travel", "IN", "1000"));
        shorter.put("start", "2027-02-13");
        shorter.put("version", "0");
        shorter.put("status", "PLANNED");
        assertThat(owner.post(trip + "/edit", csrf(owner.get(trip + "/edit").body(), shorter)).body())
                .contains("The new dates would exclude");
    }

    @Test
    void ledgerKeepsEstimatesSeparatePreservesLinkedPaymentsAndRecalculates() throws Exception {
        Browser owner = registeredBrowser();
        String trip = coreTrip(owner, "Budget reconciliation");
        String budget = trip + "/budget";
        String lodging = trip + "/accommodation";
        assertThat(save(owner, lodging, stay("Riad", "2027-02-12", "2027-02-14", "300.25")).statusCode()).isEqualTo(302);
        long stayId = entryId(trip, "accommodation", "title", "Riad");
        assertThat(save(owner, trip + "/itinerary", activity("Admission", "2027-02-12", "09:00", "10:00", "20.25")).statusCode()).isEqualTo(302);
        assertThat(save(owner, trip + "/transportation", journey("Jaipur", "Delhi", "2027-02-12T09:00", "2027-02-12T10:00",
                "Asia/Kolkata", "25.75")).statusCode()).isEqualTo(302);
        assertThat(save(owner, budget, expense("Reserve", "PLANNED_EXTRA", "EMERGENCY", "10.50", "", UUID.randomUUID())).statusCode()).isEqualTo(302);
        UUID submission = UUID.randomUUID();
        var payment = expense("Deposit", "ACTUAL", "ACCOMMODATION", "1100.50", "ACCOMMODATION:" + stayId, submission);
        assertThat(save(owner, budget, payment).statusCode()).isEqualTo(302);
        assertThat(save(owner, budget, payment).statusCode()).isEqualTo(302);
        assertThat(owner.get(budget).body()).contains("657", "1,100.50", "343", "−₹100.50", "110.1% spent", "Actual spending exceeds");
        long expenseId = entryId(trip, "expense", "title", "Deposit");
        String removeStay = lodging + "/" + stayId + "/remove";
        assertThat(owner.post(removeStay, csrf(owner.get(removeStay).body(), Map.of("version", "0"))).statusCode()).isEqualTo(302);
        assertThat(owner.get(budget + "?kind=ACTUAL&category=ACCOMMODATION&q=Deposit").body())
                .contains("56.50", "1,100.50", "Stay · Riad").doesNotContain(">Reserve</h3>");
        try (var restarted = new SpringApplicationBuilder(TripCraftApplication.class)
                .web(WebApplicationType.NONE).profiles("mysql-test")
                .initializers(context -> TestPropertyValues.of(MySqlPersistenceIT.connectionProperties()).applyTo(context))
                .run()) {
            JdbcTemplate persisted = restarted.getBean(JdbcTemplate.class);
            assertThat(persisted.queryForObject("SELECT amount FROM expense WHERE id=?", BigDecimal.class, expenseId))
                    .isEqualByComparingTo("1100.50");
            assertThat(persisted.queryForObject("SELECT source_label FROM expense WHERE id=? AND accommodation_id IS NULL",
                    String.class, expenseId)).isEqualTo("Stay · Riad");
        }
        var edited = new LinkedHashMap<>(expense("Deposit", "ACTUAL", "ACCOMMODATION", "110.75", "", submission));
        edited.put("version", "0");
        String edit = budget + "/" + expenseId + "/edit";
        String token = owner.get(edit).body();
        assertThat(owner.post(edit, csrf(token, edited)).statusCode()).isEqualTo(409);
        edited.put("version", "1");
        assertThat(owner.post(edit, csrf(token, edited)).statusCode()).isEqualTo(302);
        assertThat(owner.get(budget).body()).contains("889.25", "Stay · Riad");
        String removeExpense = budget + "/" + expenseId + "/remove";
        assertThat(owner.post(removeExpense, csrf(owner.get(removeExpense).body(), Map.of("version", "2"))).statusCode()).isEqualTo(302);
        assertThat(owner.get(budget).body()).doesNotContain(">Deposit</h3>");
        var currency = new LinkedHashMap<>(trip("Currency change", "JP", "1000"));
        currency.put("status", "PLANNED");
        currency.put("version", "0");
        currency.put("currencyConfirmed", "true");
        assertThat(owner.post(trip + "/edit", csrf(owner.get(trip + "/edit").body(), currency)).body())
                .contains("dependent travel and ledger entries");
    }

    @Test
    void coreNestedRoutesRejectForeignOrMismatchedEntriesAndArchivedWrites() throws Exception {
        Browser owner = registeredBrowser();
        Browser stranger = registeredBrowser();
        String parent = coreTrip(owner, "Owner");
        String other = coreTrip(owner, "Other owned trip");
        String foreign = coreTrip(stranger, "Foreign trip");
        assertThat(save(owner, parent + "/itinerary", activity("Private activity", "2027-02-12", "09:00", "10:00", "0")).statusCode()).isEqualTo(302);
        assertThat(save(owner, parent + "/accommodation", stay("Private stay", "2027-02-12", "2027-02-13", "0")).statusCode()).isEqualTo(302);
        assertThat(save(owner, parent + "/transportation",
                journey("Private origin", "Delhi", "2027-02-12T09:00", "2027-02-12T10:00", "Asia/Kolkata", "0")).statusCode()).isEqualTo(302);
        assertThat(save(owner, parent + "/budget", expense("Private expense", "ACTUAL", "FOOD", "1", "", UUID.randomUUID())).statusCode()).isEqualTo(302);
        var routes = Map.of("itinerary", entryId(parent, "activity", "title", "Private activity"),
                "accommodation", entryId(parent, "accommodation", "title", "Private stay"),
                "transportation", entryId(parent, "transportation", "origin", "Private origin"),
                "budget", entryId(parent, "expense", "title", "Private expense"));
        for (var route : routes.entrySet()) {
            String section = "/" + route.getKey();
            String entry = "/" + route.getValue();
            assertThat(stranger.get(parent + section).statusCode()).isEqualTo(404);
            assertThat(owner.get(other + section + entry + "/edit").statusCode()).isEqualTo(404);
            assertThat(stranger.get(foreign + section + entry + "/remove").statusCode()).isEqualTo(404);
            assertThat(stranger.post(foreign + section + entry + "/remove",
                    csrf(stranger.get(foreign).body(), Map.of("version", "0"))).statusCode()).isEqualTo(404);
            assertThat(owner.post(parent + section + entry + "/remove", Map.of("version", "0")).statusCode()).isEqualTo(403);
        }
        assertThat(owner.post(parent + "/archive", csrf(owner.get(parent).body(), Map.of("version", "0"))).statusCode()).isEqualTo(302);
        assertThat(owner.get(parent + "/budget").body()).contains("Private expense", "Archived trip");
        assertThat(owner.post(parent + "/budget/" + routes.get("budget") + "/remove",
                csrf(owner.get(parent).body(), Map.of("version", "0"))).statusCode()).isEqualTo(409);
    }

    @Test
    void mapCoordinatesAreVersionedOwnerScopedAndProvideOnlyLocalFallbackByDefault() throws Exception {
        Browser owner = registeredBrowser();
        Browser other = registeredBrowser();
        String trip = coreTrip(owner, "Location test");
        String another = coreTrip(owner, "Other location test");
        String day = "2027-02-12";
        save(owner, trip + "/itinerary", activity("Museum & garden", day, "09:00", "10:00", "0"));
        save(owner, trip + "/itinerary", activity("Theatre", day, "11:00", "12:00", "0"));
        long museum = entryId(trip, "activity", "title", "Museum & garden");
        long theatre = entryId(trip, "activity", "title", "Theatre");
        String map = trip + "/map";
        String marker = map + "/ACTIVITY/" + museum;
        String page = owner.get(map).body();
        assertThat(page).contains("Map Explorer", "Museum &amp; garden", "Coordinates missing");
        Map<String, String> point = Map.of("version", "0", "day", day, "latitude", "28.610001", "longitude", "77.230000");
        assertThat(owner.post(marker, point).statusCode()).isEqualTo(403);
        assertThat(other.get(map).statusCode()).isEqualTo(404);
        assertThat(owner.post(another + "/map/ACTIVITY/" + museum, csrf(page, point)).statusCode()).isEqualTo(404);
        assertThat(owner.post(marker, csrf(page, point)).statusCode()).isEqualTo(302);
        assertThat(owner.post(marker, csrf(page, point)).statusCode()).isEqualTo(409);
        assertThat(owner.post(map + "/ACTIVITY/" + theatre,
                csrf(page, Map.of("version", "0", "day", day, "latitude", "28.7", "longitude", "77.2"))).statusCode()).isEqualTo(302);
        assertThat(owner.get(map + "?route=true").body()).contains("28.610001", "straight-line distance", "DISABLED");
        assertThat(owner.get(map + "?mode=PLANE").statusCode()).isEqualTo(400);
        assertThat(owner.get(trip + "/weather?load=true").body()).contains("next six days");
        assertThat(owner.post(marker, csrf(page, Map.of("version", "1", "day", day))).statusCode()).isEqualTo(302);
        assertThat(database.queryForObject("SELECT latitude FROM activity WHERE id=?", java.math.BigDecimal.class, museum)).isNull();
        assertThat(owner.post(trip + "/archive", csrf(page, Map.of("version", "0"))).statusCode()).isEqualTo(302);
        assertThat(owner.post(marker, csrf(page, Map.of("version", "2", "day", day))).statusCode()).isEqualTo(409);
    }

    @Test
    void preferencesRemainPrivateAndRecommendationsRequireAnExplicitOwnedAction() throws Exception {
        Browser owner = registeredBrowser();
        Browser other = registeredBrowser();
        String preference = "/account/travel-dna";
        String form = owner.get(preference).body();
        assertThat(form).contains("Travel DNA");
        var values = Map.of("pace", "RELAXED", "style", "CULTURE", "budget", "ECONOMY", "categories", "CULTURE",
                "dietary", "JAIN", "accessibility", "Private stairs note");
        assertThat(owner.post(preference, values).statusCode()).isEqualTo(403);
        assertThat(owner.post(preference, csrf(form, values)).statusCode()).isEqualTo(302);
        assertThat(owner.get(preference).body()).contains("Private stairs note");
        assertThat(other.get(preference).body()).doesNotContain("Private stairs note");
        String from = coreTrip(owner, "Previous visit");
        String to = coreTrip(owner, "Next visit");
        String day = "2027-02-12";
        save(owner, from + "/itinerary", activity("City gallery", day, "09:00", "10:00", "40"));
        long source = entryId(from, "activity", "title", "City gallery");
        String recommendations = to + "/recommendations";
        String ranked = owner.get(recommendations).body();
        assertThat(ranked).contains("City gallery", "Add to itinerary").doesNotContain("Private stairs note");
        assertThat(other.get(recommendations).statusCode()).isEqualTo(404);
        assertThat(owner.get(to + "/itinerary").body()).doesNotContain("City gallery");
        assertThat(owner.post(recommendations + "/" + source, Map.of("date", day)).statusCode()).isEqualTo(403);
        assertThat(location(owner.post(recommendations + "/" + source, csrf(ranked, Map.of("date", day))))).contains("/itinerary");
        assertThat(owner.get(to + "/itinerary").body()).contains("City gallery");
        assertThat(owner.get(recommendations).body()).doesNotContain("City gallery");
        assertThat(owner.post(preference + "/clear", csrf(form, Map.of("version", "0"))).statusCode()).isEqualTo(302);
        assertThat(owner.get(preference).body()).doesNotContain("Private stairs note");
    }

    @Test
    void planningPreviewsAreOwnerScopedNonDestructiveAndSingleUse() throws Exception {
        Browser owner = registeredBrowser();
        Browser outsider = registeredBrowser();
        String trip = coreTrip(owner, "Planning security");
        String smart = trip + "/smart-budget";
        String apply = trip + "/intelligence/apply";
        String initial = owner.get(smart).body();
        assertThat(initial).contains("SmartBudget");
        assertThat(owner.get(trip + "/intelligence").body()).contains("Assessment coverage", "Insufficient evidence");
        assertThat(outsider.get(trip + "/plan-b").statusCode()).isEqualTo(404);
        assertThat(owner.post(smart, Map.of("budget", "1200")).statusCode()).isEqualTo(403);
        var form = Map.of("budget", "1200", "percentReserve", "10");
        var preview = owner.post(smart, csrf(initial, form));
        assertThat(preview.statusCode()).isEqualTo(200);
        assertThat(preview.body()).contains("Current and scenario", "120.00");
        long tripId = Long.parseLong(trip.substring(trip.lastIndexOf('/') + 1));
        assertThat(database.queryForObject("SELECT budget FROM trip WHERE id=?", java.math.BigDecimal.class, tripId))
                .isEqualByComparingTo("1000");
        var submission = csrf(preview.body(), Map.of("ticket", planningTicket(preview.body())));
        assertThat(outsider.post(apply, csrf(outsider.get("/trips").body(), Map.of("ticket", planningTicket(preview.body()))))
                .statusCode()).isEqualTo(404);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> owner.post(apply, submission).statusCode());
            var second = pool.submit(() -> owner.post(apply, submission).statusCode());
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(302, 409);
        }
        assertThat(database.queryForObject("SELECT budget FROM trip WHERE id=?", java.math.BigDecimal.class, tripId))
                .isEqualByComparingTo("1200");
        assertThat(database.queryForObject("SELECT emergency_reserve FROM trip WHERE id=?", java.math.BigDecimal.class, tripId))
                .isEqualByComparingTo("120");
        var stale = owner.post(smart, csrf(owner.get(smart).body(), Map.of("budget", "1300")));
        assertThat(save(owner, trip + "/itinerary", activity("New schedule", "2027-02-12", "09:00", "10:00", "25"))
                .statusCode()).isEqualTo(302);
        assertThat(owner.post(apply, csrf(stale.body(), Map.of("ticket", planningTicket(stale.body()))))
                .statusCode()).isEqualTo(409);
        assertThat(database.queryForObject("SELECT budget FROM trip WHERE id=?", java.math.BigDecimal.class, tripId))
                .isEqualByComparingTo("1200");
    }

    @Test
    void routeAndPlanBApplyAtomicallyWithoutChangingFixedSlotsOrRecordedPayments() throws Exception {
        Browser owner = registeredBrowser();
        String trip = coreTrip(owner, "Route and disruption");
        String day = "2027-02-12";
        for (int index = 0; index < 3; index++) {
            assertThat(save(owner, trip + "/itinerary", activity("Stop " + index, day,
                    "0" + (7 + index) + ":00", "0" + (7 + index) + ":45", "20")).statusCode()).isEqualTo(302);
        }
        String map = trip + "/map";
        long fixed = entryId(trip, "activity", "title", "Stop 0");
        long first = entryId(trip, "activity", "title", "Stop 1");
        long second = entryId(trip, "activity", "title", "Stop 2");
        for (var point : Map.of(fixed, ".25", first, ".02", second, ".22").entrySet()) {
            assertThat(owner.post(map + "/ACTIVITY/" + point.getKey(), csrf(owner.get(map).body(),
                    Map.of("day", day, "version", "0", "latitude", "0", "longitude", point.getValue()))).statusCode()).isEqualTo(302);
        }
        String route = trip + "/route-iq";
        String page = owner.get(route).body();
        assertThat(page).contains("RouteIQ");
        assertThat(owner.post(route + "/lock/" + fixed, csrf(page, Map.of("day", day, "version", "1", "locked", "true")))
                .statusCode()).isEqualTo(302);
        String preview = owner.post(route, csrf(page, Map.of("day", day))).body();
        assertThat(preview).contains("Apply route changes", "straight-line", "07:00–07:45", "08:00–08:45", "09:00–09:45");
        assertThat(activityTime(second)).isEqualTo(java.time.LocalTime.of(9, 0));
        String apply = trip + "/intelligence/apply";
        assertThat(owner.post(apply, csrf(preview, Map.of("ticket", planningTicket(preview)))).statusCode()).isEqualTo(302);
        assertThat(activityTime(second)).isEqualTo(java.time.LocalTime.of(8, 0));
        assertThat(activityTime(fixed)).isEqualTo(java.time.LocalTime.of(7, 0));
        assertThat(save(owner, trip + "/budget", expense("Actual payment", "ACTUAL", "ACTIVITIES", "5.50", "", UUID.randomUUID()))
                .statusCode()).isEqualTo(302);
        String plan = trip + "/plan-b";
        var options = owner.post(plan, csrf(owner.get(plan).body(), Map.of("issue", "CANCELLATION", "activity", String.valueOf(second))));
        assertThat(options.statusCode()).isEqualTo(200);
        assertThat(options.body()).contains("Traveler report", "Skip Stop 2");
        String ticket = planningTicket(options.body());
        assertThat(owner.post(apply, csrf(options.body(), Map.of("ticket", ticket))).statusCode()).isEqualTo(302);
        assertThat(owner.post(apply, csrf(options.body(), Map.of("ticket", ticket))).statusCode()).isEqualTo(409);
        assertThat(database.queryForObject("SELECT state FROM activity WHERE id=?", String.class, second)).isEqualTo("SKIPPED");
        long paid = entryId(trip, "expense", "title", "Actual payment");
        assertThat(database.queryForObject("SELECT amount FROM expense WHERE id=?", java.math.BigDecimal.class, paid))
                .isEqualByComparingTo("5.50");
    }

    private static String planningTicket(String html) {
        var matcher = Pattern.compile("name=\"ticket\" value=\"([^\"]+)\"").matcher(html);
        assertThat(matcher.find()).as("preview contains a server-issued ticket").isTrue();
        return matcher.group(1);
    }

    private java.time.LocalTime activityTime(long activity) {
        var calendar = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        return database.queryForObject("SELECT starts_at FROM activity WHERE id=?",
                (row, index) -> row.getTime(1, calendar).toLocalTime(), activity);
    }

    @Test
    void invitationScopeExpiryReplayAndRoleChangesProtectSharedWorkspaces() throws Exception {
        Browser owner = registeredBrowser();
        var editor = groupAccount();
        var viewer = groupAccount();
        var outsider = groupAccount();
        String trip = coreTrip(owner, "Shared coast trip");
        assertThat(editor.browser().get(trip).statusCode()).isEqualTo(404);
        long invitation = invite(owner, trip, editor, "EDITOR");
        String inboxPath = "/group-invitations/" + invitation + "/respond";
        assertThat(outsider.browser().post(inboxPath, csrf(outsider.browser().get("/group-invitations").body(),
                Map.of("accept", "true"))).statusCode()).isEqualTo(404);
        assertThat(editor.browser().post(inboxPath, Map.of("accept", "true")).statusCode()).isEqualTo(403);
        assertThat(respond(editor, invitation, true)).isEqualTo(302);
        assertThat(respond(editor, invitation, true)).isEqualTo(409);
        assertThat(editor.browser().get("/trips/shared").body()).contains("Shared coast trip");
        assertThat(editor.browser().get("/notifications").body()).contains("Trip invitation");
        assertThat(editor.browser().get(trip).body()).contains("Shared coast trip").doesNotContain("&lt;script&gt;");
        String smart = trip + "/smart-budget";
        var preview = owner.post(smart, csrf(owner.get(smart).body(), Map.of("budget", "1200")));
        var ticket = planningTicket(preview.body());
        assertThat(respond(viewer, invite(owner, trip, viewer, "VIEWER"), true)).isEqualTo(302);
        assertThat(owner.post(trip + "/intelligence/apply", csrf(preview.body(), Map.of("ticket", ticket))).statusCode()).isEqualTo(409);
        for (String section : List.of("itinerary", "accommodation", "transportation", "budget", "map", "weather", "recommendations",
                "intelligence", "smart-budget", "route-iq", "plan-b", "settlements")) {
            assertThat(viewer.browser().get(trip + "/" + section).statusCode()).as(section).isEqualTo(200);
        }
        var edit = activity("Editor planning", "2027-02-12", "11:00", "12:00", "0");
        assertThat(save(editor.browser(), trip + "/itinerary", edit).statusCode()).isEqualTo(302);
        String viewerPage = viewer.browser().get(trip + "/itinerary").body();
        assertThat(viewerPage).contains("Editor planning").doesNotContain(">Add activity</a>");
        assertThat(viewer.browser().post(trip + "/itinerary", csrf(viewerPage, edit)).statusCode()).isEqualTo(403);
        assertThat(viewer.browser().post(trip + "/route-iq", csrf(viewerPage, Map.of("day", "2027-02-12"))).statusCode()).isEqualTo(403);
        assertThat(viewer.browser().post(trip + "/archive", csrf(viewerPage, Map.of("version", "2"))).statusCode()).isEqualTo(403);
        assertThat(editor.browser().get(trip + "/budget/new").statusCode()).isEqualTo(403);
        String group = trip + "/group";
        String membership = group + "/members/" + editor.id();
        assertThat(editor.browser().post(membership, csrf(editor.browser().get(group).body(),
                Map.of("version", "0", "role", "OWNER"))).statusCode()).isEqualTo(403);
        assertThat(owner.post(membership, csrf(owner.get(group).body(),
                Map.of("version", "0", "role", "VIEWER"))).statusCode()).isEqualTo(302);
        assertThat(editor.browser().post(trip + "/itinerary", csrf(editor.browser().get(group).body(), edit)).statusCode()).isEqualTo(403);
        assertThat(owner.post(membership, csrf(owner.get(group).body(),
                Map.of("version", "1", "remove", "true"))).statusCode()).isEqualTo(302);
        assertThat(editor.browser().get(trip + "/map").statusCode()).isEqualTo(404);
        assertThat(editor.browser().get("/trips/shared").body()).doesNotContain("Shared coast trip");
        long expired = invite(owner, trip, outsider, "EDITOR");
        database.update("UPDATE trip_invitation SET expires_at=DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 1 DAY) WHERE id=?", expired);
        assertThat(respond(outsider, expired, true)).isEqualTo(409);
        long revoked = invite(owner, trip, outsider, "EDITOR");
        assertThat(owner.post(group + "/invitations/" + revoked + "/revoke", csrf(owner.get(group).body(), Map.of())).statusCode())
                .isEqualTo(302);
        assertThat(respond(outsider, revoked, true)).isEqualTo(409);
        assertThat(respond(outsider, invite(owner, trip, outsider, "VIEWER"), false)).isEqualTo(302);
        assertThat(outsider.browser().get(trip).statusCode()).isEqualTo(404);
    }

    @Test
    void sharesReimbursementsAndRevocationsConserveTheExistingLedger() throws Exception {
        Browser owner = registeredBrowser();
        var contributor = groupAccount();
        var viewer = groupAccount();
        String trip = coreTrip(owner, "Shared rail trip");
        assertThat(respond(contributor, invite(owner, trip, contributor, "EDITOR"), true)).isEqualTo(302);
        assertThat(respond(viewer, invite(owner, trip, viewer, "VIEWER"), true)).isEqualTo(302);
        String ledger = trip + "/settlements";
        long tripId = groupTripId(trip);
        long ownerId = database.queryForObject("SELECT owner_id FROM trip WHERE id=?", Long.class, tripId);
        var draft = new LinkedHashMap<>(Map.of("title", "Rail tickets", "date", "2027-02-12", "category", "TRANSPORTATION",
                "amount", "100.00", "payer", Long.toString(ownerId), "method", "SELECTED",
                "participants", ownerId + "," + contributor.id(), "submission", UUID.randomUUID().toString()));
        assertThat(viewer.browser().post(ledger + "/expense", csrf(viewer.browser().get(ledger).body(), draft)).statusCode()).isEqualTo(403);
        var form = csrf(owner.get(ledger + "/expense").body(), draft);
        assertThat(owner.post(ledger + "/expense", form).statusCode()).isEqualTo(302);
        assertThat(owner.post(ledger + "/expense", form).statusCode()).isEqualTo(302);
        var page = contributor.browser().get(ledger);
        assertThat(page.statusCode()).isEqualTo(200);
        var half = TripCurrency.INR.format(new BigDecimal("50.00"));
        assertThat(page.body()).contains("Rail tickets", half, "Record reimbursement");
        assertThat(database.queryForObject("SELECT COUNT(*) FROM expense WHERE trip_id=?", Long.class, tripId)).isEqualTo(1);
        assertThat(database.queryForObject("SELECT SUM(amount) FROM expense_share WHERE trip_id=?", BigDecimal.class, tripId))
                .isEqualByComparingTo("100");
        var suggested = Pattern.compile("name=\"amount\"[^>]*value=\"([^\"]+)\"").matcher(page.body());
        assertThat(suggested.find()).as("reimbursement form provides an amount").isTrue();
        assertThat(suggested.group(1)).isEqualTo("50.00");
        var first = csrf(page.body(), Map.of("payer", Long.toString(contributor.id()), "recipient", Long.toString(ownerId),
                "amount", suggested.group(1), "submission", UUID.randomUUID().toString()));
        var second = new LinkedHashMap<>(first);
        second.put("submission", UUID.randomUUID().toString());
        final var editorBrowser = contributor.browser();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> editorBrowser.post(ledger, first).statusCode());
            var b = pool.submit(() -> editorBrowser.post(ledger, second).statusCode());
            assertThat(List.of(a.get(), b.get())).containsOnly(302);
        }
        assertThat(database.queryForObject("SELECT COUNT(*) FROM settlement WHERE trip_id=?", Long.class, tripId)).isEqualTo(1);
        String savedSubmission = database.queryForObject("SELECT submission_id FROM settlement WHERE trip_id=?", String.class, tripId);
        var replay = savedSubmission.equals(first.get("submission")) ? first : second;
        assertThat(editorBrowser.post(ledger, replay).statusCode()).isEqualTo(302);
        assertThat(database.queryForObject("SELECT COUNT(*) FROM settlement WHERE trip_id=?", Long.class, tripId)).isEqualTo(1);
        assertThat(editorBrowser.get(ledger).body()).contains("Self-reported", "no outstanding group repayments");
        assertThat(database.queryForObject("SELECT SUM(amount) FROM expense WHERE trip_id=?", BigDecimal.class, tripId))
                .isEqualByComparingTo("100");
        assertThat(contributor.browser().get("/trips/analytics?from=2027-02-10&to=2027-02-16&trip=" + tripId).body())
                .contains("<dt>Actual</dt><dd>100.00</dd>", "Shared expenses: INR 100.00");
        assertThat(viewer.browser().get("/notifications").body()).contains("Shared expense", "Reimbursement recorded");
        long payment = database.queryForObject("SELECT id FROM settlement WHERE trip_id=?", Long.class, tripId);
        assertThat(owner.post(ledger + "/" + payment + "/reverse", csrf(owner.get(ledger).body(), Map.of())).statusCode()).isEqualTo(302);
        assertThat(owner.get(ledger).body()).contains("Reversed", half);
        assertThat(contributor.browser().post(trip + "/group/leave", csrf(contributor.browser().get(trip + "/group").body(),
                Map.of("version", "0"))).statusCode()).isEqualTo(302);
        assertThat(contributor.browser().get(ledger).statusCode()).isEqualTo(404);
        assertThat(owner.get(ledger).body()).contains(half, "Rail tickets");
    }

    @Test
    void inboxRemindersAreRecipientScopedIdempotentAndTransactional() throws Exception {
        var owner = groupAccount();
        var outsider = groupAccount();
        String trip = coreTrip(owner.browser(), "Local time reminder");
        long tripId = groupTripId(trip);
        var kind = com.tripcraft.notifications.TravelEvent.Kind.TRIP_START;
        transaction.executeWithoutResult(status -> {
            events.publishEvent(new com.tripcraft.notifications.TravelEvent(kind, "rollback-probe", tripId, 0, null));
            status.setRollbackOnly();
        });
        assertThat(database.queryForObject("SELECT COUNT(*) FROM notification WHERE event_key='rollback-probe'", Long.class)).isZero();
        java.time.Instant localTomorrow = java.time.Instant.parse("2027-02-10T20:00:00Z");
        inbox.generateReminders(0, localTomorrow);
        inbox.generateReminders(0, localTomorrow);
        long notice = database.queryForObject("SELECT id FROM notification WHERE trip_id=? AND user_id=?", Long.class, tripId, owner.id());
        assertThat(inbox.unread(owner.id())).isEqualTo(1);
        assertThat(outsider.browser().post("/notifications/" + notice + "/read",
                csrf(outsider.browser().get("/notifications").body(), Map.of())).statusCode()).isEqualTo(404);
        assertThat(owner.browser().get("/notifications?filter=UNREAD").body()).contains("Trip reminder", "Local time reminder");
        assertThat(owner.browser().post("/notifications/read-all", csrf(owner.browser().get("/notifications").body(), Map.of()))
                .statusCode()).isEqualTo(302);
        assertThat(inbox.unread(owner.id())).isZero();
        assertThat(owner.browser().get("/notifications?filter=READ").body()).contains("Trip reminder");
        String archived = coreTrip(owner.browser(), "Archived reminder");
        assertThat(owner.browser().post(archived + "/archive", csrf(owner.browser().get(archived).body(), Map.of("version", "0")))
                .statusCode()).isEqualTo(302);
        inbox.generateReminders(0, localTomorrow);
        assertThat(database.queryForObject("SELECT COUNT(*) FROM notification WHERE trip_id=?", Long.class, groupTripId(archived))).isZero();
    }

    private long invite(Browser owner, String trip, GroupAccount receiver, String role) throws Exception {
        String group = trip + "/group";
        assertThat(owner.post(group + "/invitations", csrf(owner.get(group).body(), Map.of("email", receiver.email(), "role", role)))
                .statusCode()).isEqualTo(302);
        return database.queryForObject("SELECT MAX(id) FROM trip_invitation WHERE trip_id=? AND recipient=?",
                Long.class, groupTripId(trip), receiver.email());
    }

    private int respond(GroupAccount account, long invitation, boolean accept) throws Exception {
        String path = "/group-invitations";
        return account.browser().post(path + "/" + invitation + "/respond",
                csrf(account.browser().get(path).body(), Map.of("accept", Boolean.toString(accept)))).statusCode();
    }

    private GroupAccount groupAccount() throws Exception {
        var browser = new Browser();
        String email = email();
        String password = password();
        assertThat(browser.post("/register", csrf(browser.get("/register").body(), registration(email, password))).statusCode()).isEqualTo(302);
        signIn(browser, email, password);
        return new GroupAccount(browser, email,
                database.queryForObject("SELECT id FROM app_user WHERE normalized_email=?", Long.class, email));
    }

    private static long groupTripId(String path) {
        return Long.parseLong(URI.create(path).getPath().substring(path.lastIndexOf('/') + 1));
    }

    @Test
    void analyticsReportsAndAssistantKeepCurrencyAndPrivateFieldsScoped() throws Exception {
        var owner = groupAccount();
        var viewer = groupAccount();
        var outsider = groupAccount();
        var browser = owner.browser();
        String trip = coreTrip(browser, "Private Jaipur report");
        String abroad = location(browser.post("/trips", csrf(browser.get("/trips/new").body(), trip("Tokyo report", "JP", "700"))));
        var stay = new LinkedHashMap<>(stay("Quiet courtyard", "2027-02-12", "2027-02-13", "300"));
        stay.put("reference", "PRIVATE-REFERENCE");
        stay.put("notes", "OWNER-ONLY-STAY-NOTE");
        stay.put("checkInTime", "13:15");
        assertThat(save(browser, trip + "/accommodation", stay).statusCode()).isEqualTo(302);
        assertThat(save(browser, trip + "/itinerary", activity("Local activity", "2027-02-12", "10:00", "11:00", "0"))
                .statusCode()).isEqualTo(302);
        assertThat(save(browser, trip + "/transportation", journey("Jaipur", "Delhi", "2027-02-13T09:30",
                "2027-02-13T13:45", "Asia/Kolkata", "0")).statusCode()).isEqualTo(302);
        assertThat(save(browser, trip + "/budget", expense("Private expense label", "ACTUAL", "FOOD", "24.53", "", UUID.randomUUID()))
                .statusCode()).isEqualTo(302);
        assertThat(save(browser, abroad + "/budget", expense("Tokyo meal", "ACTUAL", "FOOD", "12.54", "", UUID.randomUUID()))
                .statusCode()).isEqualTo(302);
        assertThat(respond(viewer, invite(browser, trip, viewer, "VIEWER"), true)).isEqualTo(302);
        String filter = "/trips/analytics?from=2027-02-10&to=2027-02-15";
        var dashboard = browser.get(filter);
        assertThat(dashboard.statusCode()).isEqualTo(200);
        assertThat(dashboard.body()).contains("Spending in INR", "Spending in USD", "24.53", "12.54", "300.00", "2027-02-11");
        assertThat(viewer.browser().get(filter).body()).contains("Spending in INR").doesNotContain("Spending in USD", "Tokyo report");
        assertThat(outsider.browser().get(filter).body()).contains("No trips match");
        assertThat(outsider.browser().get(filter + "&trip=" + groupTripId(trip)).statusCode()).isEqualTo(404);
        assertThat(browser.get("/trips/analytics?from=2027-02-15&to=2027-02-10").statusCode()).isEqualTo(400);
        var pdf = browser.download(trip + "/reports/summary");
        assertThat(pdf.statusCode()).isEqualTo(200);
        assertThat(pdf.headers().firstValue("Content-Disposition")).hasValue("attachment; filename=\"tripcraft-" + groupTripId(trip) + "-summary.pdf\"");
        assertThat(pdf.headers().firstValue("Cache-Control").orElseThrow()).contains("no-store");
        assertThat(pdfText(pdf.body())).contains("Private Jaipur report", "Quiet courtyard", "PRIVATE-REFERENCE",
                "OWNER-ONLY-STAY-NOTE", "Private expense label", "₹24.53", "10:00–11:00", "13:15 to 2027-02-13",
                "09:30 Asia/Kolkata to 2027-02-13 13:45 Asia/Kolkata");
        assertThat(pdfText(viewer.browser().download(trip + "/reports/summary").body()))
                .contains("Quiet courtyard", "₹24.53").doesNotContain("PRIVATE-REFERENCE", "OWNER-ONLY-STAY-NOTE", "Private expense label");
        assertThat(pdfText(browser.download(abroad + "/reports/budget").body())).contains("$12.54");
        assertThat(outsider.browser().download(trip + "/reports/budget").statusCode()).isEqualTo(404);
        var assistant = viewer.browser().get(trip + "/assistant");
        assertThat(assistant.statusCode()).isEqualTo(200);
        var question = csrf(assistant.body(), Map.of("question", "<script>show my current budget</script>"));
        assertThat(viewer.browser().post(trip + "/assistant", question).body())
                .contains("Rule-based assistance", "INR 24.53", "&lt;script&gt;show my current budget&lt;/script&gt;")
                .doesNotContain("OWNER-ONLY-STAY-NOTE");
        assertThat(viewer.browser().post(trip + "/assistant", csrf(assistant.body(),
                Map.of("question", "Will weather affect my itinerary?"))).body()).contains("No fresh saved forecast");
        assertThat(viewer.browser().post(trip + "/assistant", Map.of("question", "Budget")).statusCode()).isEqualTo(403);
        assertThat(outsider.browser().get(trip + "/assistant").statusCode()).isEqualTo(404);
    }

    @Test
    void offlineDraftSyncIsAuthorizedAtomicAndDurablyIdempotent() throws Exception {
        var owner = groupAccount();
        var viewer = groupAccount();
        var editor = groupAccount();
        var browser = owner.browser();
        String trip = coreTrip(browser, "Offline travel");
        assertThat(respond(viewer, invite(browser, trip, viewer, "VIEWER"), true)).isEqualTo(302);
        assertThat(respond(editor, invite(browser, trip, editor, "EDITOR"), true)).isEqualTo(302);
        String snapshot = trip + "/offline-snapshot";
        var ownerSnapshot = browser.get(snapshot);
        assertThat(ownerSnapshot.statusCode()).isEqualTo(200);
        assertThat(ownerSnapshot.headers().firstValue("Cache-Control")).hasValue("no-store");
        assertThat(ownerSnapshot.body()).contains("\"canRecord\":true").doesNotContain("<script>");
        assertThat(viewer.browser().get(snapshot).body()).contains("\"canRecord\":false");
        var session = browser.get("/trips/offline/session");
        var credentials = tools.jackson.databind.json.JsonMapper.builder().build().readTree(session.body());
        assertThat(credentials.get("token").asString()).isNotBlank();
        assertThat(new Browser().get(snapshot).statusCode()).isEqualTo(302);
        String version = database.queryForObject("SELECT version FROM trip WHERE id=?", String.class, groupTripId(trip));
        String path = trip + "/offline-expenses";
        Map<String, String> fields = new LinkedHashMap<>(Map.of("operation", UUID.randomUUID().toString(), "title", "Offline museum",
                "date", "2027-02-12", "category", "ACTIVITIES", "currency", "INR", "amount", "18.73", "version", version));
        String tripForm = browser.get(trip).body();
        assertThat(browser.post(path, fields).statusCode()).isEqualTo(403);
        assertThat(viewer.browser().post(path, csrf(viewer.browser().get(trip + "/assistant").body(), fields)).statusCode()).isEqualTo(403);
        assertThat(editor.browser().post(path, csrf(editor.browser().get(trip + "/assistant").body(), fields)).statusCode()).isEqualTo(403);
        fields.put("currency", "USD");
        assertThat(browser.post(path, csrf(tripForm, fields)).statusCode()).isEqualTo(409);
        fields.put("currency", "INR");
        fields.put("version", Long.toString(Long.parseLong(version) - 1));
        assertThat(browser.post(path, csrf(tripForm, fields)).body()).contains("The trip changed");
        fields.put("version", version);
        fields.put("amount", "18.731");
        assertThat(browser.post(path, csrf(tripForm, fields)).statusCode()).isEqualTo(400);
        fields.put("amount", "18.73");
        var form = csrf(tripForm, fields);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> browser.post(path, form).body());
            var second = workers.submit(() -> browser.post(path, form).body());
            assertThat(first.get() + second.get()).contains("\"APPLIED\"", "\"ALREADY_APPLIED\"");
        }
        assertThat(database.queryForObject("SELECT COUNT(*) FROM offline_expense_operation WHERE trip_id=?", Long.class, groupTripId(trip))).isEqualTo(1);
        assertThat(database.queryForObject("SELECT SUM(amount) FROM expense WHERE trip_id=?", BigDecimal.class, groupTripId(trip)))
                .isEqualByComparingTo("18.73");
        var rollback = UUID.randomUUID();
        transaction.executeWithoutResult(status -> {
            offlineExpenses.apply(owner.id(), groupTripId(trip), new com.tripcraft.budget.OfflineExpenses.Draft(
                    rollback, "Rolled back expense", com.tripcraft.budget.BudgetLedger.Category.FOOD,
                    LocalDate.of(2027, 2, 12), new BigDecimal("2.25"), TripCurrency.INR, Long.parseLong(version)));
            status.setRollbackOnly();
        });
        assertThat(database.queryForObject("SELECT COUNT(*) FROM offline_expense_operation WHERE operation_id=?",
                Long.class, rollback.toString())).isZero();
        assertThat(database.queryForObject("SELECT COUNT(*) FROM expense WHERE submission_id=?",
                Long.class, rollback.toString())).isZero();
        fields.put("amount", "19.00");
        assertThat(browser.post(path, csrf(tripForm, fields)).statusCode()).isEqualTo(409);
        assertThat(editor.browser().post(trip + "/group/leave", csrf(editor.browser().get(trip + "/group").body(), Map.of("version", "0")))
                .statusCode()).isEqualTo(302);
        assertThat(editor.browser().get(snapshot).statusCode()).isEqualTo(404);
        assertThat(browser.post(trip + "/archive", csrf(browser.get(trip).body(),
                Map.of("version", database.queryForObject("SELECT version FROM trip WHERE id=?", String.class, groupTripId(trip)))))
                .statusCode()).isEqualTo(302);
        assertThat(browser.post(path, csrf(tripForm, fields)).body()).contains("archived");
        var loggedOut = browser.post("/logout", csrf(browser.get("/trips").body(), Map.of()));
        assertThat(loggedOut.headers().firstValue("Clear-Site-Data")).hasValue("\"storage\"");
        assertThat(browser.get("/trips/offline/session").statusCode()).isEqualTo(302);
    }

    private static String pdfText(byte[] bytes) throws Exception {
        try (var document = org.apache.pdfbox.Loader.loadPDF(bytes)) {
            return new org.apache.pdfbox.text.PDFTextStripper().getText(document);
        }
    }

    private record GroupAccount(Browser browser, String email, long id) { }

    private String coreTrip(Browser owner, String name) throws Exception {
        return location(owner.post("/trips", csrf(owner.get("/trips/new").body(), trip(name, "IN", "1000"))));
    }

    private long entryId(String trip, String table, String column, String text) {
        long tripId = Long.parseLong(trip.substring(trip.lastIndexOf('/') + 1));
        return database.queryForObject("SELECT id FROM " + table + " WHERE trip_id=? AND " + column + "=?",
                Long.class, tripId, text);
    }

    private static HttpResponse<String> save(Browser browser, String path, Map<String, String> form) throws Exception {
        return browser.post(path, csrf(browser.get(path + "/new").body(), form));
    }

    private static Map<String, String> activity(String title, String day, String start, String end, String cost) {
        return Map.of("title", title, "day", day, "start", start, "end", end, "category", "CULTURE",
                "priority", "HIGH", "state", "PLANNED", "cost", cost);
    }

    private static Map<String, String> stay(String title, String checkIn, String checkOut, String rate) {
        return Map.of("title", title, "checkIn", checkIn, "checkOut", checkOut, "rate", rate, "kind", "HOTEL", "state", "BOOKED");
    }

    private static Map<String, String> journey(String origin, String destination, String start, String end, String zone, String cost) {
        return Map.of("origin", origin, "destination", destination, "departure", start, "arrival", end,
                "departureZone", "Asia/Kolkata", "arrivalZone", zone, "mode", "TRAIN", "state", "BOOKED", "cost", cost);
    }

    private static Map<String, String> expense(String title, String kind, String category, String amount, String source, UUID submission) {
        return Map.of("title", title, "kind", kind, "category", category, "amount", amount,
                "date", "2027-02-11", "source", source, "submission", submission.toString());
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

        HttpResponse<byte[]> download(String path) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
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
