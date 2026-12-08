package com.tripcraft.budget;

import com.tripcraft.trip.OwnedEntries;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

interface ExpenseRepository extends OwnedEntries<Expense> {
    Optional<Expense> findByTripIdAndTripOwnerIdAndSubmissionId(long trip, long actor, String submissionId);

    @Query("""
            select e from Expense e
            where e.trip.id = :trip and e.trip.owner.id = :actor and e.voidedAt is null
              and (:kind is null or e.kind = :kind) and (:category is null or e.category = :category)
              and (:search = '' or locate(lower(:search), lower(e.title)) > 0)
            order by e.incurredOn desc, e.id desc
            """)
    Page<Expense> ledger(long trip, long actor, Expense.Kind kind, Expense.Category category, String search, Pageable pageable);
}
