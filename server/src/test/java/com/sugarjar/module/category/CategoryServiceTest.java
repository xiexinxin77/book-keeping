package com.sugarjar.module.category;

import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.module.category.dto.CategoryNode;
import com.sugarjar.module.category.dto.CreateCategoryRequest;
import com.sugarjar.module.category.dto.UpdateCategoryRequest;
import com.sugarjar.module.category.entity.Category;
import com.sugarjar.module.category.mapper.CategoryMapper;
import com.sugarjar.module.ledger.LedgerService;
import com.sugarjar.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CategoryServiceTest {

    private static final long LEDGER = 1L;
    private static final long OTHER_LEDGER = 2L;
    private static final long USER = 100L;

    private CategoryMapper mapper;
    private LedgerService ledgerService;
    private CategoryService service;

    @BeforeAll
    static void initMybatis() {
        MybatisPlusTestSupport.initEntities(Category.class);
    }

    @BeforeEach
    void setUp() {
        mapper = mock(CategoryMapper.class);
        ledgerService = mock(LedgerService.class);
        service = new CategoryService(mapper, ledgerService);
    }

    // ---------- 测试数据 ----------

    private static Category system(long id, Long parentId, String nameZh, String nameEn) {
        Category c = custom(id, parentId, nameZh);
        c.setCode("sys." + id);
        c.setNameEn(nameEn);
        return c;
    }

    private static Category custom(long id, Long parentId, String name) {
        Category c = new Category();
        c.setId(id);
        c.setLedgerId(LEDGER);
        c.setParentId(parentId);
        c.setType(Category.TYPE_EXPENSE);
        c.setNameZh(name);
        c.setNameEn(name);
        c.setIcon("🍜");
        c.setColor("#FF8A5B");
        c.setSortOrder((int) id * 10);
        c.setHidden(false);
        return c;
    }

    private static void assertBiz(ErrorCode expected, Executable call) {
        BizException e = assertThrows(BizException.class, call);
        assertThat(e.getErrorCode()).isEqualTo(expected);
    }

    // ---------- 查询 ----------

    @Test
    void treeGroupsChildrenUnderParentsAndMarksSystemCategories() {
        when(mapper.selectList(any())).thenReturn(Arrays.asList(
                system(1, null, "餐饮", "Food"),
                custom(2, null, "猫咪"),
                system(3, 1L, "早餐", "Breakfast"),
                custom(4, 1L, "夜宵")));

        List<CategoryNode> tree = service.tree(LEDGER, USER, Category.TYPE_EXPENSE);

        verify(ledgerService).requireMember(LEDGER, USER);
        assertThat(tree).extracting(CategoryNode::getId).containsExactly(1L, 2L);
        assertThat(tree.get(0).isSystem()).isTrue();
        assertThat(tree.get(1).isSystem()).isFalse();
        assertThat(tree.get(0).getChildren()).extracting(CategoryNode::getId).containsExactly(3L, 4L);
        assertThat(tree.get(0).getChildren()).extracting(CategoryNode::isSystem).containsExactly(true, false);
    }

    @Test
    void nonMemberCannotReadTree() {
        doThrow(new BizException(ErrorCode.NOT_LEDGER_MEMBER)).when(ledgerService).requireMember(LEDGER, USER);
        assertBiz(ErrorCode.NOT_LEDGER_MEMBER, () -> service.tree(LEDGER, USER, Category.TYPE_EXPENSE));
        verify(mapper, never()).selectList(any());
    }

    // ---------- 新建 ----------

    @Nested
    class Create {

        @Test
        void createsTopLevelCustomCategoryAtTheEnd() {
            when(mapper.selectCount(any())).thenReturn(0L);
            when(mapper.selectList(any())).thenReturn(Arrays.asList(system(1, null, "餐饮", "Food"), custom(12, null, "猫咪")));

            CategoryNode node = service.create(LEDGER, USER,
                    new CreateCategoryRequest("EXPENSE", null, "  奶茶  ", "🧋", "#ff8a5b"));

            ArgumentCaptor<Category> saved = ArgumentCaptor.forClass(Category.class);
            verify(mapper).insert(saved.capture());
            Category c = saved.getValue();
            assertThat(c.getLedgerId()).isEqualTo(LEDGER);
            assertThat(c.getParentId()).isNull();
            assertThat(c.getCode()).as("自定义分类没有 code").isNull();
            assertThat(c.getNameZh()).isEqualTo("奶茶");
            assertThat(c.getNameEn()).isEqualTo("奶茶");
            assertThat(c.getColor()).isEqualTo("#FF8A5B");
            assertThat(c.getSortOrder()).as("排在同层最后").isEqualTo(130);
            assertThat(c.getHidden()).isFalse();
            assertThat(node.isSystem()).isFalse();
            verify(ledgerService).requireWritable(LEDGER, USER);
        }

        @Test
        void childInheritsParentColorWhenNoneGiven() {
            when(mapper.selectById(1L)).thenReturn(system(1, null, "餐饮", "Food"));
            when(mapper.selectCount(any())).thenReturn(0L);
            when(mapper.selectList(any())).thenReturn(Collections.emptyList());

            service.create(LEDGER, USER, new CreateCategoryRequest("EXPENSE", 1L, "夜宵", "🍢", null));

            ArgumentCaptor<Category> saved = ArgumentCaptor.forClass(Category.class);
            verify(mapper).insert(saved.capture());
            assertThat(saved.getValue().getParentId()).isEqualTo(1L);
            assertThat(saved.getValue().getColor()).isEqualTo("#FF8A5B");
            assertThat(saved.getValue().getSortOrder()).isEqualTo(10);
        }

        @Test
        void rejectsThirdLevel() {
            when(mapper.selectById(3L)).thenReturn(system(3, 1L, "早餐", "Breakfast"));
            assertBiz(ErrorCode.CATEGORY_LEVEL_EXCEEDED, () -> service.create(LEDGER, USER,
                    new CreateCategoryRequest("EXPENSE", 3L, "豆浆", "🥛", null)));
            verify(mapper, never()).insert(any(Category.class));
        }

        @Test
        void rejectsParentOfDifferentType() {
            Category income = custom(43, null, "工资");
            income.setType(Category.TYPE_INCOME);
            when(mapper.selectById(43L)).thenReturn(income);
            assertBiz(ErrorCode.BAD_REQUEST, () -> service.create(LEDGER, USER,
                    new CreateCategoryRequest("EXPENSE", 43L, "加班餐", "🍱", null)));
        }

        @Test
        void rejectsParentFromAnotherLedger() {
            Category foreign = custom(9, null, "别人的");
            foreign.setLedgerId(OTHER_LEDGER);
            when(mapper.selectById(9L)).thenReturn(foreign);
            assertBiz(ErrorCode.CATEGORY_NOT_FOUND, () -> service.create(LEDGER, USER,
                    new CreateCategoryRequest("EXPENSE", 9L, "子分类", "🍱", null)));
        }

        @Test
        void rejectsDuplicateName() {
            when(mapper.selectCount(any())).thenReturn(1L);
            assertBiz(ErrorCode.CATEGORY_NAME_DUPLICATE, () -> service.create(LEDGER, USER,
                    new CreateCategoryRequest("EXPENSE", null, "餐饮", "🍜", null)));
            verify(mapper, never()).insert(any(Category.class));
        }

        @Test
        void archivedLedgerIsReadOnly() {
            doThrow(new BizException(ErrorCode.LEDGER_READONLY)).when(ledgerService).requireWritable(LEDGER, USER);
            assertBiz(ErrorCode.LEDGER_READONLY, () -> service.create(LEDGER, USER,
                    new CreateCategoryRequest("EXPENSE", null, "奶茶", "🧋", null)));
            verify(mapper, never()).insert(any(Category.class));
        }
    }

    // ---------- 修改 ----------

    @Nested
    class Update {

        @Test
        void renamesCustomCategory() {
            when(mapper.selectById(12L)).thenReturn(custom(12, null, "猫咪"));
            when(mapper.selectCount(any())).thenReturn(0L);

            CategoryNode node = service.update(LEDGER, USER, 12L, new UpdateCategoryRequest("猫粮", "🐱", "#c49a6c"));

            ArgumentCaptor<Category> patch = ArgumentCaptor.forClass(Category.class);
            verify(mapper).updateById(patch.capture());
            assertThat(patch.getValue().getNameZh()).isEqualTo("猫粮");
            assertThat(patch.getValue().getNameEn()).isEqualTo("猫粮");
            assertThat(patch.getValue().getIcon()).isEqualTo("🐱");
            assertThat(patch.getValue().getColor()).isEqualTo("#C49A6C");
            assertThat(node.getNameZh()).isEqualTo("猫粮");
        }

        @Test
        void systemCategoryCannotBeRenamed() {
            when(mapper.selectById(1L)).thenReturn(system(1, null, "餐饮", "Food"));
            assertBiz(ErrorCode.CATEGORY_SYSTEM_READONLY,
                    () -> service.update(LEDGER, USER, 1L, new UpdateCategoryRequest("吃饭", null, null)));
            verify(mapper, never()).updateById(any(Category.class));
        }

        @Test
        void systemCategoryCanChangeIconAndColorWhenNameIsUnchanged() {
            when(mapper.selectById(1L)).thenReturn(system(1, null, "餐饮", "Food"));

            service.update(LEDGER, USER, 1L, new UpdateCategoryRequest("Food", "🍕", "#E85A9B"));

            ArgumentCaptor<Category> patch = ArgumentCaptor.forClass(Category.class);
            verify(mapper).updateById(patch.capture());
            assertThat(patch.getValue().getNameZh()).isNull();
            assertThat(patch.getValue().getIcon()).isEqualTo("🍕");
            assertThat(patch.getValue().getColor()).isEqualTo("#E85A9B");
        }

        @Test
        void renameToExistingNameIsRejected() {
            when(mapper.selectById(12L)).thenReturn(custom(12, null, "猫咪"));
            when(mapper.selectCount(any())).thenReturn(1L);
            assertBiz(ErrorCode.CATEGORY_NAME_DUPLICATE,
                    () -> service.update(LEDGER, USER, 12L, new UpdateCategoryRequest("餐饮", null, null)));
        }

        @Test
        void categoryOfAnotherLedgerIsNotFound() {
            Category foreign = custom(12, null, "猫咪");
            foreign.setLedgerId(OTHER_LEDGER);
            when(mapper.selectById(12L)).thenReturn(foreign);
            assertBiz(ErrorCode.CATEGORY_NOT_FOUND,
                    () -> service.update(LEDGER, USER, 12L, new UpdateCategoryRequest(null, "🐶", null)));
        }
    }

    // ---------- 隐藏、排序 ----------

    @Test
    void hidesSystemCategory() {
        when(mapper.selectById(1L)).thenReturn(system(1, null, "餐饮", "Food"));

        service.setHidden(LEDGER, USER, 1L, true);

        ArgumentCaptor<Category> patch = ArgumentCaptor.forClass(Category.class);
        verify(mapper).updateById(patch.capture());
        assertThat(patch.getValue().getId()).isEqualTo(1L);
        assertThat(patch.getValue().getHidden()).isTrue();
    }

    @Test
    void sortRewritesSortOrderInGivenOrder() {
        when(mapper.selectList(any())).thenReturn(Arrays.asList(
                system(1, null, "餐饮", "Food"), system(8, null, "约会", "Dates"), custom(12, null, "猫咪")));

        service.sort(LEDGER, USER, "EXPENSE", null, Arrays.asList(12L, 1L, 8L));

        ArgumentCaptor<Category> patch = ArgumentCaptor.forClass(Category.class);
        verify(mapper, times(3)).updateById(patch.capture());
        assertThat(patch.getAllValues()).extracting(Category::getId).containsExactly(12L, 1L, 8L);
        assertThat(patch.getAllValues()).extracting(Category::getSortOrder).containsExactly(10, 20, 30);
    }

    @Test
    void sortRejectsIncompleteOrForeignIds() {
        when(mapper.selectList(any())).thenReturn(Arrays.asList(
                system(1, null, "餐饮", "Food"), system(8, null, "约会", "Dates")));

        assertBiz(ErrorCode.CATEGORY_SORT_MISMATCH,
                () -> service.sort(LEDGER, USER, "EXPENSE", null, Arrays.asList(8L)));
        assertBiz(ErrorCode.CATEGORY_SORT_MISMATCH,
                () -> service.sort(LEDGER, USER, "EXPENSE", null, Arrays.asList(8L, 1L, 999L)));
        assertBiz(ErrorCode.CATEGORY_SORT_MISMATCH,
                () -> service.sort(LEDGER, USER, "EXPENSE", null, Arrays.asList(8L, 8L)));
        verify(mapper, never()).updateById(any(Category.class));
    }

    // ---------- 删除 ----------

    @Nested
    class Delete {

        @Test
        void deletesUnusedCustomCategory() {
            when(mapper.selectById(12L)).thenReturn(custom(12, null, "猫咪"));
            when(mapper.selectCount(any())).thenReturn(0L);
            when(mapper.countTransactions(12L)).thenReturn(0L);

            service.delete(LEDGER, USER, 12L);

            verify(mapper).deleteById(12L);
        }

        @Test
        void systemCategoryCannotBeDeleted() {
            when(mapper.selectById(1L)).thenReturn(system(1, null, "餐饮", "Food"));
            assertBiz(ErrorCode.CATEGORY_SYSTEM_READONLY, () -> service.delete(LEDGER, USER, 1L));
            verify(mapper, never()).deleteById(any(Long.class));
        }

        @Test
        void categoryWithTransactionsCanOnlyBeHidden() {
            when(mapper.selectById(12L)).thenReturn(custom(12, null, "猫咪"));
            when(mapper.selectCount(any())).thenReturn(0L);
            when(mapper.countTransactions(12L)).thenReturn(3L);
            assertBiz(ErrorCode.CATEGORY_IN_USE, () -> service.delete(LEDGER, USER, 12L));
            verify(mapper, never()).deleteById(any(Long.class));
        }

        @Test
        void categoryWithChildrenCannotBeDeleted() {
            when(mapper.selectById(12L)).thenReturn(custom(12, null, "猫咪"));
            when(mapper.selectCount(any())).thenReturn(2L);
            assertBiz(ErrorCode.CATEGORY_HAS_CHILDREN, () -> service.delete(LEDGER, USER, 12L));
            verify(mapper, never()).deleteById(any(Long.class));
        }
    }
}
