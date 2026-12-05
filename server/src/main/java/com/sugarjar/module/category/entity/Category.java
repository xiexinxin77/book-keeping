package com.sugarjar.module.category.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分类。ledger_id 为空的是系统模板；新建账本时把模板复制一份到账本下，
 * 之后改名、排序、隐藏都只影响这个账本。
 */
@Data
@TableName("bk_category")
public class Category {

    public static final String TYPE_EXPENSE = "EXPENSE";
    public static final String TYPE_INCOME = "INCOME";

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ledgerId;
    private Long parentId;
    private String type;
    /** 系统分类的固定编码（如 food.lunch），用于多语言和皮肤包换图标；自定义分类为空 */
    private String code;
    private String nameZh;
    private String nameEn;
    private String icon;
    private String color;
    private Integer sortOrder;
    private Boolean hidden;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;

    /** 系统默认分类（从模板复制，有 code）；自定义分类 code 为空 */
    public boolean isSystem() {
        return code != null && !code.trim().isEmpty();
    }
}
