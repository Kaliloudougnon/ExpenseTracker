package com.expensetracker.services.impl;

import com.expensetracker.entities.AccountUser;
import com.expensetracker.repository.AccountUserRepository;
import com.expensetracker.finance.Budget;
import com.expensetracker.finance.Category;
import com.expensetracker.finance.FinanceTransaction;
import com.expensetracker.model.FinanceData;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.FinanceTransactionRepository;
import com.expensetracker.services.FinanceService;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Service
@Transactional
public class FinanceServiceImpl implements FinanceService {
    private final CategoryRepository categories;
    private final FinanceTransactionRepository transactions;
    private final BudgetRepository budgets;
    private final AccountUserRepository users;

    public FinanceServiceImpl(CategoryRepository categories, FinanceTransactionRepository transactions,
                              BudgetRepository budgets, AccountUserRepository users) {
        this.categories = categories;
        this.transactions = transactions;
        this.budgets = budgets;
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinanceData.CategoryView> categories() {
        return categories.findAllByOwnerId(currentAccount().getId()).stream().map(Category::toView).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FinanceData.CategoryView category(Long id) {
        return findCategory(id).toView();
    }

    @Override
    public FinanceData.CategoryView createCategory(FinanceData.CategoryInput input) {
        AccountUser owner = currentAccount();
        if (categories.existsByNormalizedNameAndTypeAndOwnerId(
                Category.normalize(input.name()), input.type(), owner.getId())) {
            throw conflict("Une categorie de ce nom existe deja pour ce type.");
        }
        return categories.saveAndFlush(new Category(input, owner)).toView();
    }

    @Override
    public FinanceData.CategoryView updateCategory(Long id, FinanceData.CategoryInput input) {
        Category category = lockedCategory(id);
        if (!category.getType().equals(input.type()) && categoryInUse(id)) {
            throw conflict("Le type d'une categorie utilisee ne peut pas etre modifie.");
        }
        if (categories.existsByNormalizedNameAndTypeAndOwnerIdAndIdNot(
                Category.normalize(input.name()), input.type(), currentAccount().getId(), id)) {
            throw conflict("Une categorie de ce nom existe deja pour ce type.");
        }
        category.update(input);
        return categories.saveAndFlush(category).toView();
    }

    @Override
    public void deleteCategory(Long id) {
        Category category = lockedCategory(id);
        if (categoryInUse(id)) {
            throw conflict("Une categorie utilisee ne peut pas etre supprimee.");
        }
        categories.delete(category);
        categories.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinanceData.TransactionView> transactions() {
        return transactions.findAllByCategoryOwnerId(currentAccount().getId())
                .stream().map(FinanceTransaction::toView).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FinanceData.TransactionView transaction(Long id) {
        return findTransaction(id).toView();
    }

    @Override
    public FinanceData.TransactionView createTransaction(FinanceData.TransactionInput input) {
        Category category = transactionCategory(input);
        return transactions.saveAndFlush(new FinanceTransaction(input, category)).toView();
    }

    @Override
    public FinanceData.TransactionView updateTransaction(Long id, FinanceData.TransactionInput input) {
        FinanceTransaction transaction = findTransaction(id);
        Category category = transactionCategory(input);
        transaction.update(input, category);
        return transactions.saveAndFlush(transaction).toView();
    }

    @Override
    public void deleteTransaction(Long id) {
        transactions.delete(findTransaction(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinanceData.BudgetView> budgets() {
        return budgets.findAllByCategoryOwnerId(currentAccount().getId()).stream().map(Budget::toView).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FinanceData.BudgetView budget(Long id) {
        return findBudget(id).toView();
    }

    @Override
    public FinanceData.BudgetView saveBudget(FinanceData.BudgetInput input) {
        Category category = lockedCategory(input.categoryId());
        if (!"expense".equals(category.getType())) {
            throw badRequest("Un budget doit utiliser une categorie de depense.");
        }
        Budget budget = budgets.findByCategoryIdAndMonthAndCategoryOwnerId(
                        input.categoryId(), input.month(), currentAccount().getId())
                .orElseGet(() -> new Budget(category, input));
        budget.setLimit(input.limit());
        return budgets.saveAndFlush(budget).toView();
    }

    @Override
    public void deleteBudget(Long id) {
        budgets.delete(findBudget(id));
    }

    private Category transactionCategory(FinanceData.TransactionInput input) {
        Category category = lockedCategory(input.categoryId());
        if (!category.getType().equals(input.type())) {
            throw badRequest("Le type de la transaction doit correspondre a celui de la categorie.");
        }
        return category;
    }

    private Category lockedCategory(Long id) {
        return categories.findForUpdate(id, currentAccount().getId()).orElseThrow(() -> notFound("Categorie"));
    }

    private boolean categoryInUse(Long id) {
        return transactions.existsByCategoryId(id) || budgets.existsByCategoryId(id);
    }

    private FinanceTransaction findTransaction(Long id) {
        return transactions.findByIdAndCategoryOwnerId(id, currentAccount().getId())
                .orElseThrow(() -> notFound("Transaction"));
    }

    private Budget findBudget(Long id) {
        return budgets.findByIdAndCategoryOwnerId(id, currentAccount().getId())
                .orElseThrow(() -> notFound("Budget"));
    }

    private Category findCategory(Long id) {
        return categories.findByIdAndOwnerId(id, currentAccount().getId())
                .orElseThrow(() -> notFound("Categorie"));
    }

    private AccountUser currentAccount() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return users.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private ResponseStatusException notFound(String resource) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, resource + " introuvable.");
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
