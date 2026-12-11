package com.ledger.controller;

import com.ledger.dto.LedgerDtos.AllHouseAnnualDto;
import com.ledger.dto.LedgerDtos.AllHouseMonthlyDto;
import com.ledger.dto.LedgerDtos.AnnualSummaryDto;
import com.ledger.dto.LedgerDtos.BackupDto;
import com.ledger.dto.LedgerDtos.DashboardDto;
import com.ledger.dto.LedgerDtos.ExpenseDto;
import com.ledger.dto.LedgerDtos.HouseDto;
import com.ledger.dto.LedgerDtos.IncomeDto;
import com.ledger.dto.LedgerDtos.MonthlySummaryDto;
import com.ledger.dto.LedgerDtos.PaybackDto;
import com.ledger.service.LedgerService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class LedgerController {
    private final LedgerService service;

    public LedgerController(LedgerService service) {
        this.service = service;
    }

    @GetMapping("/houses")
    public List<HouseDto> listHouses(@RequestAttribute("userId") Long userId) {
        return service.listHouses(userId);
    }

    @PostMapping("/houses")
    public HouseDto createHouse(@RequestAttribute("userId") Long userId, @RequestBody HouseDto dto) {
        return service.createHouse(userId, dto);
    }

    @PutMapping("/houses/{id}")
    public HouseDto updateHouse(@RequestAttribute("userId") Long userId, @PathVariable Long id, @RequestBody HouseDto dto) {
        return service.updateHouse(userId, id, dto);
    }

    @DeleteMapping("/houses/{id}")
    public void deleteHouse(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        service.deleteHouse(userId, id);
    }

    @GetMapping("/incomes")
    public List<IncomeDto> listIncomes(@RequestAttribute("userId") Long userId,
                                       @RequestParam(required = false) String month,
                                       @RequestParam(required = false) String houseCode) {
        return service.listIncomes(userId, month, houseCode);
    }

    @PostMapping("/incomes")
    public IncomeDto createIncome(@RequestAttribute("userId") Long userId, @RequestBody IncomeDto dto) {
        return service.createIncome(userId, dto);
    }

    @PutMapping("/incomes/{id}")
    public IncomeDto updateIncome(@RequestAttribute("userId") Long userId, @PathVariable Long id, @RequestBody IncomeDto dto) {
        return service.updateIncome(userId, id, dto);
    }

    @DeleteMapping("/incomes/{id}")
    public void deleteIncome(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        service.deleteIncome(userId, id);
    }

    @GetMapping("/expenses")
    public List<ExpenseDto> listExpenses(@RequestAttribute("userId") Long userId,
                                         @RequestParam(required = false) String month,
                                         @RequestParam(required = false) String houseCode) {
        return service.listExpenses(userId, month, houseCode);
    }

    @PostMapping("/expenses")
    public ExpenseDto createExpense(@RequestAttribute("userId") Long userId, @RequestBody ExpenseDto dto) {
        return service.createExpense(userId, dto);
    }

    @PutMapping("/expenses/{id}")
    public ExpenseDto updateExpense(@RequestAttribute("userId") Long userId, @PathVariable Long id, @RequestBody ExpenseDto dto) {
        return service.updateExpense(userId, id, dto);
    }

    @DeleteMapping("/expenses/{id}")
    public void deleteExpense(@RequestAttribute("userId") Long userId, @PathVariable Long id) {
        service.deleteExpense(userId, id);
    }

    @GetMapping("/summary/monthly")
    public List<MonthlySummaryDto> monthlySummary(@RequestAttribute("userId") Long userId,
                                                  @RequestParam(required = false) String month,
                                                  @RequestParam(required = false) String houseCode) {
        return service.monthlySummary(userId, month, houseCode);
    }

    @GetMapping("/summary/annual")
    public List<AnnualSummaryDto> annualSummary(@RequestAttribute("userId") Long userId,
                                                @RequestParam(required = false) String year,
                                                @RequestParam(required = false) String houseCode) {
        return service.annualSummary(userId, year, houseCode);
    }

    @GetMapping("/summary/monthly/all")
    public List<AllHouseMonthlyDto> allHouseMonthly(@RequestAttribute("userId") Long userId) {
        return service.allHouseMonthly(userId);
    }

    @GetMapping("/summary/annual/all")
    public List<AllHouseAnnualDto> allHouseAnnual(@RequestAttribute("userId") Long userId) {
        return service.allHouseAnnual(userId);
    }

    @GetMapping("/payback")
    public List<PaybackDto> payback(@RequestAttribute("userId") Long userId) {
        return service.payback(userId);
    }

    @GetMapping("/dashboard")
    public DashboardDto dashboard(@RequestAttribute("userId") Long userId,
                                  @RequestParam(required = false) Integer year) {
        return service.dashboard(userId, year == null ? LocalDate.now().getYear() : year);
    }

    @GetMapping("/backup")
    public BackupDto backup(@RequestAttribute("userId") Long userId) {
        return service.backup(userId);
    }

    @DeleteMapping("/data")
    public void clearAll(@RequestAttribute("userId") Long userId) {
        service.clearAll(userId);
    }
}
