package com.ledger.entity;

import lombok.Data;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.math.BigDecimal;

@Data
@Entity
@Table(name = "income_record")
public class IncomeRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(nullable = false, length = 7)
    private String month;

    @Column(name = "house_code", nullable = false, length = 64)
    private String houseCode;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal rent = BigDecimal.ZERO;

    @Column(name = "other_income", nullable = false, precision = 14, scale = 2)
    private BigDecimal otherIncome = BigDecimal.ZERO;

    @Column(length = 500)
    private String notes;
}
