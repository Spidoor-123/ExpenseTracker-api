package com.sujay.expensetracker.expense;

import com.sujay.expensetracker.common.PageResponse;
import com.sujay.expensetracker.common.ResourceNotFoundException;
import com.sujay.expensetracker.expense.ExpenseDtos.CategoryTotal;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseFilter;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseRequest;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseResponse;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseSummary;
import com.sujay.expensetracker.user.User;
import com.sujay.expensetracker.user.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;

    public ExpenseService(ExpenseRepository expenseRepository, UserRepository userRepository) {
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ExpenseResponse create(Long userId, ExpenseRequest req) {
        User owner = userRepository.getReferenceById(userId);
        Expense expense = new Expense(req.title().trim(), req.description(), req.amount(), req.category(),
                req.date(), owner);
        return ExpenseResponse.from(expenseRepository.save(expense));
    }

    public ExpenseResponse get(Long userId, Long id) {
        return ExpenseResponse.from(findOwned(userId, id));
    }

    public PageResponse<ExpenseResponse> list(Long userId, ExpenseFilter filter, Pageable pageable) {
        validateRanges(filter);
        return PageResponse.from(expenseRepository
                .findAll(ExpenseSpecifications.forUser(userId, filter), pageable)
                .map(ExpenseResponse::from));
    }

    @Transactional
    public ExpenseResponse update(Long userId, Long id, ExpenseRequest req) {
        Expense expense = findOwned(userId, id);
        expense.update(req.title().trim(), req.description(), req.amount(), req.category(), req.date());
        return ExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    @Transactional
    public void delete(Long userId, Long id) {
        expenseRepository.delete(findOwned(userId, id));
    }

    public ExpenseSummary summary(Long userId, LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate != null ? endDate : LocalDate.now();
        LocalDate start = startDate != null ? startDate : end.withDayOfMonth(1);
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("startDate must not be after endDate");
        }
        List<CategoryTotal> byCategory = expenseRepository.totalsByCategory(userId, start, end);
        BigDecimal total = byCategory.stream().map(CategoryTotal::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        long count = byCategory.stream().mapToLong(CategoryTotal::count).sum();
        return new ExpenseSummary(start, end, total, count, byCategory);
    }

    /** Another user's expense is reported as "not found" so ids of other users' data are not revealed. */
    private Expense findOwned(Long userId, Long id) {
        return expenseRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense " + id + " not found"));
    }

    private static void validateRanges(ExpenseFilter f) {
        if (f.startDate() != null && f.endDate() != null && f.startDate().isAfter(f.endDate())) {
            throw new IllegalArgumentException("startDate must not be after endDate");
        }
        if (f.minAmount() != null && f.maxAmount() != null && f.minAmount().compareTo(f.maxAmount()) > 0) {
            throw new IllegalArgumentException("minAmount must not be greater than maxAmount");
        }
    }
}
