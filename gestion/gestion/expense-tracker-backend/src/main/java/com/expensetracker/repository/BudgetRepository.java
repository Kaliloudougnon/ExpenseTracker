package com.expensetracker.repository;

import com.expensetracker.finance.Budget;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetRepository extends JpaRepository<Budget, Long> {
    boolean existsByCategoryId(Long categoryId);
    Optional<Budget> findByCategoryIdAndMonth(Long categoryId, String month);
    List<Budget> findAllByCategoryOwnerId(Long ownerId);
    Optional<Budget> findByIdAndCategoryOwnerId(Long id, Long ownerId);
    Optional<Budget> findByCategoryIdAndMonthAndCategoryOwnerId(Long categoryId, String month, Long ownerId);
}
