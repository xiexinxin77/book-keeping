package com.sugarjar.module.transaction;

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
import com.sugarjar.support.MybatisPlusTestSupport;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TransactionServiceTest {

    private static final long LEDGER = 1L;
    private static final long OTHER_LEDGER = 2L;
    private static final long USER = 100L;
    private static final LocalDateTime NOON = LocalDateTime.of(2026, 12, 5, 12, 30, 0);

    private TransactionMapper txnMapper;
    private CategoryMapper categoryMapper;
    private LedgerService ledgerService;
    private TransactionService service;

    @BeforeAll
    static void initMybatis() {
        MybatisPlusTestSupport.initEntities(TransactionRecord.class, Category.class);
    }

    @BeforeEach
    void setUp() {
        txnMapper = mock(TransactionMapper.class);
        categoryMapper = mock(CategoryMapper.class);
        ledgerService = mock(LedgerService.class);
        service = new TransactionService(txnMapper, categoryMapper, ledgerService);

        // 账本 1 的分类：餐饮(10) > 午餐(11)；工资(20, 收入)；隐藏的烟酒(30)
        stubCategory(category(10, null, Category.TYPE_EXPENSE, "餐饮", false));
        stubCategory(category(11, 10L, Category.TYPE_EXPENSE, "午餐", false));
        stubCategory(category(20, null, Category.TYPE_INCOME, "工资", false));
        stubCategory(category(30, null, Category.TYPE_EXPENSE, "烟酒", true));
        Category foreign = category(90, null, Category.TYPE_EXPENSE, "别人的", false);
        foreign.setLedgerId(OTHER_LEDGER);
        stubCategory(foreign);
        when(categoryMapper.selectByIds(anyCollection())).thenAnswer(inv -> {
            List<Category> out = new ArrayList<>();
            for (Object id : (java.util.Collection<?>) inv.getArgument(0)) {
                Category c = categoryMapper.selectById((Long) id);
                if (c != null) {
                    out.add(c);
                }
            }
            return out;
        });
        // insert 时模拟数据库回填自增 id
        doAnswer(inv -> {
            ((TransactionRecord) inv.getArgument(0)).setId(500L);
            return 1;
        }).when(txnMapper).insert(any(TransactionRecord.class));
        when(txnMapper.updateById(any(TransactionRecord.class))).thenReturn(1);
    }

    // ---------- 测试数据 ----------

    private final java.util.Map<Long, Category> categories = new java.util.HashMap<>();

    private void stubCategory(Category c) {
        categories.put(c.getId(), c);
        when(categoryMapper.selectById(c.getId())).thenReturn(c);
    }

    private static Category category(long id, Long parentId, String type, String name, boolean hidden) {
        Category c = new Category();
        c.setId(id);
        c.setLedgerId(LEDGER);
        c.setParentId(parentId);
        c.setType(type);
        c.setNameZh(name);
        c.setNameEn(name);
        c.setIcon("🍜");
        c.setColor("#FF8A5B");
        c.setHidden(hidden);
        return c;
    }

    private static SaveTransactionRequest expense(long cents, long categoryId) {
        return new SaveTransactionRequest(TransactionRecord.TYPE_EXPENSE, cents, categoryId, NOON, "  和小林吃面  ", null);
    }

    private static TransactionRecord record(long id, long ledgerId, String type, long cents, long categoryId, LocalDateTime at) {
        TransactionRecord r = new TransactionRecord();
        r.setId(id);
        r.setLedgerId(ledgerId);
        r.setClientId("c-" + id);
        r.setType(type);
        r.setAmount(cents);
        r.setCategoryId(categoryId);
        r.setOccurredAt(at);
        r.setRecorderId(USER);
        r.setPayerId(USER);
        r.setSplitMode(TransactionRecord.SPLIT_NONE);
        r.setSource(TransactionRecord.SOURCE_MANUAL);
        r.setVersion(0);
        return r;
    }

    private static void assertBiz(ErrorCode expected, Executable call) {
        BizException e = assertThrows(BizException.class, call);
        assertThat(e.getErrorCode()).isEqualTo(expected);
    }

    // ---------- 记一笔 ----------

    @Nested
    class Create {

        @Test
        void savesCentsAndFillsRecorderPayerAndCategoryInfo() {
            TransactionView v = service.create(LEDGER, USER, expense(2580, 11));

            ArgumentCaptor<TransactionRecord> saved = ArgumentCaptor.forClass(TransactionRecord.class);
            verify(txnMapper).insert(saved.capture());
            TransactionRecord r = saved.getValue();
            assertThat(r.getLedgerId()).isEqualTo(LEDGER);
            assertThat(r.getAmount()).isEqualTo(2580L);
            assertThat(r.getCategoryId()).isEqualTo(11L);
            assertThat(r.getRecorderId()).isEqualTo(USER);
            assertThat(r.getPayerId()).isEqualTo(USER);
            assertThat(r.getSplitMode()).isEqualTo("NONE");
            assertThat(r.getSource()).isEqualTo("MANUAL");
            assertThat(r.getNote()).isEqualTo("和小林吃面");
            assertThat(r.getClientId()).isNotBlank();

            assertThat(v.getId()).isEqualTo(500L);
            assertThat(v.getCategoryNameZh()).isEqualTo("午餐");
            assertThat(v.getParentCategoryId()).isEqualTo(10L);
            assertThat(v.getParentCategoryNameZh()).isEqualTo("餐饮");
            verify(ledgerService).requireWritable(LEDGER, USER);
        }

        @Test
        void blankNoteIsStoredAsNull() {
            SaveTransactionRequest req = expense(100, 10);
            req.setNote("   ");
            service.create(LEDGER, USER, req);
            ArgumentCaptor<TransactionRecord> saved = ArgumentCaptor.forClass(TransactionRecord.class);
            verify(txnMapper).insert(saved.capture());
            assertThat(saved.getValue().getNote()).isNull();
        }

        @Test
        void sameClientIdReturnsExistingInsteadOfRecordingTwice() {
            TransactionRecord existing = record(42, LEDGER, TransactionRecord.TYPE_EXPENSE, 999, 10, NOON);
            when(txnMapper.selectOne(any())).thenReturn(existing);
            SaveTransactionRequest req = expense(2580, 11);
            req.setClientId("c-42");

            TransactionView v = service.create(LEDGER, USER, req);

            assertThat(v.getId()).isEqualTo(42L);
            assertThat(v.getAmount()).isEqualTo(999L);
            verify(txnMapper, never()).insert(any(TransactionRecord.class));
        }

        @Test
        void clientIdOfDeletedRecordIsRejected() {
            doThrow(new DuplicateKeyException("uk_txn_client")).when(txnMapper).insert(any(TransactionRecord.class));
            SaveTransactionRequest req = expense(100, 10);
            req.setClientId("c-old");
            assertBiz(ErrorCode.TXN_CLIENT_ID_USED, () -> service.create(LEDGER, USER, req));
        }

        @Test
        void categoryFromAnotherLedgerIsRejected() {
            assertBiz(ErrorCode.TXN_CATEGORY_INVALID, () -> service.create(LEDGER, USER, expense(100, 90)));
            verify(txnMapper, never()).insert(any(TransactionRecord.class));
        }

        @Test
        void missingCategoryIsRejected() {
            assertBiz(ErrorCode.TXN_CATEGORY_INVALID, () -> service.create(LEDGER, USER, expense(100, 777)));
        }

        @Test
        void categoryTypeMustMatch() {
            // 支出记到「工资」（收入分类）上
            assertBiz(ErrorCode.TXN_CATEGORY_INVALID, () -> service.create(LEDGER, USER, expense(100, 20)));
        }

        @Test
        void hiddenCategoryCannotBeUsedForNewRecords() {
            assertBiz(ErrorCode.TXN_CATEGORY_INVALID, () -> service.create(LEDGER, USER, expense(100, 30)));
        }

        @Test
        void absurdDateIsRejected() {
            SaveTransactionRequest req = expense(100, 10);
            req.setOccurredAt(LocalDateTime.of(1999, 12, 31, 23, 59));
            assertBiz(ErrorCode.BAD_REQUEST, () -> service.create(LEDGER, USER, req));
            req.setOccurredAt(LocalDateTime.of(2100, 1, 1, 0, 0));
            assertBiz(ErrorCode.BAD_REQUEST, () -> service.create(LEDGER, USER, req));
        }

        @Test
        void nonMemberCannotRecord() {
            doThrow(new BizException(ErrorCode.NOT_LEDGER_MEMBER)).when(ledgerService).requireWritable(LEDGER, USER);
            assertBiz(ErrorCode.NOT_LEDGER_MEMBER, () -> service.create(LEDGER, USER, expense(100, 10)));
            verify(txnMapper, never()).insert(any(TransactionRecord.class));
        }

        @Test
        void archivedLedgerIsReadOnly() {
            doThrow(new BizException(ErrorCode.LEDGER_READONLY)).when(ledgerService).requireWritable(LEDGER, USER);
            assertBiz(ErrorCode.LEDGER_READONLY, () -> service.create(LEDGER, USER, expense(100, 10)));
        }
    }

    // ---------- 改一笔 ----------

    @Nested
    class Update {

        @Test
        void updatesAllEditableFields() {
            TransactionRecord r = record(7, LEDGER, TransactionRecord.TYPE_EXPENSE, 1000, 10, NOON);
            r.setNote("旧备注");
            when(txnMapper.selectById(7L)).thenReturn(r);
            SaveTransactionRequest req = new SaveTransactionRequest(TransactionRecord.TYPE_INCOME, 500000L, 20L,
                    NOON.minusDays(3), "", "ignored");

            TransactionView v = service.update(LEDGER, USER, 7L, req);

            ArgumentCaptor<TransactionRecord> saved = ArgumentCaptor.forClass(TransactionRecord.class);
            verify(txnMapper).updateById(saved.capture());
            TransactionRecord s = saved.getValue();
            assertThat(s.getType()).isEqualTo("INCOME");
            assertThat(s.getAmount()).isEqualTo(500000L);
            assertThat(s.getCategoryId()).isEqualTo(20L);
            assertThat(s.getOccurredAt()).isEqualTo(NOON.minusDays(3));
            assertThat(s.getNote()).isNull();
            assertThat(s.getClientId()).isEqualTo("c-7");
            assertThat(s.getVersion()).isEqualTo(0);
            assertThat(v.getCategoryNameZh()).isEqualTo("工资");
        }

        @Test
        void keepingAHiddenCategoryIsAllowed() {
            when(txnMapper.selectById(8L)).thenReturn(record(8, LEDGER, TransactionRecord.TYPE_EXPENSE, 1000, 30, NOON));
            service.update(LEDGER, USER, 8L, expense(1200, 30));
            verify(txnMapper).updateById(any(TransactionRecord.class));
        }

        @Test
        void switchingToAHiddenCategoryIsRejected() {
            when(txnMapper.selectById(8L)).thenReturn(record(8, LEDGER, TransactionRecord.TYPE_EXPENSE, 1000, 10, NOON));
            assertBiz(ErrorCode.TXN_CATEGORY_INVALID, () -> service.update(LEDGER, USER, 8L, expense(1200, 30)));
        }

        @Test
        void recordOfAnotherLedgerLooksMissing() {
            when(txnMapper.selectById(9L)).thenReturn(record(9, OTHER_LEDGER, TransactionRecord.TYPE_EXPENSE, 1000, 90, NOON));
            assertBiz(ErrorCode.TXN_NOT_FOUND, () -> service.update(LEDGER, USER, 9L, expense(1200, 10)));
            verify(txnMapper, never()).updateById(any(TransactionRecord.class));
        }

        @Test
        void concurrentEditIsReported() {
            when(txnMapper.selectById(7L)).thenReturn(record(7, LEDGER, TransactionRecord.TYPE_EXPENSE, 1000, 10, NOON));
            when(txnMapper.updateById(any(TransactionRecord.class))).thenReturn(0);
            assertBiz(ErrorCode.TXN_CONCURRENT_MODIFIED, () -> service.update(LEDGER, USER, 7L, expense(1200, 10)));
        }
    }

    // ---------- 删一笔 ----------

    @Nested
    class Delete {

        @Test
        void deletesOwnLedgerRecord() {
            when(txnMapper.selectById(7L)).thenReturn(record(7, LEDGER, TransactionRecord.TYPE_EXPENSE, 1000, 10, NOON));
            service.delete(LEDGER, USER, 7L);
            verify(txnMapper).deleteById(7L);
        }

        @Test
        void missingOrForeignRecordIsNotFound() {
            assertBiz(ErrorCode.TXN_NOT_FOUND, () -> service.delete(LEDGER, USER, 404L));
            when(txnMapper.selectById(9L)).thenReturn(record(9, OTHER_LEDGER, TransactionRecord.TYPE_EXPENSE, 1000, 90, NOON));
            assertBiz(ErrorCode.TXN_NOT_FOUND, () -> service.delete(LEDGER, USER, 9L));
            verify(txnMapper, never()).deleteById(any(Long.class));
        }

        @Test
        void nonMemberCannotDelete() {
            doThrow(new BizException(ErrorCode.NOT_LEDGER_MEMBER)).when(ledgerService).requireWritable(LEDGER, USER);
            assertBiz(ErrorCode.NOT_LEDGER_MEMBER, () -> service.delete(LEDGER, USER, 7L));
            verify(txnMapper, never()).deleteById(any(Long.class));
        }
    }

    // ---------- 按月查询 ----------

    @Nested
    class Month {

        @Test
        void groupsByDayWithDailyAndMonthlyTotals() {
            // mapper 按时间倒序返回
            when(txnMapper.selectList(any())).thenReturn(Arrays.asList(
                    record(4, LEDGER, TransactionRecord.TYPE_EXPENSE, 3500, 11, LocalDateTime.of(2026, 12, 31, 23, 59, 59)),
                    record(3, LEDGER, TransactionRecord.TYPE_INCOME, 1200000, 20, LocalDateTime.of(2026, 12, 10, 9, 0)),
                    record(2, LEDGER, TransactionRecord.TYPE_EXPENSE, 1880, 10, LocalDateTime.of(2026, 12, 10, 8, 0)),
                    record(1, LEDGER, TransactionRecord.TYPE_EXPENSE, 99, 10, LocalDateTime.of(2026, 12, 1, 0, 0))));

            MonthTransactions m = service.month(LEDGER, USER, YearMonth.of(2026, 12));

            verify(ledgerService).requireMember(LEDGER, USER);
            assertThat(m.getMonth()).isEqualTo("2026-12");
            assertThat(m.getIncome()).isEqualTo(1200000L);
            assertThat(m.getExpense()).isEqualTo(3500L + 1880L + 99L);
            assertThat(m.getBalance()).isEqualTo(1200000L - 5479L);
            assertThat(m.getCount()).isEqualTo(4);
            assertThat(m.getDays()).extracting(DayGroup::getDate).containsExactly(
                    LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1));
            DayGroup tenth = m.getDays().get(1);
            assertThat(tenth.getIncome()).isEqualTo(1200000L);
            assertThat(tenth.getExpense()).isEqualTo(1880L);
            assertThat(tenth.getItems()).extracting(TransactionView::getId).containsExactly(3L, 2L);
            assertThat(m.getDays().get(0).getItems().get(0).getParentCategoryNameZh()).isEqualTo("餐饮");
        }

        @Test
        void queryCoversExactlyTheCalendarMonth() {
            when(txnMapper.selectList(any())).thenReturn(Collections.emptyList());
            service.month(LEDGER, USER, YearMonth.of(2027, 2));

            ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.Wrapper<TransactionRecord>> q =
                    ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.Wrapper.class);
            verify(txnMapper).selectList(q.capture());
            String sql = q.getValue().getSqlSegment();
            assertThat(sql).contains("ledger_id =").contains("occurred_at >=").contains("occurred_at <");
            // 跨年、闰年边界：2027-02 是 [02-01, 03-01)
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> params =
                    ((com.baomidou.mybatisplus.core.conditions.AbstractWrapper<TransactionRecord, ?, ?>) q.getValue())
                            .getParamNameValuePairs();
            assertThat(params.values()).contains(LocalDateTime.of(2027, 2, 1, 0, 0), LocalDateTime.of(2027, 3, 1, 0, 0));
        }

        @Test
        void emptyMonthHasZeroTotals() {
            when(txnMapper.selectList(any())).thenReturn(Collections.emptyList());
            MonthTransactions m = service.month(LEDGER, USER, YearMonth.of(2026, 11));
            assertThat(m.getIncome()).isZero();
            assertThat(m.getExpense()).isZero();
            assertThat(m.getBalance()).isZero();
            assertThat(m.getDays()).isEmpty();
        }

        @Test
        void nonMemberCannotRead() {
            doThrow(new BizException(ErrorCode.NOT_LEDGER_MEMBER)).when(ledgerService).requireMember(LEDGER, USER);
            assertBiz(ErrorCode.NOT_LEDGER_MEMBER, () -> service.month(LEDGER, USER, YearMonth.of(2026, 12)));
            verify(txnMapper, never()).selectList(any());
        }
    }

    // ---------- 账单明细（筛选、分页） ----------

    @Nested
    class Search {

        private TransactionQuery query() {
            TransactionQuery q = new TransactionQuery();
            q.setMonth("2026-12");
            return q;
        }

        private java.util.Map<String, Object> sumRow(String day, String type, long total, long cnt) {
            java.util.Map<String, Object> m = new java.util.HashMap<>();
            m.put("day", java.sql.Date.valueOf(day));
            m.put("type", type);
            m.put("total", java.math.BigDecimal.valueOf(total));
            m.put("cnt", cnt);
            return m;
        }

        @SuppressWarnings("unchecked")
        private void stubPage(TransactionRecord... records) {
            when(txnMapper.selectPage(any(), any())).thenAnswer(inv -> {
                Page<TransactionRecord> p = inv.getArgument(0);
                p.setRecords(Arrays.asList(records));
                return p;
            });
        }

        @SuppressWarnings("unchecked")
        private String sumSql() {
            ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.Wrapper<TransactionRecord>> q =
                    ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.Wrapper.class);
            verify(txnMapper).selectMaps(q.capture());
            return q.getValue().getSqlSegment();
        }

        @SuppressWarnings("unchecked")
        private java.util.Collection<Object> sumParams() {
            ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.Wrapper<TransactionRecord>> q =
                    ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.Wrapper.class);
            verify(txnMapper).selectMaps(q.capture());
            q.getValue().getSqlSegment(); // 参数在拼 SQL 时才登记
            return ((com.baomidou.mybatisplus.core.conditions.AbstractWrapper<TransactionRecord, ?, ?>) q.getValue())
                    .getParamNameValuePairs().values();
        }

        @Test
        void totalsCoverAllMatchesWhileDaysHoldOnlyThisPage() {
            when(txnMapper.selectMaps(any())).thenReturn(Arrays.asList(
                    sumRow("2026-12-10", "EXPENSE", 3000, 2),
                    sumRow("2026-12-10", "INCOME", 100000, 1),
                    sumRow("2026-12-03", "EXPENSE", 500, 1)));
            // 第 1 页每页 2 条：只拿到 10 号的两笔，但 10 号小计包含 10 号全部 3 笔
            stubPage(record(3, LEDGER, "EXPENSE", 1000, 11, LocalDateTime.of(2026, 12, 10, 20, 0)),
                    record(2, LEDGER, "INCOME", 100000, 20, LocalDateTime.of(2026, 12, 10, 9, 0)));
            TransactionQuery q = query();
            q.setSize(2);

            TransactionPage p = service.search(LEDGER, USER, q);

            assertThat(p.getCount()).isEqualTo(4);
            assertThat(p.getExpense()).isEqualTo(3500);
            assertThat(p.getIncome()).isEqualTo(100000);
            assertThat(p.getBalance()).isEqualTo(96500);
            assertThat(p.isHasMore()).isTrue();
            assertThat(p.getDays()).hasSize(1);
            DayGroup d = p.getDays().get(0);
            assertThat(d.getDate()).isEqualTo(LocalDate.of(2026, 12, 10));
            assertThat(d.getExpense()).isEqualTo(3000);
            assertThat(d.getIncome()).isEqualTo(100000);
            assertThat(d.getItems()).extracting(TransactionView::getId).containsExactly(3L, 2L);
            assertThat(d.getItems().get(0).getParentCategoryNameZh()).isEqualTo("餐饮");
            verify(ledgerService).requireMember(LEDGER, USER);
        }

        @Test
        void lastPageHasNoMore() {
            when(txnMapper.selectMaps(any())).thenReturn(Collections.singletonList(sumRow("2026-12-03", "EXPENSE", 500, 3)));
            stubPage(record(1, LEDGER, "EXPENSE", 500, 10, LocalDateTime.of(2026, 12, 3, 9, 0)));
            TransactionQuery q = query();
            q.setPage(2);
            q.setSize(2);
            assertThat(service.search(LEDGER, USER, q).isHasMore()).isFalse();
        }

        @Test
        void noMatchesSkipsThePageQuery() {
            when(txnMapper.selectMaps(any())).thenReturn(Collections.emptyList());
            TransactionPage p = service.search(LEDGER, USER, query());
            assertThat(p.getCount()).isZero();
            assertThat(p.getDays()).isEmpty();
            assertThat(p.isHasMore()).isFalse();
            verify(txnMapper, never()).selectPage(any(), any());
        }

        @Test
        void parentCategoryIncludesItsChildren() {
            when(txnMapper.selectMaps(any())).thenReturn(Collections.emptyList());
            when(categoryMapper.selectList(any())).thenReturn(Collections.singletonList(categories.get(11L)));
            TransactionQuery q = query();
            q.setCategoryId(10L);
            service.search(LEDGER, USER, q);
            assertThat(sumSql()).contains("category_id IN");
            assertThat(sumParams()).contains(10L, 11L);
        }

        @Test
        void childCategoryMatchesOnlyItself() {
            when(txnMapper.selectMaps(any())).thenReturn(Collections.emptyList());
            TransactionQuery q = query();
            q.setCategoryId(11L);
            service.search(LEDGER, USER, q);
            assertThat(sumParams()).contains(11L).doesNotContain(10L);
            verify(categoryMapper, never()).selectList(any());
        }

        @Test
        void categoryOfAnotherLedgerIsRejected() {
            TransactionQuery q = query();
            q.setCategoryId(90L);
            assertBiz(ErrorCode.CATEGORY_NOT_FOUND, () -> service.search(LEDGER, USER, q));
            verify(txnMapper, never()).selectMaps(any());
        }

        @Test
        void typeKeywordAndAmountRangeBecomeConditions() {
            when(txnMapper.selectMaps(any())).thenReturn(Collections.emptyList());
            TransactionQuery q = query();
            q.setType("EXPENSE");
            q.setKeyword("  打折50%  ");
            q.setMinAmount(100L);
            q.setMaxAmount(5000L);
            service.search(LEDGER, USER, q);
            String sql = sumSql();
            assertThat(sql).contains("type =").contains("amount >=").contains("amount <=")
                    .contains("note LIKE").contains("merchant LIKE");
            // % 按字面搜索，首尾空格去掉
            assertThat(sumParams()).contains("EXPENSE", 100L, 5000L, "%打折50\\%%");
        }

        @Test
        void minAmountAboveMaxIsRejected() {
            TransactionQuery q = query();
            q.setMinAmount(500L);
            q.setMaxAmount(100L);
            assertBiz(ErrorCode.BAD_REQUEST, () -> service.search(LEDGER, USER, q));
        }

        @Test
        void dateRangeIsInclusiveAndMonthWins() {
            TransactionQuery q = new TransactionQuery();
            q.setFrom(LocalDate.of(2026, 11, 20));
            q.setTo(LocalDate.of(2026, 12, 5));
            LocalDateTime[] r = TransactionService.dateRange(q);
            assertThat(r[0]).isEqualTo(LocalDateTime.of(2026, 11, 20, 0, 0));
            assertThat(r[1]).isEqualTo(LocalDateTime.of(2026, 12, 6, 0, 0));

            q.setMonth("2027-02");
            r = TransactionService.dateRange(q);
            assertThat(r[0]).isEqualTo(LocalDateTime.of(2027, 2, 1, 0, 0));
            assertThat(r[1]).isEqualTo(LocalDateTime.of(2027, 3, 1, 0, 0));
        }

        @Test
        void fromAfterToIsRejected() {
            TransactionQuery q = new TransactionQuery();
            q.setFrom(LocalDate.of(2026, 12, 5));
            q.setTo(LocalDate.of(2026, 12, 1));
            assertBiz(ErrorCode.BAD_REQUEST, () -> service.search(LEDGER, USER, q));
        }

        @Test
        void pageSizeIsCapped() {
            when(txnMapper.selectMaps(any())).thenReturn(Collections.emptyList());
            TransactionQuery q = query();
            q.setSize(5000);
            q.setPage(0);
            TransactionPage p = service.search(LEDGER, USER, q);
            assertThat(p.getSize()).isEqualTo(100);
            assertThat(p.getPage()).isEqualTo(1);
        }

        @Test
        void nonMemberCannotSearch() {
            doThrow(new BizException(ErrorCode.NOT_LEDGER_MEMBER)).when(ledgerService).requireMember(LEDGER, USER);
            assertBiz(ErrorCode.NOT_LEDGER_MEMBER, () -> service.search(LEDGER, USER, query()));
            verify(txnMapper, never()).selectMaps(any());
        }
    }
}
