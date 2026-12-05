package com.sugarjar.module.stats.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 统计页的全部数据，一次返回，切换收支、下钻分类都不用再请求。金额单位：分。
 *
 * <ul>
 *   <li>current：本期合计；previous：上期合计，用来算环比。看的是还没过完的本月 / 今年时，
 *       previous 只取上期的同一段日子（比如 12 月 1–5 日对比 11 月 1–5 日），partial = true。</li>
 *   <li>avgExpense：月统计 = 日均支出，年统计 = 月均支出；只按已经过去的天数 / 月数平均。</li>
 *   <li>expenseCategories / incomeCategories：一级分类合计（含下钻用的二级分类），按金额倒序。</li>
 *   <li>trend：月统计按天，年统计按月，补齐没有账的日子。</li>
 * </ul>
 */
@Data
public class StatsSummary {

    /** MONTH / YEAR */
    private String unit;
    /** 2026-12 / 2026 */
    private String label;
    private PeriodTotals current;
    private PeriodTotals previous;
    /** 本期还没过完，previous 是「上期同期」 */
    private boolean partial;
    private long avgExpense;
    private List<CategoryStat> expenseCategories = new ArrayList<>();
    private List<CategoryStat> incomeCategories = new ArrayList<>();
    private List<TrendPoint> trend = new ArrayList<>();
}
