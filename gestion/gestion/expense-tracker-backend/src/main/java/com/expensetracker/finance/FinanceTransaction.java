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
import java.time.LocalDate;

@Entity
@Table(name = "finance_transaction")
public class FinanceTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 200)
    private String description;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(name = "transaction_date", nullable = false)
    private LocalDate date;
    @Column(nullable = false, length = 7)
    private String type;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;
    @Column(columnDefinition = "TEXT")
    private String notes;

    protected FinanceTransaction() {
    }

    public FinanceTransaction(FinanceData.TransactionInput input, Category category) {
        update(input, category);
    }

    public void update(FinanceData.TransactionInput input, Category category) {
        description = input.description();
        amount = input.amount();
        date = input.date();
        type = input.type();
        this.category = category;
        notes = input.notes();
    }

    public FinanceData.TransactionView toView() {
        return new FinanceData.TransactionView(id, description, amount, date, type, category.getId(), notes);
    }
}
