package com.sugarjar.module.transaction.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 流水按天分组：当天小计 + 当天的账目（时间倒序）。 */
@Data
public class DayGroup {

    private LocalDate date;
    /** 当天收入合计（分） */
    private long income;
    /** 当天支出合计（分） */
    private long expense;
    private List<TransactionView> items = new ArrayList<>();
}
