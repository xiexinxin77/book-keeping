package com.sugarjar.module.stats.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 一个分类的合计。一级分类的 children 是它的二级分类（下钻用），按金额倒序；
 * 直接记在一级分类上的账，在 children 里单独列一项（self = true），这样 children 加起来等于 amount。
 * 没有任何二级分类有账时 children 为空，前端不再下钻。
 */
@Data
public class CategoryStat {

    private Long categoryId;
    private String nameZh;
    private String nameEn;
    private String icon;
    private String color;
    /** 分 */
    private long amount;
    private long count;
    /** true：这一项是「直接记在上级分类上的账」，只出现在 children 里 */
    private boolean self;
    private List<CategoryStat> children = new ArrayList<>();
}
