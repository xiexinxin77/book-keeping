package com.sugarjar.module.transaction.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.sugarjar.module.category.entity.Category;
import com.sugarjar.module.transaction.entity.TransactionRecord;
import lombok.Data;

import java.time.LocalDateTime;

/** 一笔账，带上分类的名称、图标、颜色，前端不用再查分类。 */
@Data
public class TransactionView {

    private Long id;
    private String clientId;
    private String type;
    /** 分 */
    private Long amount;
    private Long categoryId;
    private String categoryNameZh;
    private String categoryNameEn;
    private String categoryIcon;
    private String categoryColor;
    /** 二级分类的上级 id，一级分类为空（统计按一级汇总时用） */
    private Long parentCategoryId;
    /** 二级分类的上级名称，一级分类为空 */
    private String parentCategoryNameZh;
    private String parentCategoryNameEn;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime occurredAt;
    private String note;
    private Long recorderId;
    private Long payerId;
    private String splitMode;
    private String source;

    public static TransactionView of(TransactionRecord r, Category category, Category parent) {
        TransactionView v = new TransactionView();
        v.setId(r.getId());
        v.setClientId(r.getClientId());
        v.setType(r.getType());
        v.setAmount(r.getAmount());
        v.setCategoryId(r.getCategoryId());
        if (category != null) {
            v.setCategoryNameZh(category.getNameZh());
            v.setCategoryNameEn(category.getNameEn());
            v.setCategoryIcon(category.getIcon());
            v.setCategoryColor(category.getColor());
            v.setParentCategoryId(category.getParentId());
        }
        if (parent != null) {
            v.setParentCategoryNameZh(parent.getNameZh());
            v.setParentCategoryNameEn(parent.getNameEn());
        }
        v.setOccurredAt(r.getOccurredAt());
        v.setNote(r.getNote());
        v.setRecorderId(r.getRecorderId());
        v.setPayerId(r.getPayerId());
        v.setSplitMode(r.getSplitMode());
        v.setSource(r.getSource());
        return v;
    }
}
