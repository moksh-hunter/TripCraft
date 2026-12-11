package com.tripcraft.budget;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

record ExpenseForm(@NotBlank @Size(max = 120) String title, @NotNull Expense.Kind kind,
                   @NotNull Expense.Category category, @NotNull @DateTimeFormat(iso = ISO.DATE) LocalDate date,
                   @NotNull BigDecimal amount, @Size(max = 2000) String notes, @Size(max = 60) String source,
                   @NotNull UUID submission, Long version) {
    static ExpenseForm blank(LocalDate date) {
        return new ExpenseForm("", Expense.Kind.ACTUAL, Expense.Category.MISCELLANEOUS, date, null, "", "",
                UUID.randomUUID(), null);
    }

    ExpenseForm withoutNotes() {
        return new ExpenseForm(title, kind, category, date, amount, "", source, submission, version);
    }
}
