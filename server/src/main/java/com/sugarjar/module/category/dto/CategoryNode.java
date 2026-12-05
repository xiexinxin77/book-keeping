package com.sugarjar.module.category.dto;

import com.sugarjar.module.category.entity.Category;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 分类树节点。 */
@Data
@AllArgsConstructor
public class CategoryNode {

    private Long id;
    /** 为空 = 一级分类 */
    private Long parentId;
    private String type;
    private String code;
    /** true = 系统默认分类（新建账本时从模板复制，有 code）；false = 用户自定义分类 */
    private boolean system;
    private String nameZh;
    private String nameEn;
    private String icon;
    private String color;
    private Integer sortOrder;
    private Boolean hidden;
    private List<CategoryNode> children;

    public static CategoryNode of(Category c) {
        return new CategoryNode(c.getId(), c.getParentId(), c.getType(), c.getCode(), c.isSystem(),
                c.getNameZh(), c.getNameEn(), c.getIcon(), c.getColor(), c.getSortOrder(),
                Boolean.TRUE.equals(c.getHidden()), new ArrayList<>());
    }
}
