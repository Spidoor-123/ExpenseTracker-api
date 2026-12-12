package com.sujay.expensetracker.expense;

import com.sujay.expensetracker.common.ResourceNotFoundException;
import com.sujay.expensetracker.expense.ExpenseDtos.CategoryTotal;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseFilter;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseRequest;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseResponse;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseSummary;
import com.sujay.expensetracker.user.Role;
import com.sujay.expensetracker.user.User;
import com.sujay.expensetracker.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;

    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private ExpenseService expenseService;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = new User("Alice", "alice@example.com", "hash", Role.USER);
        owner.setId(USER_ID);
    }

    @Test
    void createSavesExpenseForCurrentUser() {
        when(userRepository.getReferenceById(USER_ID)).thenReturn(owner);
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> {
            Expense e = inv.getArgument(0);
            e.setId(10L);
            return e;
        });

        ExpenseResponse response = expenseService.create(USER_ID, request("  Lunch  ", "12.50"));

        ArgumentCaptor<Expense> saved = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(saved.capture());
        assertThat(saved.getValue().getUser()).isSameAs(owner);
        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.title()).isEqualTo("Lunch");
        assertThat(response.amount()).isEqualByComparingTo("12.50");
    }

    @Test
    void getReturnsOwnedExpense() {
        when(expenseRepository.findByIdAndUserId(5L, USER_ID)).thenReturn(Optional.of(expense(5L)));

        assertThat(expenseService.get(USER_ID, 5L).id()).isEqualTo(5L);
    }

    @Test
    void getOtherUsersExpenseIsNotFound() {
        when(expenseRepository.findByIdAndUserId(5L, OTHER_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> expenseService.get(OTHER_USER_ID, 5L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("5");
    }

    @Test
    void updateChangesAllFields() {
        Expense existing = expense(5L);
        when(expenseRepository.findByIdAndUserId(5L, USER_ID)).thenReturn(Optional.of(existing));
        when(expenseRepository.saveAndFlush(existing)).thenReturn(existing);

        ExpenseRequest change = new ExpenseRequest("Dinner", "with team", new BigDecimal("40.00"),
                Category.ENTERTAINMENT, LocalDate.of(2026, 1, 2));
        ExpenseResponse response = expenseService.update(USER_ID, 5L, change);

        assertThat(response.title()).isEqualTo("Dinner");
        assertThat(response.description()).isEqualTo("with team");
        assertThat(response.amount()).isEqualByComparingTo("40.00");
        assertThat(response.category()).isEqualTo(Category.ENTERTAINMENT);
        assertThat(response.date()).isEqualTo(LocalDate.of(2026, 1, 2));
    }

    @Test
    void updateMissingExpenseThrowsAndSavesNothing() {
        when(expenseRepository.findByIdAndUserId(99L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> expenseService.update(USER_ID, 99L, request("x", "1.00")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(expenseRepository, never()).saveAndFlush(any());
    }

    @Test
    void deleteRemovesOwnedExpense() {
        Expense existing = expense(5L);
        when(expenseRepository.findByIdAndUserId(5L, USER_ID)).thenReturn(Optional.of(existing));

        expenseService.delete(USER_ID, 5L);

        verify(expenseRepository).delete(existing);
    }

    @Test
    void deleteOtherUsersExpenseIsNotFound() {
        when(expenseRepository.findByIdAndUserId(5L, OTHER_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> expenseService.delete(OTHER_USER_ID, 5L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(expenseRepository, never()).delete(any(Expense.class));
    }

    @Test
    void listRejectsInvertedDateRange() {
        ExpenseFilter filter = new ExpenseFilter(null, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1),
                null, null, null);

        assertThatThrownBy(() -> expenseService.list(USER_ID, filter, PageRequest.of(0, 10)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(expenseRepository);
    }

    @Test
    void listRejectsInvertedAmountRange() {
        ExpenseFilter filter = new ExpenseFilter(null, null, null, new BigDecimal("50"), new BigDecimal("10"), null);

        assertThatThrownBy(() -> expenseService.list(USER_ID, filter, PageRequest.of(0, 10)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void summaryAddsUpCategoryTotals() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        when(expenseRepository.totalsByCategory(USER_ID, start, end)).thenReturn(List.of(
                new CategoryTotal(Category.FOOD, new BigDecimal("30.50"), 3L),
                new CategoryTotal(Category.TRANSPORT, new BigDecimal("9.50"), 1L)));

        ExpenseSummary summary = expenseService.summary(USER_ID, start, end);

        assertThat(summary.total()).isEqualByComparingTo("40.00");
        assertThat(summary.count()).isEqualTo(4);
        assertThat(summary.byCategory()).hasSize(2);
    }

    @Test
    void summaryDefaultsToCurrentMonth() {
        LocalDate today = LocalDate.now();
        when(expenseRepository.totalsByCategory(USER_ID, today.withDayOfMonth(1), today)).thenReturn(List.of());

        ExpenseSummary summary = expenseService.summary(USER_ID, null, null);

        assertThat(summary.startDate()).isEqualTo(today.withDayOfMonth(1));
        assertThat(summary.endDate()).isEqualTo(today);
        assertThat(summary.total()).isEqualByComparingTo("0");
    }

    private static ExpenseRequest request(String title, String amount) {
        return new ExpenseRequest(title, null, new BigDecimal(amount), Category.FOOD, LocalDate.of(2026, 1, 1));
    }

    private Expense expense(Long id) {
        Expense e = new Expense("Lunch", null, new BigDecimal("12.50"), Category.FOOD, LocalDate.of(2026, 1, 1), owner);
        e.setId(id);
        return e;
    }
}
