package com.sugarjar.module.category;

import com.sugarjar.common.ApiResult;
import com.sugarjar.module.category.dto.CategoryNode;
import com.sugarjar.module.category.dto.CreateCategoryRequest;
import com.sugarjar.module.category.dto.HideCategoryRequest;
import com.sugarjar.module.category.dto.SortCategoryRequest;
import com.sugarjar.module.category.dto.UpdateCategoryRequest;
import com.sugarjar.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import javax.validation.Valid;
import javax.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "分类")
@RestController
@Validated
@RequestMapping("/api/ledgers/{ledgerId}/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "账本的分类树（一级 + 二级，含已隐藏）",
            description = "system=true 是默认分类，false 是自定义分类；hidden=true 表示已隐藏")
    @GetMapping
    public ApiResult<List<CategoryNode>> tree(
            @PathVariable Long ledgerId,
            @RequestParam(defaultValue = "EXPENSE")
            @Pattern(regexp = "EXPENSE|INCOME", message = "type 只能是 EXPENSE 或 INCOME") String type) {
        return ApiResult.ok(categoryService.tree(ledgerId, SecurityUtils.currentUserId(), type));
    }

    @Operation(summary = "新建自定义分类", description = "parentId 为空是一级分类，否则是它的二级分类；最多两级，同账本同类型不能重名")
    @PostMapping
    public ApiResult<CategoryNode> create(@PathVariable Long ledgerId,
                                          @Valid @RequestBody CreateCategoryRequest req) {
        return ApiResult.ok(categoryService.create(ledgerId, SecurityUtils.currentUserId(), req));
    }

    @Operation(summary = "修改分类（改名、换图标、换颜色）", description = "只更新传入的字段；默认分类不能改名")
    @PutMapping("/{categoryId}")
    public ApiResult<CategoryNode> update(@PathVariable Long ledgerId, @PathVariable Long categoryId,
                                          @Valid @RequestBody UpdateCategoryRequest req) {
        return ApiResult.ok(categoryService.update(ledgerId, SecurityUtils.currentUserId(), categoryId, req));
    }

    @Operation(summary = "隐藏 / 显示分类")
    @PutMapping("/{categoryId}/hidden")
    public ApiResult<Void> hide(@PathVariable Long ledgerId, @PathVariable Long categoryId,
                                @Valid @RequestBody HideCategoryRequest req) {
        categoryService.setHidden(ledgerId, SecurityUtils.currentUserId(), categoryId, req.getHidden());
        return ApiResult.ok();
    }

    @Operation(summary = "同一层分类排序", description = "ids 按新顺序传这一层的全部分类 id（含已隐藏）")
    @PutMapping("/sort")
    public ApiResult<Void> sort(@PathVariable Long ledgerId, @Valid @RequestBody SortCategoryRequest req) {
        categoryService.sort(ledgerId, SecurityUtils.currentUserId(), req.getType(), req.getParentId(), req.getIds());
        return ApiResult.ok();
    }

    @Operation(summary = "删除自定义分类", description = "默认分类、有子分类或有账目的分类不能删，只能隐藏")
    @DeleteMapping("/{categoryId}")
    public ApiResult<Void> delete(@PathVariable Long ledgerId, @PathVariable Long categoryId) {
        categoryService.delete(ledgerId, SecurityUtils.currentUserId(), categoryId);
        return ApiResult.ok();
    }
}
