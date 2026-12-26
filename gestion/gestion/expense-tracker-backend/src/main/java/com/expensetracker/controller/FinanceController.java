package com.expensetracker.controller;

import com.expensetracker.model.FinanceData;
import com.expensetracker.services.FinanceService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import lombok.AllArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@AllArgsConstructor
@RequestMapping("/api")
public class FinanceController {
    private final FinanceService service;

    @GetMapping("/categories")
    public List<FinanceData.CategoryView> categories() {
        return service.categories();
    }

    @GetMapping("/categories/{id}")
    public FinanceData.CategoryView category(@PathVariable Long id) {
        return service.category(id);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public FinanceData.CategoryView createCategory(@Valid @RequestBody FinanceData.CategoryInput input) {
        return service.createCategory(input);
    }

    @PutMapping("/categories/{id}")
    public FinanceData.CategoryView updateCategory(@PathVariable Long id,
                                                    @Valid @RequestBody FinanceData.CategoryInput input) {
        return service.updateCategory(id, input);
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable Long id) {
        service.deleteCategory(id);
    }

    @GetMapping("/transactions")
    public List<FinanceData.TransactionView> transactions() {
        return service.transactions();
    }

    @GetMapping("/transactions/{id}")
    public FinanceData.TransactionView transaction(@PathVariable Long id) {
        return service.transaction(id);
    }

    @PostMapping("/transactions")
    @ResponseStatus(HttpStatus.CREATED)
    public FinanceData.TransactionView createTransaction(@Valid @RequestBody FinanceData.TransactionInput input) {
        return service.createTransaction(input);
    }

    @PutMapping("/transactions/{id}")
    public FinanceData.TransactionView updateTransaction(@PathVariable Long id,
            @Valid @RequestBody FinanceData.TransactionInput input) {
        return service.updateTransaction(id, input);
    }

    @DeleteMapping("/transactions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTransaction(@PathVariable Long id) {
        service.deleteTransaction(id);
    }

    @GetMapping("/budgets")
    public List<FinanceData.BudgetView> budgets() {
        return service.budgets();
    }

    @GetMapping("/budgets/{id}")
    public FinanceData.BudgetView budget(@PathVariable Long id) {
        return service.budget(id);
    }

    @PutMapping("/budgets")
    public FinanceData.BudgetView saveBudget(@Valid @RequestBody FinanceData.BudgetInput input) {
        return service.saveBudget(input);
    }

    @DeleteMapping("/budgets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBudget(@PathVariable Long id) {
        service.deleteBudget(id);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public void handleIntegrityConflict(DataIntegrityViolationException exception) {
        Throwable cause = exception.getCause();
        if (cause instanceof ConstraintViolationException violation && violation.getConstraintName() != null
                && violation.getConstraintName().toLowerCase(Locale.ROOT).contains("category_name_type_unique")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une categorie de ce nom existe deja pour ce type.", exception);
        }
        throw exception;
    }
}
