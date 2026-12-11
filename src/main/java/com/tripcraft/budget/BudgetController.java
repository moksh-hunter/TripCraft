package com.tripcraft.budget;

import com.tripcraft.account.AccountPrincipal;
import com.tripcraft.trip.EntryPages;
import com.tripcraft.trip.TripPersistence;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/trips/{tripId}/budget")
@Profile({"mysql", "mysql-test"})
class BudgetController {
    private final BudgetService budget;
    private final BudgetLinks links;
    private final TripPersistence trips;

    BudgetController(BudgetService budget, BudgetLinks links, TripPersistence trips) {
        this.budget = budget;
        this.links = links;
        this.trips = trips;
    }

    @ModelAttribute(value = "trip", binding = false)
    TripPersistence.View trip(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long tripId) {
        return trips.detail(actor.accountId(), tripId);
    }

    @GetMapping
    String dashboard(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                     @RequestParam(required = false) Expense.Kind kind,
                     @RequestParam(required = false) Expense.Category category,
                     @RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page, Model model) {
        String search = q.strip();
        search = search.substring(0, Math.min(search.length(), 100));
        model.addAttribute("budget", budget.dashboard(actor.accountId(), trip.id(), kind, category, search, page));
        model.addAttribute("q", search);
        model.addAttribute("kind", kind);
        model.addAttribute("category", category);
        choices(model);
        return "budget/index";
    }

    @GetMapping("/new")
    String newExpense(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                      Model model) {
        EntryPages.ownerEditable(trip);
        model.addAttribute("expenseForm", ExpenseForm.blank(LocalDate.now(ZoneId.of(trip.zone()))));
        return form(model, actor.accountId(), trip.id(), null);
    }

    @GetMapping("/{id}/edit")
    String edit(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                @PathVariable long id, Model model) {
        EntryPages.ownerEditable(trip);
        model.addAttribute("expenseForm", budget.form(actor.accountId(), trip.id(), id));
        return form(model, actor.accountId(), trip.id(), id);
    }

    @PostMapping({"", "/{id}/edit"})
    String save(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                @PathVariable(required = false) Long id, @Valid @ModelAttribute ExpenseForm expenseForm,
                BindingResult issues, Model model, RedirectAttributes feedback) {
        EntryPages.ownerEditable(trip);
        if (id != null) {
            budget.form(actor.accountId(), trip.id(), id);
        }
        if (!issues.hasErrors()) {
            try {
                budget.save(actor.accountId(), trip.id(), id, expenseForm);
                feedback.addFlashAttribute("notice", "Expense saved.");
                return "redirect:/trips/" + trip.id() + "/budget";
            } catch (IllegalArgumentException invalid) {
                issues.reject("expense.invalid", invalid.getMessage());
            }
        }
        return form(model, actor.accountId(), trip.id(), id);
    }

    @GetMapping("/{id}/remove")
    String confirm(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                   @PathVariable long id, Model model) {
        var form = budget.form(actor.accountId(), trip.id(), id);
        return EntryPages.confirm(model, trip, "budget", id, form.version(), form.title());
    }

    @PostMapping("/{id}/remove")
    String remove(@AuthenticationPrincipal AccountPrincipal actor, @ModelAttribute("trip") TripPersistence.View trip,
                  @PathVariable long id, @RequestParam long version, RedirectAttributes feedback) {
        budget.remove(actor.accountId(), trip.id(), id, version);
        feedback.addFlashAttribute("notice", "Expense removed from the ledger and totals.");
        return "redirect:/trips/" + trip.id() + "/budget";
    }

    private String form(Model model, long actor, long trip, Long id) {
        model.addAttribute("entryId", id);
        model.addAttribute("sources", links.options(trip, actor));
        choices(model);
        return "budget/form";
    }

    private static void choices(Model model) {
        model.addAttribute("kinds", Expense.Kind.values());
        model.addAttribute("categories", Expense.Category.values());
    }
}
