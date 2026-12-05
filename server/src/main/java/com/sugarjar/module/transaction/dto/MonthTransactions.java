package com.sugarjar.module.transaction.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 某个月的流水：当月合计 + 按天分组（日期倒序）。 */
@Data
public class MonthTransactions {

    /** yyyy-MM */
    private String month;
    /** 当月收入合计（分） */
    private long income;
    /** 当月支出合计（分） */
    private long expense;
    /** 结余 = 收入 − 支出（分），可能为负 */
    private long balance;
    private int count;
    private List<DayGroup> days = new ArrayList<>();
}
