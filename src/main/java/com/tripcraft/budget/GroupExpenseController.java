package com.tripcraft.budget;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.collaboration.CollaborationService;
import com.tripcraft.settlement.GroupMoney;
import com.tripcraft.settlement.Settlements;
import com.tripcraft.trip.TripPersistence;
import com.tripcraft.trip.TripScope;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/trips/{trip}/settlements")
@Profile({"mysql", "mysql-test"})
class GroupExpenseController {
    private final GroupExpenses group;
    private final Settlements settlements;
    private final CollaborationService members;
    private final TripPersistence trips;
    private final TripScope scope;
    private final BudgetLinks links;

    GroupExpenseController(GroupExpenses group, Settlements settlements, CollaborationService members,
                           TripPersistence trips, TripScope scope, BudgetLinks links) {
        this.group = group;
        this.settlements = settlements;
        this.members = members;
        this.trips = trips;
        this.scope = scope;
        this.links = links;
    }

    @GetMapping
    String workspace(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip,
                     @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("trip", trips.detail(actor.accountId(), trip));
        var ledger = settlements.dashboard(actor.accountId(), trip, page);
        model.addAttribute("ledger", ledger);
        model.addAttribute("memberNames", ledger.balances().stream().collect(java.util.stream.Collectors.toMap(
                Settlements.Balance::user, Settlements.Balance::name)));
        model.addAttribute("expenses", group.recent(actor.accountId(), trip));
        model.addAttribute("actorId", actor.accountId());
        model.addAttribute("submission", UUID.randomUUID());
        model.addAttribute("page", Math.clamp(page, 0, 1000));
        return "collaboration/settlements";
    }

    @GetMapping("/expense")
    String expenseForm(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip, Model model) {
        scope.requireEditor(actor.accountId(), trip);
        var view = trips.detail(actor.accountId(), trip);
        if (view.archived()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT);
        model.addAttribute("trip", view);
        model.addAttribute("members", members.activeMembers(actor.accountId(), trip));
        model.addAttribute("sources", links.options(trip, actor.accountId()));
        model.addAttribute("categories", Expense.Category.values());
        model.addAttribute("methods", GroupMoney.Method.values());
        model.addAttribute("today", LocalDate.now(ZoneId.of(view.zone())));
        model.addAttribute("actorId", actor.accountId());
        model.addAttribute("submission", UUID.randomUUID());
        return "collaboration/expense";
    }

    @PostMapping("/expense")
    String addExpense(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip, @RequestParam String title,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                      @RequestParam Expense.Category category, @RequestParam String amount, @RequestParam(required = false) Long payer,
                      @RequestParam GroupMoney.Method method, @RequestParam(defaultValue = "") String source,
                      @RequestParam UUID submission, @RequestParam(required = false) List<Long> participants,
                      @RequestParam MultiValueMap<String, String> fields, RedirectAttributes feedback) {
        scope.requireEditor(actor.accountId(), trip);
        try {
            var selected = participants == null ? List.<Long>of() : participants;
            if (selected.size() > CollaborationService.MAX_ACTIVE_MEMBERS || selected.isEmpty() && method != GroupMoney.Method.EQUAL) {
                throw new IllegalArgumentException("Choose between 1 and 50 participants.");
            }
            var portions = selected.stream().map(user -> new GroupMoney.Portion(user, switch (method) {
                case EXACT -> decimal(fields.getFirst("share_" + user), 2);
                case PERCENTAGE -> decimal(fields.getFirst("share_" + user), 4);
                default -> null;
            })).toList();
            group.add(actor.accountId(), trip, new GroupExpenses.Draft(title, date, category, decimal(amount, 2), payer,
                    method, source, submission), portions);
            feedback.addFlashAttribute("notice", "Shared expense saved to the trip ledger.");
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("notice", invalid.getMessage());
            return redirect(trip) + "/expense";
        }
        return redirect(trip);
    }

    @PostMapping("/expense/{id}/void")
    String voidExpense(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip, @PathVariable long id,
                       @RequestParam long version, RedirectAttributes feedback) {
        try {
            group.voidExpense(actor.accountId(), trip, id, version);
            feedback.addFlashAttribute("notice", "Shared expense voided.");
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("notice", invalid.getMessage());
        }
        return redirect(trip);
    }

    @PostMapping
    String record(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip, @RequestParam long payer,
                  @RequestParam long recipient, @RequestParam String amount, @RequestParam UUID submission,
                  RedirectAttributes feedback) {
        scope.requireEditor(actor.accountId(), trip);
        try {
            settlements.record(actor.accountId(), trip, payer, recipient, decimal(amount, 2), submission);
            feedback.addFlashAttribute("notice", "Self-reported reimbursement recorded.");
        } catch (IllegalArgumentException invalid) {
            feedback.addFlashAttribute("notice", invalid.getMessage());
        }
        return redirect(trip);
    }

    @PostMapping("/{id}/reverse")
    String reverse(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long trip, @PathVariable long id,
                   RedirectAttributes feedback) {
        settlements.reverse(actor.accountId(), trip, id);
        feedback.addFlashAttribute("notice", "Reimbursement reversed. Its original record remains in the history.");
        return redirect(trip);
    }

    private static BigDecimal decimal(String text, int scale) {
        if (text == null || text.length() > 21 || !text.matches("[0-9]{1,15}(\\.[0-9]{1," + scale + "})?")) {
            throw new IllegalArgumentException("Enter a valid nonnegative amount for each required field.");
        }
        return new BigDecimal(text);
    }

    private static String redirect(long trip) {
        return "redirect:/trips/" + trip + "/settlements";
    }
}
