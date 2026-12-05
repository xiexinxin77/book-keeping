package com.sugarjar.module.transaction;

import com.sugarjar.common.ApiResult;
import com.sugarjar.module.transaction.dto.MonthTransactions;
import com.sugarjar.module.transaction.dto.SaveTransactionRequest;
import com.sugarjar.module.transaction.dto.TransactionPage;
import com.sugarjar.module.transaction.dto.TransactionQuery;
import com.sugarjar.module.transaction.dto.TransactionView;
import com.sugarjar.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

@Tag(name = "记账")
@RestController
@Validated
@RequestMapping("/api/ledgers/{ledgerId}/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final TransactionService transactionService;

    @Operation(summary = "按月查询流水", description = "month 格式 yyyy-MM，不传为本月；返回当月合计和按天分组（倒序）。金额单位：分")
    @GetMapping
    public ApiResult<MonthTransactions> month(
            @PathVariable Long ledgerId,
            @RequestParam(required = false)
            @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "month 格式应为 yyyy-MM") String month) {
        YearMonth ym = month == null ? YearMonth.now(ZONE) : YearMonth.parse(month);
        return ApiResult.ok(transactionService.month(ledgerId, SecurityUtils.currentUserId(), ym));
    }

    @Operation(summary = "账单明细（筛选、搜索、分页）",
            description = "month（yyyy-MM）优先，否则用 from/to（yyyy-MM-dd，含当天），都不传为本月；"
                    + "categoryId 传一级分类时包含其子分类；keyword 搜备注和商户；minAmount/maxAmount 单位是分。"
                    + "返回的合计、笔数、每天小计按全部符合条件的账目计算，days 只含这一页的账目")
    @GetMapping("/search")
    public ApiResult<TransactionPage> search(
            @PathVariable Long ledgerId,
            @RequestParam(required = false)
            @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "month 格式应为 yyyy-MM") String month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false)
            @Pattern(regexp = "EXPENSE|INCOME", message = "type 只能是 EXPENSE 或 INCOME") String type,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @Size(max = 50, message = "搜索词最多 50 个字") String keyword,
            @RequestParam(required = false) @Min(value = 0, message = "金额不能为负") Long minAmount,
            @RequestParam(required = false) @Min(value = 0, message = "金额不能为负") Long maxAmount,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "page 从 1 开始") int page,
            @RequestParam(defaultValue = "30") @Min(value = 1, message = "size 至少 1")
            @Max(value = 100, message = "size 最多 100") int size) {
        TransactionQuery q = new TransactionQuery();
        q.setMonth(month);
        q.setFrom(from);
        q.setTo(to);
        q.setType(type);
        q.setCategoryId(categoryId);
        q.setKeyword(keyword);
        q.setMinAmount(minAmount);
        q.setMaxAmount(maxAmount);
        q.setPage(page);
        q.setSize(size);
        return ApiResult.ok(transactionService.search(ledgerId, SecurityUtils.currentUserId(), q));
    }

    @Operation(summary = "记一笔", description = "amount 单位是分；occurredAt 格式 yyyy-MM-dd HH:mm:ss；同一 clientId 重复提交只记一次")
    @PostMapping
    public ApiResult<TransactionView> create(@PathVariable Long ledgerId,
                                             @Valid @RequestBody SaveTransactionRequest req) {
        return ApiResult.ok(transactionService.create(ledgerId, SecurityUtils.currentUserId(), req));
    }

    @Operation(summary = "一笔账的详情")
    @GetMapping("/{id}")
    public ApiResult<TransactionView> get(@PathVariable Long ledgerId, @PathVariable Long id) {
        return ApiResult.ok(transactionService.get(ledgerId, SecurityUtils.currentUserId(), id));
    }

    @Operation(summary = "改一笔")
    @PutMapping("/{id}")
    public ApiResult<TransactionView> update(@PathVariable Long ledgerId, @PathVariable Long id,
                                             @Valid @RequestBody SaveTransactionRequest req) {
        return ApiResult.ok(transactionService.update(ledgerId, SecurityUtils.currentUserId(), id, req));
    }

    @Operation(summary = "删一笔")
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long ledgerId, @PathVariable Long id) {
        transactionService.delete(ledgerId, SecurityUtils.currentUserId(), id);
        return ApiResult.ok();
    }
}
