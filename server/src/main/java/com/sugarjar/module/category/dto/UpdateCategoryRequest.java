package com.sugarjar.module.category.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * 修改分类：只更新传入的字段。
 * 默认分类只能换图标和颜色；改名只对自定义分类开放（默认分类的名字按 code 做多语言翻译）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCategoryRequest {

    @Size(min = 1, max = 15, message = "分类名称 1-15 个字")
    private String name;

    @Size(min = 1, max = 16, message = "图标格式不对")
    private String icon;

    @Pattern(regexp = "#[0-9A-Fa-f]{6}", message = "颜色格式应为 #RRGGBB")
    private String color;
}
