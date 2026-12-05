package com.sugarjar.module.stats;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.module.category.entity.Category;
import com.sugarjar.module.category.mapper.CategoryMapper;
import com.sugarjar.module.ledger.LedgerService;
import com.sugarjar.module.stats.dto.CategoryStat;
import com.sugarjar.module.stats.dto.StatsPeriod;
import com.sugarjar.module.stats.dto.StatsSummary;
import com.sugarjar.module.stats.dto.TrendPoint;
import com.sugarjar.module.transaction.entity.TransactionRecord;
import com.sugarjar.module.transaction.mapper.TransactionMapper;
import com.sugarjar.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 统计的单元测试。不连数据库：selectMaps 用内存里的账目按查询的时间范围和 GROUP BY 现算，
 * 这样既验证 Java 侧的汇总，也验证查询的时间范围（本期、上期同期）对不对。
 */
class StatsServiceTest {

    private static final long LEDGER = 1L;
    private static final long USER = 100L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    private TransactionMapper txnMapper;
    private CategoryMapper categoryMapper;
    private LedgerService ledgerService;
    private StatsService service;
    private final List<TransactionRecord> records = new ArrayList<>();
    private final Map<Long, Category> categories = new HashMap<>();

    @BeforeAll
    static void initMybatis() {
        MybatisPlusTestSupport.initEntities(TransactionRecord.class, Category.class);
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        txnMapper = mock(TransactionMapper.class);
        categoryMapper = mock(CategoryMapper.class);
        ledgerService = mock(LedgerService.class);
        service = new StatsService(txnMapper, categoryMapper, ledgerService);

        // 餐饮(10) > 午餐(11)、晚餐(12)；交通(20)；工资(30, 收入)
        addCategory(10, null, "EXPENSE", "餐饮", "Food");
        addCategory(11, 10L, "EXPENSE", "午餐", "Lunch");
        addCategory(12, 10L, "EXPENSE", "晚餐", "Dinner");
        addCategory(20, null, "EXPENSE", "交通", "Transport");
        addCategory(30, null, "INCOME", "工资", "Salary");
        when(categoryMapper.selectByIds(anyCollection())).thenAnswer(inv -> ((Collection<Long>) inv.getArgument(0))
                .stream().map(categories::get).filter(c -> c != null).collect(Collectors.toList()));
        when(txnMapper.selectMaps(any())).thenAnswer(inv -> aggregate((QueryWrapper<TransactionRecord>) inv.getArgument(0)));
    }

