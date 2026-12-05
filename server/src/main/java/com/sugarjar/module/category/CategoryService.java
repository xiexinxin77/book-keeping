package com.sugarjar.module.category;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.module.category.dto.CategoryNode;
import com.sugarjar.module.category.dto.CreateCategoryRequest;
import com.sugarjar.module.category.dto.UpdateCategoryRequest;
import com.sugarjar.module.category.entity.Category;
import com.sugarjar.module.category.mapper.CategoryMapper;
import com.sugarjar.module.ledger.LedgerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 账本分类管理。
 *
 * <p>分类分两种：
 * <ul>
 *   <li><b>默认分类</b>：新建账本时从系统模板复制，带 code（如 food.lunch）。可以换图标颜色、排序、隐藏，
 *       不能改名（名字按 code 做中英文翻译），也不能删除。</li>
 *   <li><b>自定义分类</b>：用户自己建的，code 为空。可以改名、换图标颜色、排序、隐藏；
 *       没有账目、也没有子分类时可以删除。</li>
 * </ul>
 * 规则：最多两级；同一账本、同一收支类型下不能重名（和默认分类也不能重名）。
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    static final String DEFAULT_COLOR = "#5847E8";
    private static final int SORT_STEP = 10;

    private final CategoryMapper categoryMapper;
    private final LedgerService ledgerService;

    /** 分类树（含已隐藏的，前端按 hidden 字段决定显示方式）。 */
    public List<CategoryNode> tree(Long ledgerId, Long userId, String type) {
        ledgerService.requireMember(ledgerId, userId);
        List<Category> all = categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                .eq(Category::getLedgerId, ledgerId)
                .eq(Category::getType, type)
                .orderByAsc(Category::getSortOrder, Category::getId));
        return buildTree(all);
    }

    static List<CategoryNode> buildTree(List<Category> all) {
        Map<Long, CategoryNode> roots = new LinkedHashMap<>();
        all.stream().filter(c -> c.getParentId() == null).forEach(c -> roots.put(c.getId(), CategoryNode.of(c)));
        all.stream().filter(c -> c.getParentId() != null).forEach(c -> {
            CategoryNode parent = roots.get(c.getParentId());
            if (parent != null) {
                parent.getChildren().add(CategoryNode.of(c));
            }
        });
        return new ArrayList<>(roots.values());
    }

    @Transactional
    public CategoryNode create(Long ledgerId, Long userId, CreateCategoryRequest req) {
        ledgerService.requireWritable(ledgerId, userId);
        String name = req.getName().trim();

        Category parent = null;
        if (req.getParentId() != null) {
            parent = load(ledgerId, req.getParentId());
            if (parent.getParentId() != null) {
                throw new BizException(ErrorCode.CATEGORY_LEVEL_EXCEEDED);
            }
            if (!parent.getType().equals(req.getType())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "子分类的收支类型要和上级一致");
            }
        }
        checkNameUnique(ledgerId, req.getType(), name, null);

        Category c = new Category();
        c.setLedgerId(ledgerId);
        c.setParentId(req.getParentId());
        c.setType(req.getType());
        c.setCode(null);
        c.setNameZh(name);
        c.setNameEn(name);
        c.setIcon(req.getIcon().trim());
        c.setColor(req.getColor() != null ? req.getColor().toUpperCase()
                : parent != null ? parent.getColor() : DEFAULT_COLOR);
        c.setSortOrder(nextSortOrder(ledgerId, req.getType(), req.getParentId()));
        c.setHidden(false);
        categoryMapper.insert(c);
        return CategoryNode.of(c);
    }

    @Transactional
    public CategoryNode update(Long ledgerId, Long userId, Long categoryId, UpdateCategoryRequest req) {
        ledgerService.requireWritable(ledgerId, userId);
        Category c = load(ledgerId, categoryId);

        Category patch = new Category();
        patch.setId(c.getId());
        if (req.getName() != null) {
            String name = req.getName().trim();
            boolean renamed = !name.equals(c.getNameZh()) && !name.equals(c.getNameEn());
            if (renamed) {
                if (c.isSystem()) {
                    throw new BizException(ErrorCode.CATEGORY_SYSTEM_READONLY);
                }
                if (name.isEmpty()) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "分类名称不能为空");
                }
                checkNameUnique(ledgerId, c.getType(), name, c.getId());
                patch.setNameZh(name);
                patch.setNameEn(name);
                c.setNameZh(name);
                c.setNameEn(name);
            }
        }
        if (req.getIcon() != null && StringUtils.hasText(req.getIcon())) {
            patch.setIcon(req.getIcon().trim());
            c.setIcon(patch.getIcon());
        }
        if (req.getColor() != null) {
            patch.setColor(req.getColor().toUpperCase());
            c.setColor(patch.getColor());
        }
        categoryMapper.updateById(patch);
        return CategoryNode.of(c);
    }

    /** 隐藏 / 显示。隐藏后记一笔时不再出现，历史账目仍然按原分类统计。 */
    @Transactional
    public void setHidden(Long ledgerId, Long userId, Long categoryId, boolean hidden) {
        ledgerService.requireWritable(ledgerId, userId);
        Category c = load(ledgerId, categoryId);
        Category patch = new Category();
        patch.setId(c.getId());
        patch.setHidden(hidden);
        categoryMapper.updateById(patch);
    }

    /** 同一层分类重新排序：ids 必须正好是这一层的全部分类。 */
    @Transactional
    public void sort(Long ledgerId, Long userId, String type, Long parentId, List<Long> ids) {
        ledgerService.requireWritable(ledgerId, userId);
        List<Category> siblings = categoryMapper.selectList(siblingsQuery(ledgerId, type, parentId));
        Set<Long> expected = new HashSet<>();
        siblings.forEach(s -> expected.add(s.getId()));
        Set<Long> given = new HashSet<>(ids);
        if (given.size() != ids.size() || !given.equals(expected)) {
            throw new BizException(ErrorCode.CATEGORY_SORT_MISMATCH);
        }
        for (int i = 0; i < ids.size(); i++) {
            Category patch = new Category();
            patch.setId(ids.get(i));
            patch.setSortOrder((i + 1) * SORT_STEP);
            categoryMapper.updateById(patch);
        }
    }

    /** 删除：只能删自定义分类，且没有子分类、没有账目；否则只能隐藏。 */
    @Transactional
    public void delete(Long ledgerId, Long userId, Long categoryId) {
        ledgerService.requireWritable(ledgerId, userId);
        Category c = load(ledgerId, categoryId);
        if (c.isSystem()) {
            throw new BizException(ErrorCode.CATEGORY_SYSTEM_READONLY);
        }
        Long children = categoryMapper.selectCount(Wrappers.<Category>lambdaQuery()
                .eq(Category::getLedgerId, ledgerId)
                .eq(Category::getParentId, categoryId));
        if (children != null && children > 0) {
            throw new BizException(ErrorCode.CATEGORY_HAS_CHILDREN);
        }
        if (categoryMapper.countTransactions(categoryId) > 0) {
            throw new BizException(ErrorCode.CATEGORY_IN_USE);
        }
        categoryMapper.deleteById(categoryId);
    }

    /** 取账本下的分类；不属于这个账本的一律当作不存在，避免越权。 */
    private Category load(Long ledgerId, Long categoryId) {
        Category c = categoryMapper.selectById(categoryId);
        if (c == null || !Objects.equals(c.getLedgerId(), ledgerId)) {
            throw new BizException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        return c;
    }

    private void checkNameUnique(Long ledgerId, String type, String name, Long excludeId) {
        Long count = categoryMapper.selectCount(Wrappers.<Category>lambdaQuery()
                .eq(Category::getLedgerId, ledgerId)
                .eq(Category::getType, type)
                .ne(excludeId != null, Category::getId, excludeId)
                .and(w -> w.eq(Category::getNameZh, name).or().eq(Category::getNameEn, name)));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.CATEGORY_NAME_DUPLICATE, "已经有叫「" + name + "」的分类了");
        }
    }

    private int nextSortOrder(Long ledgerId, String type, Long parentId) {
        return categoryMapper.selectList(siblingsQuery(ledgerId, type, parentId)).stream()
                .map(Category::getSortOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + SORT_STEP;
    }

    private static LambdaQueryWrapper<Category> siblingsQuery(Long ledgerId, String type, Long parentId) {
        return Wrappers.<Category>lambdaQuery()
                .eq(Category::getLedgerId, ledgerId)
                .eq(Category::getType, type)
                .isNull(parentId == null, Category::getParentId)
                .eq(parentId != null, Category::getParentId, parentId);
    }
}
