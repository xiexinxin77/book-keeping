package com.sugarjar.module.stats;

import com.sugarjar.common.ApiResult;
import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.module.stats.dto.StatsPeriod;
import com.sugarjar.module.stats.dto.StatsSummary;
import com.sugarjar.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Pattern;
import java.time.YearMonth;
import java.time.ZoneId;

@Tag(name = "统计")
@RestController
@Validated
@RequestMapping("/api/ledgers/{ledgerId}/stats")
@RequiredArgsConstructor
public class StatsController {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final StatsService statsService;

    @Operation(summary = "按月或按年统计",
            description = "传 month（yyyy-MM）按月统计，传 year（yyyy）按年统计，都不传为本月，不能同时传。"
                    + "一次返回本期合计、上期对比（本期没过完时取上期同期）、日均 / 月均支出、"
                    + "支出和收入的分类占比（一级分类含二级分类明细）、趋势（按天 / 按月）。金额单位：分")
    @GetMapping
    public ApiResult<StatsSummary> summary(
            @PathVariable Long ledgerId,
            @RequestParam(required = false)
            @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "month 格式应为 yyyy-MM") String month,
            @RequestParam(required = false)
            @Min(value = 2000, message = "year 不正确") @Max(value = 2099, message = "year 不正确") Integer year) {
        if (month != null && year != null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "month 和 year 只能传一个");
        }
        StatsPeriod period = year != null
                ? StatsPeriod.year(year)
                : StatsPeriod.month(month != null ? YearMonth.parse(month) : YearMonth.now(ZONE));
        return ApiResult.ok(statsService.summary(ledgerId, SecurityUtils.currentUserId(), period));
    }
}