    @Test
    void monthTotalsTrendAndPartialComparison() {
        add("2026-12-01 12:00:00", "EXPENSE", 2500, 11);
        add("2026-12-01 19:00:00", "EXPENSE", 4000, 12);
        add("2026-12-03 08:00:00", "EXPENSE", 600, 20);
        add("2026-12-05 09:00:00", "INCOME", 1000000, 30);
        add("2026-11-02 12:00:00", "EXPENSE", 3000, 11);   // 上月同期内
        add("2026-11-20 12:00:00", "EXPENSE", 99900, 20);  // 上月同期之后，不算
        add("2026-10-31 23:59:59", "EXPENSE", 1, 20);      // 更早，不算

        StatsSummary s = service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2026, 12)), TODAY);

        assertThat(s.getUnit()).isEqualTo("MONTH");
        assertThat(s.getLabel()).isEqualTo("2026-12");
        assertThat(s.getCurrent().getExpense()).isEqualTo(7100);
        assertThat(s.getCurrent().getIncome()).isEqualTo(1000000);
        assertThat(s.getCurrent().getBalance()).isEqualTo(1000000 - 7100);
        assertThat(s.getCurrent().getCount()).isEqualTo(4);
        assertThat(s.getCurrent().getFrom()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(s.getCurrent().getTo()).isEqualTo(LocalDate.of(2026, 12, 31));

        // 12 月还没过完：对比 11 月 1–5 日
        assertThat(s.isPartial()).isTrue();
        assertThat(s.getPrevious().getFrom()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(s.getPrevious().getTo()).isEqualTo(LocalDate.of(2026, 11, 5));
        assertThat(s.getPrevious().getExpense()).isEqualTo(3000);

        // 日均：7100 / 5 天
        assertThat(s.getAvgExpense()).isEqualTo(1420);

        // 趋势：31 天都有点，没账的日子为 0
        assertThat(s.getTrend()).hasSize(31);
        assertThat(s.getTrend().get(0).getKey()).isEqualTo("2026-12-01");
        assertThat(s.getTrend().get(0).getExpense()).isEqualTo(6500);
        assertThat(s.getTrend().get(1).getExpense()).isZero();
        assertThat(s.getTrend().get(4).getIncome()).isEqualTo(1000000);
    }

    @Test
    void pastMonthComparesWithWholePreviousMonth() {
        add("2026-10-15 12:00:00", "EXPENSE", 1000, 20);
        add("2026-09-30 12:00:00", "EXPENSE", 500, 20);

        StatsSummary s = service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2026, 10)), TODAY);

        assertThat(s.isPartial()).isFalse();
        assertThat(s.getPrevious().getFrom()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(s.getPrevious().getTo()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(s.getPrevious().getExpense()).isEqualTo(500);
        assertThat(s.getAvgExpense()).isEqualTo(Math.round(1000 / 31.0));
    }

    @Test
    void sameDayOfPreviousMonthIsCappedAtMonthEnd() {
        // 3 月 31 日看 3 月：上月同期 = 整个 2 月（2 月没有 31 日）
        StatsSummary s = service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2027, 3)), LocalDate.of(2027, 3, 30));
        assertThat(s.isPartial()).isTrue();
        assertThat(s.getPrevious().getTo()).isEqualTo(LocalDate.of(2027, 2, 28));

        // 最后一天已经算「整月」
        s = service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2027, 3)), LocalDate.of(2027, 3, 31));
        assertThat(s.isPartial()).isFalse();
        assertThat(s.getPrevious().getTo()).isEqualTo(LocalDate.of(2027, 2, 28));
    }

    @Test
    void categoriesRollUpToTopLevelWithDrillDown() {
        add("2026-12-01 12:00:00", "EXPENSE", 2500, 11);
        add("2026-12-02 12:00:00", "EXPENSE", 1500, 11);
        add("2026-12-01 19:00:00", "EXPENSE", 4000, 12);
        add("2026-12-02 19:00:00", "EXPENSE", 300, 10);   // 直接记在「餐饮」上
        add("2026-12-03 08:00:00", "EXPENSE", 900, 20);
        add("2026-12-05 09:00:00", "INCOME", 50000, 30);

        StatsSummary s = service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2026, 12)), TODAY);

        List<CategoryStat> exp = s.getExpenseCategories();
        assertThat(exp).extracting(CategoryStat::getCategoryId).containsExactly(10L, 20L);
        CategoryStat food = exp.get(0);
        assertThat(food.getNameZh()).isEqualTo("餐饮");
        assertThat(food.getNameEn()).isEqualTo("Food");
        assertThat(food.getAmount()).isEqualTo(8300);
        assertThat(food.getCount()).isEqualTo(4);
        // 下钻：午餐 4000、晚餐 4000、餐饮本身 300；同额按 id 排
        assertThat(food.getChildren()).extracting(CategoryStat::getCategoryId).containsExactly(11L, 12L, 10L);
        assertThat(food.getChildren()).extracting(CategoryStat::getAmount).containsExactly(4000L, 4000L, 300L);
        assertThat(food.getChildren().get(0).getCount()).isEqualTo(2);
        assertThat(food.getChildren().get(2).isSelf()).isTrue();
        assertThat(food.getChildren().stream().mapToLong(CategoryStat::getAmount).sum()).isEqualTo(food.getAmount());

        // 没有二级分类的账：不下钻
        assertThat(exp.get(1).getChildren()).isEmpty();

        assertThat(s.getIncomeCategories()).extracting(CategoryStat::getCategoryId).containsExactly(30L);
        assertThat(s.getIncomeCategories().get(0).getAmount()).isEqualTo(50000);
    }

    @Test
    void parentOnlyAmountHasNoDrillDown() {
        add("2026-12-02 19:00:00", "EXPENSE", 300, 10);
        StatsSummary s = service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2026, 12)), TODAY);
        assertThat(s.getExpenseCategories()).hasSize(1);
        assertThat(s.getExpenseCategories().get(0).getChildren()).isEmpty();
        assertThat(s.getExpenseCategories().get(0).isSelf()).isFalse();
    }

    @Test
    void unknownCategoryStillCounted() {
        add("2026-12-02 19:00:00", "EXPENSE", 300, 999);
        StatsSummary s = service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2026, 12)), TODAY);
        assertThat(s.getExpenseCategories()).hasSize(1);
        assertThat(s.getExpenseCategories().get(0).getNameEn()).isEqualTo("Unknown");
        assertThat(s.getExpenseCategories().get(0).getAmount()).isEqualTo(300);
    }

    @Test
    void yearTrendByMonthAndMonthlyAverage() {
        add("2026-01-10 12:00:00", "EXPENSE", 1200, 20);
        add("2026-01-20 12:00:00", "INCOME", 5000, 30);
        add("2026-12-05 12:00:00", "EXPENSE", 1200, 20);
        add("2025-06-01 12:00:00", "EXPENSE", 700, 20);   // 去年同期内
        add("2025-12-24 12:00:00", "EXPENSE", 800, 20);   // 去年同期之后

        StatsSummary s = service.summary(LEDGER, USER, StatsPeriod.year(2026), TODAY);

        assertThat(s.getUnit()).isEqualTo("YEAR");
        assertThat(s.getTrend()).hasSize(12);
        assertThat(s.getTrend()).extracting(TrendPoint::getKey).startsWith("2026-01", "2026-02").endsWith("2026-12");
        assertThat(s.getTrend().get(0).getExpense()).isEqualTo(1200);
        assertThat(s.getTrend().get(0).getIncome()).isEqualTo(5000);
        assertThat(s.getTrend().get(11).getExpense()).isEqualTo(1200);
        // 月均：2400 / 12 个月（12 月已开始）
        assertThat(s.getAvgExpense()).isEqualTo(200);
        assertThat(s.isPartial()).isTrue();
        assertThat(s.getPrevious().getFrom()).isEqualTo(LocalDate.of(2025, 1, 1));
        assertThat(s.getPrevious().getTo()).isEqualTo(LocalDate.of(2025, 12, 5));
        assertThat(s.getPrevious().getExpense()).isEqualTo(700);
    }

    @Test
    void averages() {
        StatsPeriod dec = StatsPeriod.month(YearMonth.of(2026, 12));
        assertThat(StatsService.average(3100, dec, LocalDate.of(2026, 11, 30))).isZero();       // 还没开始
        assertThat(StatsService.average(3100, dec, LocalDate.of(2026, 12, 1))).isEqualTo(3100);
        assertThat(StatsService.average(3100, dec, LocalDate.of(2027, 2, 1))).isEqualTo(100);  // 整月 31 天
        StatsPeriod y = StatsPeriod.year(2026);
        assertThat(StatsService.average(1200, y, LocalDate.of(2026, 3, 1))).isEqualTo(400);
        assertThat(StatsService.average(1200, y, LocalDate.of(2027, 3, 1))).isEqualTo(100);
    }

    @Test
    void emptyPeriod() {
        StatsSummary s = service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2026, 12)), TODAY);
        assertThat(s.getCurrent().getCount()).isZero();
        assertThat(s.getExpenseCategories()).isEmpty();
        assertThat(s.getIncomeCategories()).isEmpty();
        assertThat(s.getTrend()).hasSize(31).allMatch(p -> p.getExpense() == 0 && p.getIncome() == 0);
    }

    @Test
    void nonMemberRejected() {
        doThrow(new BizException(ErrorCode.NOT_LEDGER_MEMBER)).when(ledgerService).requireMember(LEDGER, USER);
        BizException e = assertThrows(BizException.class,
                () -> service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2026, 12)), TODAY));
        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_LEDGER_MEMBER);
    }

    @Test
    void queriesFilterByLedgerAndUseRange() {
        service.summary(LEDGER, USER, StatsPeriod.month(YearMonth.of(2026, 12)), TODAY);
        // aggregate() 里断言了每条查询都带 ledger_id，这里确认三条都执行了
        assertThat(queries).hasSize(3);
        assertThat(queries).allMatch(sql -> sql.contains("ledger_id") && sql.contains("occurred_at >=") && sql.contains("occurred_at <"));
    }

    // ---------- 假数据库 ----------

    private final List<String> queries = new ArrayList<>();

    private void addCategory(long id, Long parentId, String type, String zh, String en) {
        Category c = new Category();
        c.setId(id);
        c.setLedgerId(LEDGER);
        c.setParentId(parentId);
        c.setType(type);
        c.setNameZh(zh);
        c.setNameEn(en);
        c.setIcon("x");
        c.setColor("#000000");
        categories.put(id, c);
    }

    private void add(String at, String type, long amount, long categoryId) {
        TransactionRecord r = new TransactionRecord();
        r.setLedgerId(LEDGER);
        r.setOccurredAt(LocalDateTime.parse(at.replace(' ', 'T')));
        r.setType(type);
        r.setAmount(amount);
        r.setCategoryId(categoryId);
        records.add(r);
    }

    /** 按 wrapper 里的时间范围和 SELECT 的列，模拟 MySQL 的 GROUP BY 结果 */
    private List<Map<String, Object>> aggregate(QueryWrapper<TransactionRecord> w) {
        String sql = w.getCustomSqlSegment();
        queries.add(sql);
        assertThat(w.getParamNameValuePairs()).containsValue(LEDGER);
        List<LocalDateTime> times = w.getParamNameValuePairs().values().stream()
                .filter(v -> v instanceof LocalDateTime).map(v -> (LocalDateTime) v).sorted().collect(Collectors.toList());
        LocalDateTime from = times.get(0);
        LocalDateTime to = times.get(1);
        String select = w.getSqlSelect();
        boolean byDay = select.contains("DATE(occurred_at)");
        boolean byCategory = select.contains("category_id");

        Map<String, Map<String, Object>> groups = new LinkedHashMap<>();
        for (TransactionRecord r : records) {
            if (r.getOccurredAt().isBefore(from) || !r.getOccurredAt().isBefore(to)) {
                continue;
            }
            String key = r.getType() + (byDay ? "|" + r.getOccurredAt().toLocalDate() : "")
                    + (byCategory ? "|" + r.getCategoryId() : "");
            Map<String, Object> row = groups.computeIfAbsent(key, k -> {
                Map<String, Object> m = new HashMap<>();
                m.put("type", r.getType());
                if (byDay) {
                    m.put("day", Date.valueOf(r.getOccurredAt().toLocalDate()));
                }
                if (byCategory) {
                    m.put("cid", r.getCategoryId());
                }
                m.put("total", java.math.BigDecimal.ZERO);
                m.put("cnt", 0L);
                return m;
            });
            row.put("total", ((java.math.BigDecimal) row.get("total")).add(java.math.BigDecimal.valueOf(r.getAmount())));
            row.put("cnt", (Long) row.get("cnt") + 1);
        }
        return new ArrayList<>(groups.values());
    }
}
