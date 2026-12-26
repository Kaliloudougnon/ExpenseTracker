package com.expensetracker.finance;

import com.expensetracker.entities.AccountUser;
import com.expensetracker.model.FinanceData;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Locale;

@Entity
@Table(name = "category")
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 60)
    private String name;
    @Column(name = "normalized_name", nullable = false, length = 180)
    private String normalizedName;
    @Column(nullable = false, length = 7)
    private String color;
    @Column(nullable = false, length = 32)
    private String icon;
    @Column(nullable = false, length = 7)
    private String type;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private AccountUser owner;

    protected Category() {
    }

    public Category(FinanceData.CategoryInput input, AccountUser owner) {
        this.owner = owner;
        update(input);
    }

    public void update(FinanceData.CategoryInput input) {
        name = input.name();
        normalizedName = normalize(name);
        color = input.color();
        icon = input.icon();
        type = input.type();
    }

    public static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    Long getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public FinanceData.CategoryView toView() {
        return new FinanceData.CategoryView(id, name, color, icon, type);
    }
}
