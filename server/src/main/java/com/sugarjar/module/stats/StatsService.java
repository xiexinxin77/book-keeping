package com.sugarjar.module.stats;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sugarjar.module.category.entity.Category;
import com.sugarjar.module.category.mapper.CategoryMapper;
import com.sugarjar.module.ledger.LedgerService;
import com.sugarjar.module.stats.dto.CategoryStat;
import com.sugarjar.module.stats.dto.PeriodTotals;
import com.sugarjar.module.stats.dto.StatsPeriod;
import com.sugarjar.module.stats.dto.StatsSummary;
import com.sugarjar.module.stats.dto.TrendPoint;
import com.sugarjar.module.transaction.entity.TransactionRecord;
import com.sugarjar.module.transaction.mapper.TransactionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 统计：按月或按年的收支合计、和上期对比、分类占比（可下钻到二级分类）、趋势。
 *
 * <p>全部用 GROUP BY 在数据库里汇总，一次统计 3 条 SQL：
 * 本期按天 × 收支（得到合计、笔数和趋势）、上期按收支、本期按分类 × 收支。
 * 都走 (ledger_id, occurred_at) 索引。
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final TransactionMapper transactionMapper;
    private final CategoryMapper categoryMapper;
    private final LedgerService ledgerService;

    public StatsSummary summary(Long ledgerId, Long userId, StatsPeriod period) {
        return summary(ledgerId, userId, period, LocalDate.now(ZONE));
    }

    /** today 作参数传入，测试时可以固定「今天」 */
    StatsSummary summary(Long ledgerId, Long userId, StatsPeriod period, LocalDate today) {
        ledgerService.requireMember(ledgerId, userId);
        LocalDate start = period.getStart();
        LocalDate end = period.getEnd();

        StatsSummary result = new StatsSummary();
        result.setUnit(period.getUnit());
        result.setLabel(period.getLabel());

        // 1) 本期：按天 × 收支汇总 → 合计、笔数、趋势
        PeriodTotals current = emptyTotals(start, end);
        Map<String, TrendPoint> trend = emptyTrend(period);
        QueryWrapper<TransactionRecord> dayQuery = range(ledgerId, start, end);
        dayQuery.select("DATE(occurred_at) AS day", "type", "SUM(amount) AS total", "COUNT(*) AS cnt")
                .groupBy("DATE(occurred_at)", "type");
        for (Map<String, Object> row : transactionMapper.selectMaps(dayQuery)) {
            LocalDate day = LocalDate.parse(String.valueOf(row.get("day")).substring(0, 10));
            long total = number(row.get("total"));
            boolean income = TransactionRecord.TYPE_INCOME.equals(row.get("type"));
            add(current, income, total, number(row.get("cnt")));
            TrendPoint p = trend.get(period.isYearly() ? YearMonth.from(day).toString() : day.toString());
            if (p != null) {
                if (income) {
                    p.setIncome(p.getIncome() + total);
                } else {
                    p.setExpense(p.getExpense() + total);
                }
            }
        }
        current.setBalance(current.getIncome() - current.getExpense());
        result.setCurrent(current);
        result.setTrend(new ArrayList<>(trend.values()));

        // 2) 上期：本期还没过完时只取上期的同一段日子
        boolean partial = !today.isBefore(start) && today.isBefore(end.minusDays(1));
        result.setPartial(partial);
        StatsPeriod prev = period.previous();
        LocalDate prevEnd = prev.getEnd();
        if (partial) {
            // 12-05 → 11-05；03-30 → 02-28（上月没有这一天时取上月最后一天）
            LocalDate sameDayEnd = period.shiftBack(today).plusDays(1);
            if (sameDayEnd.isBefore(prevEnd)) {
                prevEnd = sameDayEnd;
            }
        }
        result.setPrevious(totals(ledgerId, prev.getStart(), prevEnd));

        // 3) 平均：只按已经过去的天数 / 月数
        result.setAvgExpense(average(current.getExpense(), period, today));

        // 4) 分类占比
        QueryWrapper<TransactionRecord> catQuery = range(ledgerId, start, end);
        catQuery.select("category_id AS cid", "type", "SUM(amount) AS total", "COUNT(*) AS cnt")
                .groupBy("category_id", "type");
        List<Map<String, Object>> catRows = transactionMapper.selectMaps(catQuery);
        result.setExpenseCategories(byCategory(catRows, TransactionRecord.TYPE_EXPENSE));
        result.setIncomeCategories(byCategory(catRows, TransactionRecord.TYPE_INCOME));
        return result;
    }

    // ---------- 内部 ----------

    private PeriodTotals totals(Long ledgerId, LocalDate start, LocalDate end) {
        PeriodTotals t = emptyTotals(start, end);
        QueryWrapper<TransactionRecord> q = range(ledgerId, start, end);
        q.select("type", "SUM(amount) AS total", "COUNT(*) AS cnt").groupBy("type");
        for (Map<String, Object> row : transactionMapper.selectMaps(q)) {
            add(t, TransactionRecord.TYPE_INCOME.equals(row.get("type")), number(row.get("total")), number(row.get("cnt")));
        }
        t.setBalance(t.getIncome() - t.getExpense());
        return t;
    }

    /** [start, end) 的账目；逻辑删除（deleted = 0）由 MyBatis-Plus 自动加 */
    private static QueryWrapper<TransactionRecord> range(Long ledgerId, LocalDate start, LocalDate end) {
        QueryWrapper<TransactionRecord> w = new QueryWrapper<>();
        w.eq("ledger_id", ledgerId)
                .ge("occurred_at", start.atStartOfDay())
                .lt("occurred_at", end.atStartOfDay());
        return w;
    }

    private static PeriodTotals emptyTotals(LocalDate start, LocalDate end) {
        PeriodTotals t = new PeriodTotals();
        t.setFrom(start);
        t.setTo(end.minusDays(1));
        return t;
    }

    private static void add(PeriodTotals t, boolean income, long total, long cnt) {
        if (income) {
            t.setIncome(t.getIncome() + total);
        } else {
            t.setExpense(t.getExpense() + total);
        }
        t.setCount(t.getCount() + cnt);
    }

    /** 补齐每一天（月统计）或每个月（年统计） */
    private static Map<String, TrendPoint> emptyTrend(StatsPeriod period) {
        Map<String, TrendPoint> points = new LinkedHashMap<>();
        if (period.isYearly()) {
            for (YearMonth m = YearMonth.from(period.getStart()); m.atDay(1).isBefore(period.getEnd()); m = m.plusMonths(1)) {
                points.put(m.toString(), new TrendPoint(m.toString()));
            }
        } else {
            for (LocalDate d = period.getStart(); d.isBefore(period.getEnd()); d = d.plusDays(1)) {
                points.put(d.toString(), new TrendPoint(d.toString()));
            }
        }
        return points;
    }

    /** 月：日均支出；年：月均支出。还没开始的周期为 0，过去的周期按整期平均。 */
    static long average(long expense, StatsPeriod period, LocalDate today) {
        LocalDate start = period.getStart();
        if (today.isBefore(start)) {
            return 0;
        }
        LocalDate last = today.isBefore(period.getEnd()) ? today : period.getEnd().minusDays(1);
        long n = period.isYearly()
                ? ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(last)) + 1
                : ChronoUnit.DAYS.between(start, last) + 1;
        return Math.round((double) expense / n);
    }

    /** 按分类 × 收支的汇总行 → 一级分类列表（带二级分类明细），按金额倒序 */
    private List<CategoryStat> byCategory(List<Map<String, Object>> rows, String type) {
        Map<Long, long[]> sums = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            if (!type.equals(row.get("type"))) {
                continue;
            }
            Object id = row.get("cid");
            long[] s = sums.computeIfAbsent(id == null ? null : number(id), k -> new long[2]);
            s[0] += number(row.get("total"));
            s[1] += number(row.get("cnt"));
        }
        if (sums.isEmpty()) {
            return new ArrayList<>();
        }

        Map<Long, Category> byId = loadCategories(sums.keySet());
        Map<Long, CategoryStat> tops = new LinkedHashMap<>();
        Map<Long, CategoryStat> selfItems = new HashMap<>();
        for (Map.Entry<Long, long[]> e : sums.entrySet()) {
            Category c = e.getKey() == null ? null : byId.get(e.getKey());
            Category top = c != null && c.getParentId() != null && byId.containsKey(c.getParentId())
                    ? byId.get(c.getParentId()) : c;
            Long topId = top != null ? top.getId() : e.getKey();
            CategoryStat parent = tops.get(topId);
            if (parent == null) {
                parent = stat(top, topId);
                tops.put(topId, parent);
            }
            parent.setAmount(parent.getAmount() + e.getValue()[0]);
            parent.setCount(parent.getCount() + e.getValue()[1]);
            if (top != c) {
                CategoryStat child = stat(c, e.getKey());
                child.setAmount(e.getValue()[0]);
                child.setCount(e.getValue()[1]);
                parent.getChildren().add(child);
            } else {
                CategoryStat self = stat(c, topId);
                self.setSelf(true);
                self.setAmount(e.getValue()[0]);
                self.setCount(e.getValue()[1]);
                selfItems.put(topId, self);
            }
        }

        Comparator<CategoryStat> byAmount = Comparator.comparingLong(CategoryStat::getAmount).reversed()
                .thenComparing(CategoryStat::getCategoryId, Comparator.nullsLast(Comparator.naturalOrder()));
        List<CategoryStat> list = new ArrayList<>(tops.values());
        for (CategoryStat top : list) {
            // 有二级分类的账时，直接记在一级分类上的部分也列出来，让 children 加起来等于合计
            CategoryStat self = selfItems.get(top.getCategoryId());
            if (!top.getChildren().isEmpty() && self != null) {
                top.getChildren().add(self);
            }
            top.getChildren().sort(byAmount);
        }
        list.sort(byAmount);
        return list;
    }

    /** 一次查出用到的分类和它们的上级（有账的分类不能删除，查不到时显示「未知分类」） */
    private Map<Long, Category> loadCategories(Set<Long> ids) {
        Set<Long> want = new HashSet<>(ids);
        want.remove(null);
        Map<Long, Category> byId = new HashMap<>();
        if (want.isEmpty()) {
            return byId;
        }
        categoryMapper.selectByIds(want).forEach(c -> byId.put(c.getId(), c));
        Set<Long> parentIds = new HashSet<>();
        for (Category c : byId.values()) {
            if (c.getParentId() != null && !byId.containsKey(c.getParentId())) {
                parentIds.add(c.getParentId());
            }
        }
        if (!parentIds.isEmpty()) {
            categoryMapper.selectByIds(parentIds).forEach(c -> byId.put(c.getId(), c));
        }
        return byId;
    }

    private static CategoryStat stat(Category c, Long id) {
        CategoryStat s = new CategoryStat();
        s.setCategoryId(id);
        if (c != null) {
            s.setNameZh(c.getNameZh());
            s.setNameEn(c.getNameEn());
            s.setIcon(c.getIcon());
            s.setColor(c.getColor());
        } else {
            s.setNameZh("未知分类");
            s.setNameEn("Unknown");
        }
        return s;
    }

    private static long number(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
