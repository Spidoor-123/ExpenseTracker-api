package com.sujay.expensetracker.expense;

import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseFilter;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the WHERE clause for the list endpoint from whichever filters the client sent.
 */
public final class ExpenseSpecifications {

    private ExpenseSpecifications() {
    }

    public static Specification<Expense> forUser(Long userId, ExpenseFilter f) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));

            if (f.category() != null) {
                predicates.add(cb.equal(root.get("category"), f.category()));
            }
            if (f.startDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("date"), f.startDate()));
            }
            if (f.endDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("date"), f.endDate()));
            }
            if (f.minAmount() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), f.minAmount()));
            }
            if (f.maxAmount() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("amount"), f.maxAmount()));
            }
            if (f.q() != null && !f.q().isBlank()) {
                String pattern = "%" + escapeLike(f.q().trim().toLowerCase()) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern, '\\'),
                        cb.like(cb.lower(root.get("description")), pattern, '\\')));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
