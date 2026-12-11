package com.ledger.entity;

import lombok.Data;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Entity
@Table(name = "house", uniqueConstraints = {
        @UniqueConstraint(name = "uk_house_workspace_code", columnNames = {"workspace_id", "code"})
})
public class House {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(length = 255)
    private String address;

    @Column(precision = 10, scale = 2)
    private BigDecimal area;

    @Column(length = 64)
    private String layout;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal investment = BigDecimal.ZERO;

    @Column(length = 16)
    private String status;

    @Column(length = 500)
    private String notes;
}
