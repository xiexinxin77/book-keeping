package com.sugarjar.module.category.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotNull;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HideCategoryRequest {

    @NotNull(message = "hidden 不能为空")
    private Boolean hidden;
}
