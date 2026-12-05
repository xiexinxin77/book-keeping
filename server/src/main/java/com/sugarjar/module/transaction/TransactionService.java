package com.sugarjar.module.transaction;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.module.category.entity.Category;
import com.sugarjar.module.category.mapper.CategoryMapper;
import com.sugarjar.module.ledger.LedgerService;
import com.sugarjar.module.transaction.dto.DayGroup;
import com.sugarjar.module.transaction.dto.MonthTransactions;
import com.sugarjar.module.transaction.dto.SaveTransactionRequest;
import com.sugarjar.module.transaction.dto.TransactionPage;
import com.sugarjar.module.transaction.dto.TransactionQuery;
import com.sugarjar.module.transaction.dto.TransactionView;
import com.sugarjar.module.transaction.entity.TransactionRecord;
import com.sugarjar.module.transaction.mapper.TransactionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 记账：新增、修改、删除、按月查询。
 *
 * <p>规则：
 * <ul>
 *   <li>金额按「分」存，恒为正数，收支看 type。</li>
 *   <li>分类必须属于同一个账本、收支类型一致；新记的账不能用已隐藏的分类（改旧账时保持原分类不受影响）。</li>
 *   <li>账本成员才能看；账本归档（解绑后只读）时不能增删改。</li>
 *   <li>同一账本内 clientId 唯一：同一个 clientId 重复提交，直接返回第一次记的那笔（网络重试不会记两次）。</li>
 *   <li>删除是逻辑删除，合计会立即排除它。</li>
 * </ul>
 * 账单明细（{@link #search}）：按月或日期区间、收支、分类（含子分类）、关键字、金额区间筛选，分页返回。
 * 分摊（AA、按比例）在排期 I 再做，现在付款人 = 记账人，split_mode = NONE。
 */
@Service
@RequiredArgsConstructor
public class TransactionService {

    /** 允许的日期范围，挡住明显输错的年份 */
    static final LocalDateTime EARLIEST = LocalDateTime.of(2000, 1, 1, 0, 0);
    static final LocalDateTime LATEST = LocalDateTime.of(2100, 1, 1, 0, 0);
    static final int MAX_PAGE_SIZE = 100;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final TransactionMapper transactionMapper;
    private final CategoryMapper categoryMapper;
    private final LedgerService ledgerService;

    @Transactional
    public TransactionView create(Long ledgerId, Long userId, SaveTransactionRequest req) {
        ledgerService.requireWritable(ledgerId, userId);
        String clientId = StringUtils.hasText(req.getClientId()) ? req.getClientId().trim() : UUID.randomUUID().toString();

        TransactionRecord existing = transactionMapper.selectOne(Wrappers.<TransactionRecord>lambdaQuery()
                .eq(TransactionRecord::getLedgerId, ledgerId)
                .eq(TransactionRecord::getClientId, clientId));
        if (existing != null) {
            return toView(existing);
        }

        checkDate(req.getOccurredAt());
        Category category = loadCategory(ledgerId, req.getCategoryId(), req.getType());
        if (Boolean.TRUE.equals(category.getHidden())) {
            throw new BizException(ErrorCode.TXN_CATEGORY_INVALID, "这个分类已隐藏，请换一个分类");
        }

        TransactionRecord r = new TransactionRecord();
        r.setLedgerId(ledgerId);
        r.setClientId(clientId);
        r.setType(req.getType());
        r.setAmount(req.getAmount());
        r.setCategoryId(category.getId());
        r.setOccurredAt(req.getOccurredAt());
        r.setNote(trimToNull(req.getNote()));
        r.setRecorderId(userId);
        r.setPayerId(userId);
        r.setSplitMode(TransactionRecord.SPLIT_NONE);
        r.setSource(TransactionRecord.SOURCE_MANUAL);
        r.setVersion(0);
        try {
            transactionMapper.insert(r);
        } catch (DuplicateKeyException e) {
            // 同一个 clientId 的账被删过（逻辑删除仍占着唯一索引），或者并发重复提交
            throw new BizException(ErrorCode.TXN_CLIENT_ID_USED);
        }
        return toView(r);
    }

    @Transactional
    public TransactionView update(Long ledgerId, Long userId, Long id, SaveTransactionRequest req) {
        ledgerService.requireWritable(ledgerId, userId);
        TransactionRecord r = load(ledgerId, id);
        checkDate(req.getOccurredAt());
        Category category = loadCategory(ledgerId, req.getCategoryId(), req.getType());
        boolean categoryChanged = !Objects.equals(category.getId(), r.getCategoryId());
        if (categoryChanged && Boolean.TRUE.equals(category.getHidden())) {
            throw new BizException(ErrorCode.TXN_CATEGORY_INVALID, "这个分类已隐藏，请换一个分类");
        }

        r.setType(req.getType());
        r.setAmount(req.getAmount());
        r.setCategoryId(category.getId());
        r.setOccurredAt(req.getOccurredAt());
        r.setNote(trimToNull(req.getNote()));
        // 带着读出来的 version 更新，期间被别人改过就更新 0 行（乐观锁）
        int rows = transactionMapper.updateById(r);
        if (rows == 0) {
            throw new BizException(ErrorCode.TXN_CONCURRENT_MODIFIED);
        }
        return toView(r, category);
    }

    @Transactional
    public void delete(Long ledgerId, Long userId, Long id) {
        ledgerService.requireWritable(ledgerId, userId);
        TransactionRecord r = load(ledgerId, id);
        transactionMapper.deleteById(r.getId());
    }

    public TransactionView get(Long ledgerId, Long userId, Long id) {
        ledgerService.requireMember(ledgerId, userId);
        return toView(load(ledgerId, id));
    }

    /** 某个月的流水：当月合计 + 按天分组，日期和时间都倒序。 */
    public MonthTransactions month(Long ledgerId, Long userId, YearMonth month) {
        ledgerService.requireMember(ledgerId, userId);
        LocalDateTime start = month.atDay(1).atStartOfDay();
        LocalDateTime end = month.plusMonths(1).atDay(1).atStartOfDay();
        List<TransactionRecord> records = transactionMapper.selectList(Wrappers.<TransactionRecord>lambdaQuery()
                .eq(TransactionRecord::getLedgerId, ledgerId)
                .ge(TransactionRecord::getOccurredAt, start)
                .lt(TransactionRecord::getOccurredAt, end)
                .orderByDesc(TransactionRecord::getOccurredAt, TransactionRecord::getId));
        return summarize(month, toViews(records));
    }

    /**
     * 账单明细：按条件筛选，分页返回（时间倒序）。
     * 合计和每天的小计都按「全部符合条件的账目」算，不受分页影响。
     */
    public TransactionPage search(Long ledgerId, Long userId, TransactionQuery q) {
        ledgerService.requireMember(ledgerId, userId);
        LocalDateTime[] range = dateRange(q);
        if (q.getMinAmount() != null && q.getMaxAmount() != null && q.getMinAmount() > q.getMaxAmount()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "最小金额不能大于最大金额");
        }
        List<Long> categoryIds = q.getCategoryId() == null ? null : categoryWithChildren(ledgerId, q.getCategoryId());
        String keyword = escapeLike(trimToNull(q.getKeyword()));
        int size = Math.min(Math.max(q.getSize(), 1), MAX_PAGE_SIZE);
        int page = Math.max(q.getPage(), 1);

        TransactionPage result = new TransactionPage();
        result.setPage(page);
        result.setSize(size);

        // 1) 按天 + 收支汇总：一次 GROUP BY 得到总计、笔数和每天小计
        QueryWrapper<TransactionRecord> sumQuery = filter(ledgerId, range, q, categoryIds, keyword);
        sumQuery.select("DATE(occurred_at) AS day", "type", "SUM(amount) AS total", "COUNT(*) AS cnt")
                .groupBy("DATE(occurred_at)", "type");
        Map<LocalDate, long[]> dayTotals = new HashMap<>();
        for (Map<String, Object> row : transactionMapper.selectMaps(sumQuery)) {
            LocalDate day = LocalDate.parse(String.valueOf(row.get("day")).substring(0, 10));
            long total = ((Number) row.get("total")).longValue();
            long cnt = ((Number) row.get("cnt")).longValue();
            long[] t = dayTotals.computeIfAbsent(day, d -> new long[2]);
            if (TransactionRecord.TYPE_INCOME.equals(row.get("type"))) {
                t[0] += total;
                result.setIncome(result.getIncome() + total);
            } else {
                t[1] += total;
                result.setExpense(result.getExpense() + total);
            }
            result.setCount(result.getCount() + cnt);
        }
        result.setBalance(result.getIncome() - result.getExpense());
        result.setHasMore((long) page * size < result.getCount());
        if (result.getCount() == 0 || (long) (page - 1) * size >= result.getCount()) {
            return result;
        }

        // 2) 这一页的账目（总数上面已算出，分页不再 count）
        QueryWrapper<TransactionRecord> listQuery = filter(ledgerId, range, q, categoryIds, keyword);
        listQuery.orderByDesc("occurred_at", "id");
        List<TransactionRecord> records = transactionMapper.selectPage(new Page<>(page, size, false), listQuery).getRecords();

        Map<LocalDate, DayGroup> days = new LinkedHashMap<>();
        for (TransactionView v : toViews(records)) {
            LocalDate date = v.getOccurredAt().toLocalDate();
            DayGroup day = days.get(date);
            if (day == null) {
                day = new DayGroup();
                day.setDate(date);
                long[] t = dayTotals.get(date);
                if (t != null) {
                    day.setIncome(t[0]);
                    day.setExpense(t[1]);
                }
                days.put(date, day);
            }
            day.getItems().add(v);
        }
        result.setDays(new ArrayList<>(days.values()));
        return result;
    }

    /** 合计和按天分组。views 需已按时间倒序。 */
    static MonthTransactions summarize(YearMonth month, List<TransactionView> views) {
        MonthTransactions result = new MonthTransactions();
        result.setMonth(month.toString());
        Map<LocalDate, DayGroup> days = new LinkedHashMap<>();
        for (TransactionView v : views) {
            LocalDate date = v.getOccurredAt().toLocalDate();
            DayGroup day = days.get(date);
            if (day == null) {
                day = new DayGroup();
                day.setDate(date);
                days.put(date, day);
            }
            day.getItems().add(v);
            if (TransactionRecord.TYPE_INCOME.equals(v.getType())) {
                day.setIncome(day.getIncome() + v.getAmount());
                result.setIncome(result.getIncome() + v.getAmount());
            } else {
                day.setExpense(day.getExpense() + v.getAmount());
                result.setExpense(result.getExpense() + v.getAmount());
            }
        }
        result.setBalance(result.getIncome() - result.getExpense());
        result.setCount(views.size());
        result.setDays(new ArrayList<>(days.values()));
        return result;
    }

    // ---------- 内部 ----------

    /** 取账本下的账目；不属于这个账本的一律当作不存在，避免越权。 */
    private TransactionRecord load(Long ledgerId, Long id) {
        TransactionRecord r = transactionMapper.selectById(id);
        if (r == null || !Objects.equals(r.getLedgerId(), ledgerId)) {
            throw new BizException(ErrorCode.TXN_NOT_FOUND);
        }
        return r;
    }

    /** 查询的时间范围 [start, end)。month 优先；否则 from / to（含当天）；都不传为本月。 */
    static LocalDateTime[] dateRange(TransactionQuery q) {
        if (StringUtils.hasText(q.getMonth()) || (q.getFrom() == null && q.getTo() == null)) {
            YearMonth ym = StringUtils.hasText(q.getMonth()) ? YearMonth.parse(q.getMonth()) : YearMonth.now(ZONE);
            return new LocalDateTime[]{ym.atDay(1).atStartOfDay(), ym.plusMonths(1).atDay(1).atStartOfDay()};
        }
        if (q.getFrom() != null && q.getTo() != null && q.getFrom().isAfter(q.getTo())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        LocalDateTime start = q.getFrom() == null ? EARLIEST : q.getFrom().atStartOfDay();
        LocalDateTime end = q.getTo() == null ? LATEST : q.getTo().plusDays(1).atStartOfDay();
        return new LocalDateTime[]{start, end};
    }

    /** 分类筛选：一级分类连同它的二级分类一起查。分类不属于这个账本时当作不存在。 */
    private List<Long> categoryWithChildren(Long ledgerId, Long categoryId) {
        Category c = categoryMapper.selectById(categoryId);
        if (c == null || !Objects.equals(c.getLedgerId(), ledgerId)) {
            throw new BizException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        List<Long> ids = new ArrayList<>();
        ids.add(c.getId());
        if (c.getParentId() == null) {
            categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                            .eq(Category::getLedgerId, ledgerId)
                            .eq(Category::getParentId, c.getId()))
                    .forEach(child -> ids.add(child.getId()));
        }
        return ids;
    }

    /** 明细查询和汇总共用的条件。逻辑删除（deleted = 0）由 MyBatis-Plus 自动加。 */
    private static QueryWrapper<TransactionRecord> filter(Long ledgerId, LocalDateTime[] range, TransactionQuery q,
                                                          List<Long> categoryIds, String keyword) {
        QueryWrapper<TransactionRecord> w = new QueryWrapper<>();
        w.eq("ledger_id", ledgerId)
                .ge("occurred_at", range[0])
                .lt("occurred_at", range[1])
                .eq(StringUtils.hasText(q.getType()), "type", q.getType())
                .in(categoryIds != null, "category_id", categoryIds)
                .ge(q.getMinAmount() != null, "amount", q.getMinAmount())
                .le(q.getMaxAmount() != null, "amount", q.getMaxAmount());
        if (keyword != null) {
            w.and(x -> x.like("note", keyword).or().like("merchant", keyword));
        }
        return w;
    }

    /** LIKE 里 % 和 _ 是通配符，用户搜「50%」时要按字面匹配 */
    static String escapeLike(String s) {
        if (s == null) {
            return null;
        }
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private Category loadCategory(Long ledgerId, Long categoryId, String type) {
        Category c = categoryMapper.selectById(categoryId);
        if (c == null || !Objects.equals(c.getLedgerId(), ledgerId)) {
            throw new BizException(ErrorCode.TXN_CATEGORY_INVALID);
        }
        if (!Objects.equals(c.getType(), type)) {
            throw new BizException(ErrorCode.TXN_CATEGORY_INVALID, "分类和收支类型不一致");
        }
        return c;
    }

    private static void checkDate(LocalDateTime t) {
        if (t == null || t.isBefore(EARLIEST) || !t.isBefore(LATEST)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "日期不正确");
        }
    }

    private static String trimToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    private TransactionView toView(TransactionRecord r) {
        return toViews(Collections.singletonList(r)).get(0);
    }

    private TransactionView toView(TransactionRecord r, Category category) {
        Category parent = category.getParentId() != null ? categoryMapper.selectById(category.getParentId()) : null;
        return TransactionView.of(r, category, parent);
    }

    /** 批量带上分类信息：一次查出所有用到的分类和它们的上级。 */
    private List<TransactionView> toViews(List<TransactionRecord> records) {
        if (records.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> ids = new HashSet<>();
        records.forEach(r -> ids.add(r.getCategoryId()));
        Map<Long, Category> byId = new HashMap<>();
        categoryMapper.selectByIds(ids).forEach(c -> byId.put(c.getId(), c));
        Set<Long> parentIds = new HashSet<>();
        byId.values().forEach(c -> {
            if (c.getParentId() != null && !byId.containsKey(c.getParentId())) {
                parentIds.add(c.getParentId());
            }
        });
        if (!parentIds.isEmpty()) {
            categoryMapper.selectByIds(parentIds).forEach(c -> byId.put(c.getId(), c));
        }
        List<TransactionView> views = new ArrayList<>(records.size());
        for (TransactionRecord r : records) {
            Category c = byId.get(r.getCategoryId());
            Category parent = c != null && c.getParentId() != null ? byId.get(c.getParentId()) : null;
            views.add(TransactionView.of(r, c, parent));
        }
        return views;
    }
}
