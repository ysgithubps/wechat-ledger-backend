package com.ledger.service;

import com.ledger.dto.LedgerDtos.AllHouseAnnualDto;
import com.ledger.dto.LedgerDtos.AllHouseMonthlyDto;
import com.ledger.dto.LedgerDtos.AnnualSummaryDto;
import com.ledger.dto.LedgerDtos.BackupDto;
import com.ledger.dto.LedgerDtos.DashboardDto;
import com.ledger.dto.LedgerDtos.DashboardSeriesDto;
import com.ledger.dto.LedgerDtos.ExpenseDto;
import com.ledger.dto.LedgerDtos.HouseDto;
import com.ledger.dto.LedgerDtos.HouseProgressDto;
import com.ledger.dto.LedgerDtos.IncomeDto;
import com.ledger.dto.LedgerDtos.MonthlySummaryDto;
import com.ledger.dto.LedgerDtos.PaybackDto;
import com.ledger.entity.ExpenseRecord;
import com.ledger.entity.House;
import com.ledger.entity.IncomeRecord;
import com.ledger.repository.ExpenseRepository;
import com.ledger.repository.HouseRepository;
import com.ledger.repository.IncomeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class LedgerService {
    private static final Logger log = LoggerFactory.getLogger(LedgerService.class);
    private static final Pattern MONTH_PATTERN = Pattern.compile("^\\d{4}-\\d{2}$");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final HouseRepository houseRepository;
    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final WorkspaceService workspaceService;

    public LedgerService(HouseRepository houseRepository,
                         IncomeRepository incomeRepository,
                         ExpenseRepository expenseRepository,
                         WorkspaceService workspaceService) {
        this.houseRepository = houseRepository;
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
        this.workspaceService = workspaceService;
    }

    private Long ws(Long userId) {
        return workspaceService.requireActiveWorkspaceId(userId);
    }

    public List<HouseDto> listHouses(Long userId) {
        Long workspaceId = ws(userId);
        List<HouseDto> houses = houseRepository.findByWorkspaceIdOrderByIdAsc(workspaceId).stream()
                .map(this::toHouseDto)
                .collect(Collectors.toList());
        log.info("查询房源列表 userId={} workspaceId={} count={}", userId, workspaceId, houses.size());
        return houses;
    }

    @Transactional
    public HouseDto createHouse(Long userId, HouseDto dto) {
        Long workspaceId = ws(userId);
        String code = requireText(dto.getCode(), "房源ID不能为空");
        if (houseRepository.existsByCodeAndWorkspaceId(code, workspaceId)) {
            log.warn("新建房源失败，房源ID已存在 userId={} workspaceId={} code={}", userId, workspaceId, code);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "房源ID已存在");
        }
        House house = new House();
        applyHouse(dto, house);
        house.setCode(code);
        house.setUserId(userId);
        house.setWorkspaceId(workspaceId);
        HouseDto saved;
        try {
            saved = toHouseDto(houseRepository.save(house));
        } catch (DataIntegrityViolationException e) {
            log.warn("新建房源失败，房源ID冲突 userId={} workspaceId={} code={}", userId, workspaceId, code);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "房源ID已存在");
        }
        log.info("新建房源成功 userId={} workspaceId={} id={} code={}", userId, workspaceId, saved.getId(), code);
        return saved;
    }

    @Transactional
    public HouseDto updateHouse(Long userId, Long id, HouseDto dto) {
        Long workspaceId = ws(userId);
        House house = houseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> {
                    log.warn("更新房源失败，房源不存在 userId={} workspaceId={} id={}", userId, workspaceId, id);
                    return new ResponseStatusException(HttpStatus.NOT_FOUND, "房源不存在");
                });
        String oldCode = house.getCode();
        String newCode = requireText(dto.getCode(), "房源ID不能为空");
        if (!oldCode.equals(newCode) && houseRepository.existsByCodeAndWorkspaceId(newCode, workspaceId)) {
            log.warn("更新房源失败，房源ID已存在 userId={} workspaceId={} id={} code={}", userId, workspaceId, id, newCode);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "房源ID已存在");
        }
        applyHouse(dto, house);
        house.setCode(newCode);
        House saved;
        try {
            saved = houseRepository.save(house);
        } catch (DataIntegrityViolationException e) {
            log.warn("更新房源失败，房源ID冲突 userId={} workspaceId={} id={} code={}", userId, workspaceId, id, newCode);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "房源ID已存在");
        }
        if (!oldCode.equals(newCode)) {
            List<IncomeRecord> incomes = incomeRepository.findByWorkspaceIdAndHouseCodeOrderByIdAsc(workspaceId, oldCode);
            for (IncomeRecord income : incomes) {
                income.setHouseCode(newCode);
                incomeRepository.save(income);
            }
            List<ExpenseRecord> expenses = expenseRepository.findByWorkspaceIdAndHouseCodeOrderByIdAsc(workspaceId, oldCode);
            for (ExpenseRecord expense : expenses) {
                expense.setHouseCode(newCode);
                expenseRepository.save(expense);
            }
            log.info("房源ID变更并同步收支 userId={} workspaceId={} id={} oldCode={} newCode={} incomeCount={} expenseCount={}",
                    userId, workspaceId, id, oldCode, newCode, incomes.size(), expenses.size());
        }
        log.info("更新房源成功 userId={} workspaceId={} id={} code={}", userId, workspaceId, id, newCode);
        return toHouseDto(saved);
    }

    @Transactional
    public void deleteHouse(Long userId, Long id) {
        Long workspaceId = ws(userId);
        House house = houseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> {
                    log.warn("删除房源失败，房源不存在 userId={} workspaceId={} id={}", userId, workspaceId, id);
                    return new ResponseStatusException(HttpStatus.NOT_FOUND, "房源不存在");
                });
        incomeRepository.deleteByWorkspaceIdAndHouseCode(workspaceId, house.getCode());
        expenseRepository.deleteByWorkspaceIdAndHouseCode(workspaceId, house.getCode());
        houseRepository.delete(house);
        log.info("删除房源及关联收支 userId={} workspaceId={} id={} code={}", userId, workspaceId, id, house.getCode());
    }

    public List<IncomeDto> listIncomes(Long userId, String month, String houseCode) {
        Long workspaceId = ws(userId);
        Map<String, House> houseByCode = houseByCode(workspaceId);
        List<IncomeDto> incomes = incomeRepository.findByWorkspaceIdOrderByMonthAscIdAsc(workspaceId).stream()
                .filter(r -> month == null || month.isEmpty() || month.equals(r.getMonth()))
                .filter(r -> houseCode == null || houseCode.isEmpty() || houseCode.equals(r.getHouseCode()))
                .map(r -> toIncomeDto(r, houseByCode))
                .collect(Collectors.toList());
        log.info("查询收入列表 userId={} workspaceId={} month={} houseCode={} count={}",
                userId, workspaceId, month, houseCode, incomes.size());
        return incomes;
    }

    @Transactional
    public IncomeDto createIncome(Long userId, IncomeDto dto) {
        Long workspaceId = ws(userId);
        validateHouseAndMonth(workspaceId, dto.getHouseCode(), dto.getMonth());
        IncomeRecord record = new IncomeRecord();
        record.setUserId(userId);
        record.setWorkspaceId(workspaceId);
        record.setMonth(dto.getMonth());
        record.setHouseCode(dto.getHouseCode());
        record.setRent(bd(dto.getRent()));
        record.setOtherIncome(bd(dto.getOtherIncome()));
        record.setNotes(dto.getNotes());
        IncomeRecord saved = incomeRepository.save(record);
        log.info("新增收入 userId={} workspaceId={} id={} month={} houseCode={}",
                userId, workspaceId, saved.getId(), saved.getMonth(), saved.getHouseCode());
        return toIncomeDto(saved, houseByCode(workspaceId));
    }

    @Transactional
    public IncomeDto updateIncome(Long userId, Long id, IncomeDto dto) {
        Long workspaceId = ws(userId);
        IncomeRecord record = incomeRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> {
                    log.warn("更新收入失败，记录不存在 userId={} workspaceId={} id={}", userId, workspaceId, id);
                    return new ResponseStatusException(HttpStatus.NOT_FOUND, "收入记录不存在");
                });
        validateHouseAndMonth(workspaceId, dto.getHouseCode(), dto.getMonth());
        record.setMonth(dto.getMonth());
        record.setHouseCode(dto.getHouseCode());
        record.setRent(bd(dto.getRent()));
        record.setOtherIncome(bd(dto.getOtherIncome()));
        record.setNotes(dto.getNotes());
        IncomeDto saved = toIncomeDto(incomeRepository.save(record), houseByCode(workspaceId));
        log.info("更新收入 userId={} workspaceId={} id={} month={} houseCode={}",
                userId, workspaceId, id, saved.getMonth(), saved.getHouseCode());
        return saved;
    }

    @Transactional
    public void deleteIncome(Long userId, Long id) {
        Long workspaceId = ws(userId);
        if (!incomeRepository.existsByIdAndWorkspaceId(id, workspaceId)) {
            log.warn("删除收入失败，记录不存在 userId={} workspaceId={} id={}", userId, workspaceId, id);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "收入记录不存在");
        }
        incomeRepository.deleteById(id);
        log.info("删除收入 userId={} workspaceId={} id={}", userId, workspaceId, id);
    }

    public List<ExpenseDto> listExpenses(Long userId, String month, String houseCode) {
        Long workspaceId = ws(userId);
        Map<String, House> houseByCode = houseByCode(workspaceId);
        List<ExpenseDto> expenses = expenseRepository.findByWorkspaceIdOrderByMonthAscIdAsc(workspaceId).stream()
                .filter(r -> month == null || month.isEmpty() || month.equals(r.getMonth()))
                .filter(r -> houseCode == null || houseCode.isEmpty() || houseCode.equals(r.getHouseCode()))
                .map(r -> toExpenseDto(r, houseByCode))
                .collect(Collectors.toList());
        log.info("查询支出列表 userId={} workspaceId={} month={} houseCode={} count={}",
                userId, workspaceId, month, houseCode, expenses.size());
        return expenses;
    }

    @Transactional
    public ExpenseDto createExpense(Long userId, ExpenseDto dto) {
        Long workspaceId = ws(userId);
        validateHouseAndMonth(workspaceId, dto.getHouseCode(), dto.getMonth());
        ExpenseRecord record = new ExpenseRecord();
        record.setUserId(userId);
        record.setWorkspaceId(workspaceId);
        record.setMonth(dto.getMonth());
        record.setHouseCode(dto.getHouseCode());
        record.setCategory(requireText(dto.getCategory(), "支出类型不能为空"));
        record.setAmount(bd(dto.getAmount()));
        record.setNotes(dto.getNotes());
        ExpenseRecord saved = expenseRepository.save(record);
        log.info("新增支出 userId={} workspaceId={} id={} month={} houseCode={} category={}",
                userId, workspaceId, saved.getId(), saved.getMonth(), saved.getHouseCode(), saved.getCategory());
        return toExpenseDto(saved, houseByCode(workspaceId));
    }

    @Transactional
    public ExpenseDto updateExpense(Long userId, Long id, ExpenseDto dto) {
        Long workspaceId = ws(userId);
        ExpenseRecord record = expenseRepository.findByIdAndWorkspaceId(id, workspaceId)
                .orElseThrow(() -> {
                    log.warn("更新支出失败，记录不存在 userId={} workspaceId={} id={}", userId, workspaceId, id);
                    return new ResponseStatusException(HttpStatus.NOT_FOUND, "支出记录不存在");
                });
        validateHouseAndMonth(workspaceId, dto.getHouseCode(), dto.getMonth());
        record.setMonth(dto.getMonth());
        record.setHouseCode(dto.getHouseCode());
        record.setCategory(requireText(dto.getCategory(), "支出类型不能为空"));
        record.setAmount(bd(dto.getAmount()));
        record.setNotes(dto.getNotes());
        ExpenseDto saved = toExpenseDto(expenseRepository.save(record), houseByCode(workspaceId));
        log.info("更新支出 userId={} workspaceId={} id={} month={} houseCode={} category={}",
                userId, workspaceId, id, saved.getMonth(), saved.getHouseCode(), saved.getCategory());
        return saved;
    }

    @Transactional
    public void deleteExpense(Long userId, Long id) {
        Long workspaceId = ws(userId);
        if (!expenseRepository.existsByIdAndWorkspaceId(id, workspaceId)) {
            log.warn("删除支出失败，记录不存在 userId={} workspaceId={} id={}", userId, workspaceId, id);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "支出记录不存在");
        }
        expenseRepository.deleteById(id);
        log.info("删除支出 userId={} workspaceId={} id={}", userId, workspaceId, id);
    }

    public List<MonthlySummaryDto> monthlySummary(Long userId, String month, String houseCode) {
        Long workspaceId = ws(userId);
        List<MonthlySummaryDto> result = buildMonthly(workspaceId).stream()
                .filter(r -> month == null || month.isEmpty() || month.equals(r.getMonth()))
                .filter(r -> houseCode == null || houseCode.isEmpty() || houseCode.equals(r.getHouseCode()))
                .collect(Collectors.toList());
        log.info("查询月度汇总 userId={} workspaceId={} month={} houseCode={} count={}",
                userId, workspaceId, month, houseCode, result.size());
        return result;
    }

    public List<AnnualSummaryDto> annualSummary(Long userId, String year, String houseCode) {
        Long workspaceId = ws(userId);
        List<AnnualSummaryDto> result = buildAnnual(workspaceId, buildMonthly(workspaceId)).stream()
                .filter(r -> year == null || year.isEmpty() || year.equals(r.getYear()))
                .filter(r -> houseCode == null || houseCode.isEmpty() || houseCode.equals(r.getHouseCode()))
                .collect(Collectors.toList());
        log.info("查询年度汇总 userId={} workspaceId={} year={} houseCode={} count={}",
                userId, workspaceId, year, houseCode, result.size());
        return result;
    }

    public List<AllHouseMonthlyDto> allHouseMonthly(Long userId) {
        Long workspaceId = ws(userId);
        Map<String, BigDecimal> byMonth = new TreeMap<>();
        for (IncomeRecord income : incomeRepository.findByWorkspaceIdOrderByMonthAscIdAsc(workspaceId)) {
            byMonth.merge(income.getMonth(), incomeTotal(income), BigDecimal::add);
        }
        List<AllHouseMonthlyDto> result = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : byMonth.entrySet()) {
            AllHouseMonthlyDto dto = new AllHouseMonthlyDto();
            dto.setMonth(entry.getKey());
            dto.setIncome(entry.getValue());
            result.add(dto);
        }
        log.info("查询全房源月收入 userId={} workspaceId={} count={}", userId, workspaceId, result.size());
        return result;
    }

    public List<AllHouseAnnualDto> allHouseAnnual(Long userId) {
        Long workspaceId = ws(userId);
        Map<String, BigDecimal> byYear = new TreeMap<>();
        for (IncomeRecord income : incomeRepository.findByWorkspaceIdOrderByMonthAscIdAsc(workspaceId)) {
            if (income.getMonth() != null && income.getMonth().length() >= 4) {
                byYear.merge(income.getMonth().substring(0, 4), incomeTotal(income), BigDecimal::add);
            }
        }
        List<AllHouseAnnualDto> result = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : byYear.entrySet()) {
            AllHouseAnnualDto dto = new AllHouseAnnualDto();
            dto.setYear(entry.getKey());
            dto.setIncome(entry.getValue());
            result.add(dto);
        }
        log.info("查询全房源年收入 userId={} workspaceId={} count={}", userId, workspaceId, result.size());
        return result;
    }

    public List<PaybackDto> payback(Long userId) {
        Long workspaceId = ws(userId);
        List<MonthlySummaryDto> monthly = buildMonthly(workspaceId);
        Map<String, House> houseByCode = houseByCode(workspaceId);
        Map<String, BigDecimal> totalIncomeByCode = new HashMap<>();
        Map<String, BigDecimal> totalExpenseByCode = new HashMap<>();
        for (IncomeRecord income : incomeRepository.findByWorkspaceIdOrderByMonthAscIdAsc(workspaceId)) {
            totalIncomeByCode.merge(income.getHouseCode(), incomeTotal(income), BigDecimal::add);
        }
        for (ExpenseRecord expense : expenseRepository.findByWorkspaceIdOrderByMonthAscIdAsc(workspaceId)) {
            totalExpenseByCode.merge(expense.getHouseCode(), bd(expense.getAmount()), BigDecimal::add);
        }

        List<PaybackDto> result = new ArrayList<>();
        for (House house : houseByCode.values()) {
            BigDecimal investment = bd(house.getInvestment());
            BigDecimal totalIncome = totalIncomeByCode.getOrDefault(house.getCode(), BigDecimal.ZERO);
            BigDecimal totalExpense = totalExpenseByCode.getOrDefault(house.getCode(), BigDecimal.ZERO);
            BigDecimal cumulative = totalIncome.subtract(totalExpense);
            String status = cumulative.compareTo(investment) >= 0 ? "已回本" : "未回本";
            BigDecimal progress = investment.compareTo(BigDecimal.ZERO) > 0
                    ? cumulative.divide(investment, 6, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            String firstMonth = "";
            BigDecimal running = BigDecimal.ZERO;
            for (MonthlySummaryDto row : monthly) {
                if (!house.getCode().equals(row.getHouseCode()) || !firstMonth.isEmpty()) {
                    continue;
                }
                running = running.add(row.getProfit());
                if (investment.compareTo(BigDecimal.ZERO) > 0 && running.compareTo(investment) >= 0) {
                    firstMonth = row.getMonth();
                }
            }

            PaybackDto dto = new PaybackDto();
            dto.setHouseCode(house.getCode());
            dto.setHouseName(house.getName());
            dto.setHouseStatus(house.getStatus());
            dto.setPaybackStatus(status);
            dto.setInvestment(investment);
            dto.setTotalIncome(totalIncome);
            dto.setTotalExpense(totalExpense);
            dto.setCumulativeProfit(cumulative);
            dto.setProgress(progress);
            dto.setFirstPaybackMonth(firstMonth);
            dto.setPaybackDate(firstMonth.isEmpty() ? "" : firstMonth + "-01");
            dto.setSurplus(cumulative.subtract(investment));
            result.add(dto);
        }

        result.sort((a, b) -> {
            int aOrder = "已回本".equals(a.getPaybackStatus()) ? 1 : 0;
            int bOrder = "已回本".equals(b.getPaybackStatus()) ? 1 : 0;
            if (aOrder != bOrder) {
                return Integer.compare(aOrder, bOrder);
            }
            return b.getProgress().compareTo(a.getProgress());
        });
        log.info("查询回本分析 userId={} workspaceId={} count={}", userId, workspaceId, result.size());
        return result;
    }

    public DashboardDto dashboard(Long userId, int year) {
        Long workspaceId = ws(userId);
        List<MonthlySummaryDto> monthly = buildMonthly(workspaceId);
        List<PaybackDto> payback = payback(userId);
        Map<String, House> houseByCode = houseByCode(workspaceId);

        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalExpense = BigDecimal.ZERO;
        for (MonthlySummaryDto row : monthly) {
            totalIncome = totalIncome.add(row.getIncome());
            totalExpense = totalExpense.add(row.getExpense());
        }

        BigDecimal investmentTotal = BigDecimal.ZERO;
        for (House house : houseByCode.values()) {
            investmentTotal = investmentTotal.add(bd(house.getInvestment()));
        }

        int paidCount = 0;
        int unpaidCount = 0;
        for (PaybackDto dto : payback) {
            if ("已回本".equals(dto.getPaybackStatus())) {
                paidCount++;
            } else {
                unpaidCount++;
            }
        }

        LocalDate now = LocalDate.now();
        String currentMonth = now.getYear() + "-" + (now.getMonthValue() < 10 ? "0" : "") + now.getMonthValue();
        BigDecimal yearProfit = BigDecimal.ZERO;
        BigDecimal monthProfit = BigDecimal.ZERO;
        List<DashboardSeriesDto> series = new ArrayList<>();

        for (int m = 1; m <= 12; m++) {
            String monthKey = year + "-" + (m < 10 ? "0" : "") + m;
            BigDecimal inc = BigDecimal.ZERO;
            BigDecimal exp = BigDecimal.ZERO;
            for (MonthlySummaryDto row : monthly) {
                if (monthKey.equals(row.getMonth())) {
                    inc = inc.add(row.getIncome());
                    exp = exp.add(row.getExpense());
                }
            }
            BigDecimal profit = inc.subtract(exp);
            if (monthKey.equals(currentMonth)) {
                monthProfit = profit;
            }
            if (monthKey.startsWith(String.valueOf(now.getYear()))) {
                yearProfit = yearProfit.add(profit);
            }

            DashboardSeriesDto dto = new DashboardSeriesDto();
            dto.setMonth(monthKey);
            dto.setLabel(m + "月");
            dto.setIncome(inc);
            dto.setExpense(exp);
            dto.setProfit(profit);
            series.add(dto);
        }

        List<HouseProgressDto> houseProgress = payback.stream()
                .limit(20)
                .map(p -> {
                    HouseProgressDto dto = new HouseProgressDto();
                    dto.setHouseCode(p.getHouseCode());
                    dto.setHouseName(p.getHouseName());
                    dto.setStatus(p.getPaybackStatus());
                    dto.setProgress(p.getProgress());
                    dto.setInvestment(p.getInvestment());
                    dto.setCumulativeProfit(p.getCumulativeProfit());
                    return dto;
                })
                .collect(Collectors.toList());

        DashboardDto dto = new DashboardDto();
        dto.setHouseCount(houseByCode.size());
        dto.setPaidCount(paidCount);
        dto.setUnpaidCount(unpaidCount);
        dto.setTotalIncome(totalIncome);
        dto.setTotalExpense(totalExpense);
        dto.setTotalProfit(totalIncome.subtract(totalExpense));
        dto.setInvestmentTotal(investmentTotal);
        dto.setYearProfit(yearProfit);
        dto.setMonthProfit(monthProfit);
        dto.setSeries(series);
        dto.setHouseProgress(houseProgress);
        log.info("查询看板 userId={} workspaceId={} year={} houses={} paid={} unpaid={}",
                userId, workspaceId, year, dto.getHouseCount(), paidCount, unpaidCount);
        return dto;
    }

    public BackupDto backup(Long userId) {
        BackupDto dto = new BackupDto();
        dto.setHouses(listHouses(userId));
        dto.setIncomes(listIncomes(userId, null, null));
        dto.setExpenses(listExpenses(userId, null, null));
        log.info("导出备份 userId={} houses={} incomes={} expenses={}",
                userId, dto.getHouses().size(), dto.getIncomes().size(), dto.getExpenses().size());
        return dto;
    }

    @Transactional
    public void clearAll(Long userId) {
        Long workspaceId = ws(userId);
        workspaceService.requireOwner(userId, workspaceId);
        log.warn("清空工作空间全部数据 userId={} workspaceId={}", userId, workspaceId);
        expenseRepository.deleteByWorkspaceId(workspaceId);
        incomeRepository.deleteByWorkspaceId(workspaceId);
        houseRepository.deleteByWorkspaceId(workspaceId);
        log.warn("已清空工作空间全部数据 userId={} workspaceId={}", userId, workspaceId);
    }

    private List<MonthlySummaryDto> buildMonthly(Long workspaceId) {
        Map<String, House> houseByCode = houseByCode(workspaceId);
        Map<String, BigDecimal[]> byKey = new TreeMap<>();
        for (IncomeRecord income : incomeRepository.findByWorkspaceIdOrderByMonthAscIdAsc(workspaceId)) {
            String key = income.getMonth() + "|" + income.getHouseCode();
            BigDecimal[] values = byKey.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            values[0] = values[0].add(incomeTotal(income));
        }
        for (ExpenseRecord expense : expenseRepository.findByWorkspaceIdOrderByMonthAscIdAsc(workspaceId)) {
            String key = expense.getMonth() + "|" + expense.getHouseCode();
            BigDecimal[] values = byKey.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            values[1] = values[1].add(bd(expense.getAmount()));
        }

        Map<String, BigDecimal> cum = new HashMap<>();
        List<MonthlySummaryDto> result = new ArrayList<>();
        for (Map.Entry<String, BigDecimal[]> entry : byKey.entrySet()) {
            String[] parts = entry.getKey().split("\\|", -1);
            String month = parts[0];
            String houseCode = parts[1];
            BigDecimal income = entry.getValue()[0];
            BigDecimal expense = entry.getValue()[1];
            BigDecimal profit = income.subtract(expense);
            BigDecimal cumulative = cum.merge(houseCode, profit, BigDecimal::add);
            House house = houseByCode.get(houseCode);
            BigDecimal investment = house == null ? BigDecimal.ZERO : bd(house.getInvestment());

            MonthlySummaryDto dto = new MonthlySummaryDto();
            dto.setMonth(month);
            dto.setHouseCode(houseCode);
            dto.setHouseName(house == null ? houseCode : house.getName());
            dto.setIncome(income);
            dto.setExpense(expense);
            dto.setProfit(profit);
            dto.setCumulative(cumulative);
            dto.setInvestment(investment);
            dto.setStatus(cumulative.compareTo(investment) >= 0 ? "已回本" : "未回本");
            dto.setProgress(investment.compareTo(BigDecimal.ZERO) > 0
                    ? cumulative.divide(investment, 6, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO);
            result.add(dto);
        }
        return result;
    }

    private List<AnnualSummaryDto> buildAnnual(Long workspaceId, List<MonthlySummaryDto> monthly) {
        Map<String, AnnualSummaryDto> annual = new TreeMap<>();
        Map<String, BigDecimal> cum = new HashMap<>();
        Map<String, BigDecimal> yearEndCum = new HashMap<>();
        for (MonthlySummaryDto row : monthly) {
            String year = row.getMonth().substring(0, 4);
            String key = year + "|" + row.getHouseCode();
            AnnualSummaryDto dto = annual.computeIfAbsent(key, k -> {
                AnnualSummaryDto created = new AnnualSummaryDto();
                created.setYear(year);
                created.setHouseCode(row.getHouseCode());
                created.setHouseName(row.getHouseName());
                created.setIncome(BigDecimal.ZERO);
                created.setExpense(BigDecimal.ZERO);
                created.setProfit(BigDecimal.ZERO);
                return created;
            });
            dto.setIncome(dto.getIncome().add(row.getIncome()));
            dto.setExpense(dto.getExpense().add(row.getExpense()));
            dto.setProfit(dto.getProfit().add(row.getProfit()));
            BigDecimal cumulative = cum.merge(row.getHouseCode(), row.getProfit(), BigDecimal::add);
            yearEndCum.put(key, cumulative);
        }

        Map<String, House> houseByCode = houseByCode(workspaceId);
        List<AnnualSummaryDto> result = new ArrayList<>();
        for (Map.Entry<String, AnnualSummaryDto> entry : annual.entrySet()) {
            AnnualSummaryDto row = entry.getValue();
            House house = houseByCode.get(row.getHouseCode());
            BigDecimal investment = house == null ? BigDecimal.ZERO : bd(house.getInvestment());
            BigDecimal cumulative = yearEndCum.getOrDefault(entry.getKey(), BigDecimal.ZERO);
            row.setInvestment(investment);
            row.setCumulative(cumulative);
            row.setStatus(cumulative.compareTo(investment) >= 0 ? "已回本" : "未回本");
            row.setProgress(investment.compareTo(BigDecimal.ZERO) > 0
                    ? cumulative.divide(investment, 6, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO);
            result.add(row);
        }
        return result;
    }

    private void validateHouseAndMonth(Long workspaceId, String houseCode, String month) {
        requireText(houseCode, "房源不能为空");
        if (month == null || !MONTH_PATTERN.matcher(month).matches()) {
            log.warn("月份格式非法 workspaceId={} month={}", workspaceId, month);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "月份格式应为 YYYY-MM");
        }
        if (!houseRepository.existsByCodeAndWorkspaceId(houseCode, workspaceId)) {
            log.warn("房源不存在 workspaceId={} houseCode={}", workspaceId, houseCode);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "房源不存在");
        }
    }

    private String requireText(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }

    private BigDecimal bd(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal incomeTotal(IncomeRecord record) {
        return bd(record.getRent()).add(bd(record.getOtherIncome()));
    }

    private Map<String, House> houseByCode(Long workspaceId) {
        return houseRepository.findByWorkspaceIdOrderByIdAsc(workspaceId).stream()
                .collect(Collectors.toMap(House::getCode, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    private void applyHouse(HouseDto dto, House house) {
        house.setName(requireText(dto.getName(), "房源名称不能为空"));
        house.setAddress(dto.getAddress());
        house.setArea(dto.getArea());
        house.setLayout(dto.getLayout());
        house.setStartDate(dto.getStartDate() == null || dto.getStartDate().isEmpty()
                ? null : LocalDate.parse(dto.getStartDate(), DATE_FORMAT));
        house.setInvestment(bd(dto.getInvestment()));
        house.setStatus(dto.getStatus());
        house.setNotes(dto.getNotes());
    }

    private HouseDto toHouseDto(House house) {
        HouseDto dto = new HouseDto();
        dto.setId(house.getId());
        dto.setCode(house.getCode());
        dto.setName(house.getName());
        dto.setAddress(house.getAddress());
        dto.setArea(house.getArea());
        dto.setLayout(house.getLayout());
        dto.setStartDate(house.getStartDate() == null ? "" : house.getStartDate().format(DATE_FORMAT));
        dto.setInvestment(house.getInvestment());
        dto.setStatus(house.getStatus());
        dto.setNotes(house.getNotes());
        return dto;
    }

    private IncomeDto toIncomeDto(IncomeRecord record, Map<String, House> houseByCode) {
        IncomeDto dto = new IncomeDto();
        dto.setId(record.getId());
        dto.setMonth(record.getMonth());
        dto.setHouseCode(record.getHouseCode());
        House house = houseByCode.get(record.getHouseCode());
        dto.setHouseName(house == null ? record.getHouseCode() : house.getName());
        dto.setRent(record.getRent());
        dto.setOtherIncome(record.getOtherIncome());
        dto.setNotes(record.getNotes());
        return dto;
    }

    private ExpenseDto toExpenseDto(ExpenseRecord record, Map<String, House> houseByCode) {
        ExpenseDto dto = new ExpenseDto();
        dto.setId(record.getId());
        dto.setMonth(record.getMonth());
        dto.setHouseCode(record.getHouseCode());
        House house = houseByCode.get(record.getHouseCode());
        dto.setHouseName(house == null ? record.getHouseCode() : house.getName());
        dto.setCategory(record.getCategory());
        dto.setAmount(record.getAmount());
        dto.setNotes(record.getNotes());
        return dto;
    }
}
