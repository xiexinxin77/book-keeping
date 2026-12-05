package com.sugarjar.module.category.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Pattern;
import java.util.List;

/**
 * 同一层分类的新顺序。parentId 为空 = 排一级分类；ids 必须是这一层的全部分类（含已隐藏的）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SortCategoryRequest {

    @NotBlank(message = "type 不能为空")
    @Pattern(regexp = "EXPENSE|INCOME", message = "type 只能是 EXPENSE 或 INCOME")
    private String type;

    private Long parentId;

    @NotEmpty(message = "ids 不能为空")
    private List<Long> ids;
}
