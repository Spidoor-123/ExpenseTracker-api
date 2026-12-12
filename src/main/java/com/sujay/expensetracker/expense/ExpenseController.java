package com.sujay.expensetracker.expense;

import com.sujay.expensetracker.common.PageResponse;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseFilter;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseRequest;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseResponse;
import com.sujay.expensetracker.expense.ExpenseDtos.ExpenseSummary;
import com.sujay.expensetracker.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

@RestController
@RequestMapping("/api/expenses")
@Tag(name = "Expenses", description = "Create, read, update and delete your own expenses")
@SecurityRequirement(name = "bearerAuth")
public class ExpenseController {

    /** Fields clients may sort by; anything else is rejected instead of causing a server error. */
    private static final Set<String> SORTABLE = Set.of("date", "amount", "title", "category", "createdAt");

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    @Operation(summary = "Create an expense")
    public ResponseEntity<ExpenseResponse> create(@AuthenticationPrincipal UserPrincipal user,
                                                  @Valid @RequestBody ExpenseRequest request) {
        ExpenseResponse created = expenseService.create(user.id(), request);
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "List expenses with pagination, sorting and filters",
            description = "Example: /api/expenses?page=0&size=10&sort=amount,desc&category=FOOD&startDate=2026-01-01")
    public PageResponse<ExpenseResponse> list(
            @AuthenticationPrincipal UserPrincipal user,
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @Parameter(description = "Search text in title or description") @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 10, sort = "date", direction = Sort.Direction.DESC)
            Pageable pageable) {
        ExpenseFilter filter = new ExpenseFilter(category, startDate, endDate, minAmount, maxAmount, q);
        return expenseService.list(user.id(), filter, withSafeSort(pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one expense")
    public ExpenseResponse get(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return expenseService.get(user.id(), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace an expense")
    public ExpenseResponse update(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                  @Valid @RequestBody ExpenseRequest request) {
        return expenseService.update(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an expense")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        expenseService.delete(user.id(), id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @GetMapping("/summary")
    @Operation(summary = "Total spent and per-category totals",
            description = "Defaults to the current month when no dates are given")
    public ExpenseSummary summary(
            @AuthenticationPrincipal UserPrincipal user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return expenseService.summary(user.id(), startDate, endDate);
    }

    private static Pageable withSafeSort(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new IllegalArgumentException("Cannot sort by '" + order.getProperty()
                        + "'. Allowed: " + String.join(", ", SORTABLE.stream().sorted().toList()));
            }
        }
        // Tie-break on id so pages are stable when many rows share the same date/amount
        Sort sort = pageable.getSort().and(Sort.by(Sort.Direction.DESC, "id"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
