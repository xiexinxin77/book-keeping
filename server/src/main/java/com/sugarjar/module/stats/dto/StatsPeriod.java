package com.sugarjar.module.stats.dto;

import lombok.Getter;

import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;

/** 统计周期：某个月或某一年。start 含，end 不含。 */
@Getter
public final class StatsPeriod {

    public static final String MONTH = "MONTH";
    public static final String YEAR = "YEAR";

    private final String unit;
    /** 2026-12 或 2026 */
    private final String label;
    private final LocalDate start;
    private final LocalDate end;

    private StatsPeriod(String unit, String label, LocalDate start, LocalDate end) {
        this.unit = unit;
        this.label = label;
        this.start = start;
        this.end = end;
    }

    public static StatsPeriod month(YearMonth m) {
        return new StatsPeriod(MONTH, m.toString(), m.atDay(1), m.plusMonths(1).atDay(1));
    }

    public static StatsPeriod year(int y) {
        return new StatsPeriod(YEAR, String.valueOf(y), Year.of(y).atDay(1), Year.of(y + 1).atDay(1));
    }

    public boolean isYearly() {
        return YEAR.equals(unit);
    }

    /** 上一个周期（上个月 / 去年） */
    public StatsPeriod previous() {
        return isYearly() ? year(start.getYear() - 1) : month(YearMonth.from(start).minusMonths(1));
    }

    /** 把日期往前挪一个周期（一个月 / 一年），用来算「上期同期」 */
    public LocalDate shiftBack(LocalDate d) {
        return isYearly() ? d.minusYears(1) : d.minusMonths(1);
    }
}
