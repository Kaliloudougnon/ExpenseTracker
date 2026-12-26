package com.expensetracker.services;

import com.expensetracker.model.FinanceData;
import java.util.List;

public interface FinanceService {
    List<FinanceData.CategoryView> categories();
    FinanceData.CategoryView category(Long id);
    FinanceData.CategoryView createCategory(FinanceData.CategoryInput input);
    FinanceData.CategoryView updateCategory(Long id, FinanceData.CategoryInput input);
    void deleteCategory(Long id);

    List<FinanceData.TransactionView> transactions();
    FinanceData.TransactionView transaction(Long id);
    FinanceData.TransactionView createTransaction(FinanceData.TransactionInput input);
    FinanceData.TransactionView updateTransaction(Long id, FinanceData.TransactionInput input);
    void deleteTransaction(Long id);

    List<FinanceData.BudgetView> budgets();
    FinanceData.BudgetView budget(Long id);
    FinanceData.BudgetView saveBudget(FinanceData.BudgetInput input);
    void deleteBudget(Long id);
}
