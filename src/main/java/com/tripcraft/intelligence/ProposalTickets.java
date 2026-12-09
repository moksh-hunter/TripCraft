package com.tripcraft.intelligence;

import com.tripcraft.budget.SmartBudget;
import com.tripcraft.replanning.PlanB;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

@Component
class ProposalTickets {
    private static final String ATTRIBUTE = ProposalTickets.class.getName();

    sealed interface Action permits Budget, Route, Alternative { }
    record Budget(SmartBudget.Assumptions assumptions) implements Action { }
    record Route(LocalDate day) implements Action { }
    record Alternative(PlanB.Issue issue, PlanB.Candidate candidate) implements Action { }
    record Offer(long owner, TripSnapshot snapshot, Instant expires, Map<String, Action> choices) { }
    record Selection(TripSnapshot snapshot, Action action) { }

    synchronized List<String> issue(HttpSession session, long owner, TripSnapshot snapshot, List<? extends Action> choices) {
        var tokens = new LinkedHashMap<String, Action>();
        for (Action action : choices) tokens.put(UUID.randomUUID().toString(), action);
        session.setAttribute(ATTRIBUTE, new Offer(owner, snapshot, Instant.now().plusSeconds(900), Map.copyOf(tokens)));
        return List.copyOf(tokens.keySet());
    }

    synchronized Selection consume(HttpSession session, long owner, long trip, String token) {
        var candidate = session.getAttribute(ATTRIBUTE);
        if (!(candidate instanceof Offer offer) || offer.owner() != owner || offer.snapshot().id() != trip
                || token.length() != 36 || !offer.expires().isAfter(Instant.now()) || !offer.choices().containsKey(token)) {
            throw new OptimisticLockingFailureException("This preview expired or was already used. Create a fresh preview.");
        }
        session.removeAttribute(ATTRIBUTE);
        return new Selection(offer.snapshot(), offer.choices().get(token));
    }
}
