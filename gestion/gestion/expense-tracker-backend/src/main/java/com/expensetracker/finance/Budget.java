package com.expensetracker.finance;

import com.expensetracker.model.FinanceData;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "budget")
public class Budget {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;
    @Column(name = "budget_month", nullable = false, length = 7)
    private String month;
    @Column(name = "budget_limit", nullable = false, precision = 11, scale = 2)
    private BigDecimal limit;

    protected Budget() {
    }

    public Budget(Category category, FinanceData.BudgetInput input) {
        this.category = category;
        month = input.month();
        limit = input.limit();
    }

    public void setLimit(BigDecimal limit) {
        this.limit = limit;
    }

    public FinanceData.BudgetView toView() {
        return new FinanceData.BudgetView(id, category.getId(), month, limit);
    }
}
