package com.expensetracker.repository;

import com.expensetracker.finance.Category;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    boolean existsByNormalizedNameAndTypeAndOwnerId(String normalizedName, String type, Long ownerId);
    boolean existsByNormalizedNameAndTypeAndOwnerIdAndIdNot(String normalizedName, String type, Long ownerId, Long id);
    List<Category> findAllByOwnerId(Long ownerId);
    Optional<Category> findByIdAndOwnerId(Long id, Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Category c where c.id = :id and c.owner.id = :ownerId")
    Optional<Category> findForUpdate(@Param("id") Long id, @Param("ownerId") Long ownerId);
}
