package com.sugarjar.module.transaction.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 账单明细的一页。
 *
 * <p>income / expense / count 是<b>所有符合筛选条件</b>的合计（不只是这一页）；
 * days 只含这一页的账目，但每天的 income / expense 是那一天符合条件的全部账目的小计，
 * 所以一天的账被分到两页时，两页给出的当天小计相同，前端合并即可。
 */
@Data
public class TransactionPage {

    private long income;
    private long expense;
    private long balance;
    /** 符合条件的总笔数 */
    private long count;
    private int page;
    private int size;
    private boolean hasMore;
    private List<DayGroup> days = new ArrayList<>();
}
