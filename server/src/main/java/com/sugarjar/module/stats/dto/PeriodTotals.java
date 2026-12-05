package com.sugarjar.module.stats.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;

/** 一段时间的收支合计（分）。from / to 都含当天。 */
@Data
public class PeriodTotals {

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate from;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate to;
    private long income;
    private long expense;
    private long balance;
    private long count;
}
