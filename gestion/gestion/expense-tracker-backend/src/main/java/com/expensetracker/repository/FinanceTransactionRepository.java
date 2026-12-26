package com.expensetracker.repository;

import com.expensetracker.finance.FinanceTransaction;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinanceTransactionRepository extends JpaRepository<FinanceTransaction, Long> {
    boolean existsByCategoryId(Long categoryId);
    List<FinanceTransaction> findAllByCategoryOwnerId(Long ownerId);
    Optional<FinanceTransaction> findByIdAndCategoryOwnerId(Long id, Long ownerId);
}
