package com.sugarjar.module.stats.dto;

import lombok.Data;

/** 趋势图的一个点：月统计按天（key = yyyy-MM-dd），年统计按月（key = yyyy-MM）。没有账的日子也有点，金额为 0。 */
@Data
public class TrendPoint {

    private String key;
    private long income;
    private long expense;

    public TrendPoint() {
    }

    public TrendPoint(String key) {
        this.key = key;
    }
}
