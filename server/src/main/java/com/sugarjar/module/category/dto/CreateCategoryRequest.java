package com.sugarjar.module.category.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * 新建自定义分类。parentId 为空 = 一级分类；不为空 = 放在这个一级分类下面（最多两级）。
 * 自定义分类只有一个名字，中英文界面都显示它。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateCategoryRequest {

    @NotBlank(message = "type 不能为空")
    @Pattern(regexp = "EXPENSE|INCOME", message = "type 只能是 EXPENSE 或 INCOME")
    private String type;

    private Long parentId;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 15, message = "分类名称最多 15 个字")
    private String name;

    @NotBlank(message = "请选择图标")
    @Size(max = 16, message = "图标格式不对")
    private String icon;

    @Pattern(regexp = "#[0-9A-Fa-f]{6}", message = "颜色格式应为 #RRGGBB")
    private String color;
}
