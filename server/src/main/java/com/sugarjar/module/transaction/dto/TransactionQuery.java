package com.sugarjar.module.transaction.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 账单明细的筛选条件（都可以不传）。
 *
 * <p>日期：传 month 时按整月查；否则用 from / to（含当天）；都不传就是本月。
 */
@Data
public class TransactionQuery {

    /** yyyy-MM */
    private String month;
    /** 开始日期（含），yyyy-MM-dd */
    private LocalDate from;
    /** 结束日期（含），yyyy-MM-dd */
    private LocalDate to;
    /** EXPENSE / INCOME，不传为全部 */
    private String type;
    /** 分类；传一级分类时包含它下面的二级分类 */
    private Long categoryId;
    /** 搜备注和商户，不区分大小写 */
    private String keyword;
    /** 金额下限（分，含） */
    private Long minAmount;
    /** 金额上限（分，含） */
    private Long maxAmount;
    /** 第几页，从 1 开始 */
    private int page = 1;
    /** 每页条数，1–100 */
    private int size = 30;
}
