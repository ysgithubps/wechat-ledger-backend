package com.ledger.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

public final class LedgerDtos {
    private LedgerDtos() {
    }

    @Data
    public static class HouseDto {
        private Long id;
        private String code;
        private String name;
        private String address;
        private BigDecimal area;
        private String layout;
        private String startDate;
        private BigDecimal investment;
        private String status;
        private String notes;
    }

    @Data
    public static class IncomeDto {
        private Long id;
        private String month;
        private String houseCode;
        private String houseName;
        private BigDecimal rent;
        private BigDecimal otherIncome;
        private String notes;
    }

    @Data
    public static class ExpenseDto {
        private Long id;
        private String month;
        private String houseCode;
        private String houseName;
        private String category;
        private BigDecimal amount;
        private String notes;
    }

    @Data
    public static class MonthlySummaryDto {
        private String month;
        private String houseCode;
        private String houseName;
        private BigDecimal income;
        private BigDecimal expense;
        private BigDecimal profit;
        private BigDecimal cumulative;
        private BigDecimal investment;
        private String status;
        private BigDecimal progress;
    }

    @Data
    public static class AnnualSummaryDto {
        private String year;
        private String houseCode;
        private String houseName;
        private BigDecimal income;
        private BigDecimal expense;
        private BigDecimal profit;
        private BigDecimal cumulative;
        private BigDecimal investment;
        private String status;
        private BigDecimal progress;
    }

    @Data
    public static class AllHouseMonthlyDto {
        private String month;
        private BigDecimal income;
    }

    @Data
    public static class AllHouseAnnualDto {
        private String year;
        private BigDecimal income;
    }

    @Data
    public static class PaybackDto {
        private String houseCode;
        private String houseName;
        private String houseStatus;
        private String paybackStatus;
        private BigDecimal investment;
        private BigDecimal totalIncome;
        private BigDecimal totalExpense;
        private BigDecimal cumulativeProfit;
        private BigDecimal progress;
        private String firstPaybackMonth;
        private String paybackDate;
        private BigDecimal surplus;
    }

    @Data
    public static class DashboardSeriesDto {
        private String month;
        private String label;
        private BigDecimal income;
        private BigDecimal expense;
        private BigDecimal profit;
    }

    @Data
    public static class HouseProgressDto {
        private String houseCode;
        private String houseName;
        private String status;
        private BigDecimal progress;
        private BigDecimal investment;
        private BigDecimal cumulativeProfit;
    }

    @Data
    public static class DashboardDto {
        private int houseCount;
        private int paidCount;
        private int unpaidCount;
        private BigDecimal totalIncome;
        private BigDecimal totalExpense;
        private BigDecimal totalProfit;
        private BigDecimal investmentTotal;
        private BigDecimal yearProfit;
        private BigDecimal monthProfit;
        private List<DashboardSeriesDto> series;
        private List<HouseProgressDto> houseProgress;
    }

    @Data
    public static class BackupDto {
        private List<HouseDto> houses;
        private List<IncomeDto> incomes;
        private List<ExpenseDto> expenses;
    }

    @Data
    public static class UserDto {
        private Long id;
        private String openid;
        private String nickname;
    }

    @Data
    public static class LoginRequestDto {
        private String code;
        private String nickname;
        private String devUserId;
    }

    @Data
    public static class LoginResultDto {
        private String token;
        private UserDto user;
    }

    @Data
    public static class WorkspaceMemberDto {
        private Long userId;
        private String nickname;
        private String role;
    }

    @Data
    public static class WorkspaceCurrentDto {
        private Long id;
        private String name;
        private String myRole;
        private List<WorkspaceMemberDto> members;
    }

    @Data
    public static class InviteCreateResultDto {
        private String token;
        private String path;
        private String title;
    }

    @Data
    public static class InvitePreviewDto {
        private String workspaceName;
        private String inviterNickname;
        private boolean valid;
        private String message;
    }

    @Data
    public static class JoinRequestDto {
        private String token;
    }
}
