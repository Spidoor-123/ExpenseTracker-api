package com.sujay.expensetracker.expense;

import com.sujay.expensetracker.expense.ExpenseDtos.CategoryTotal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

    Optional<Expense> findByIdAndUserId(Long id, Long userId);

    /** Total spent and number of expenses per category, for one user and an inclusive date range. */
    @Query("""
            SELECT new com.sujay.expensetracker.expense.ExpenseDtos$CategoryTotal(e.category, SUM(e.amount), COUNT(e))
            FROM Expense e
            WHERE e.user.id = :userId AND e.date BETWEEN :startDate AND :endDate
            GROUP BY e.category
            ORDER BY SUM(e.amount) DESC
            """)
    List<CategoryTotal> totalsByCategory(@Param("userId") Long userId,
                                         @Param("startDate") LocalDate startDate,
                                         @Param("endDate") LocalDate endDate);
}
