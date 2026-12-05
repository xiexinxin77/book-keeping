package com.sugarjar.module.ledger;

import com.sugarjar.common.ApiResult;
import com.sugarjar.module.ledger.dto.LedgerView;
import com.sugarjar.module.ledger.dto.SwitchLedgerRequest;
import com.sugarjar.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

@Tag(name = "账本")
@RestController
@RequestMapping("/api/ledgers")
@RequiredArgsConstructor
public class LedgerController {

    private final LedgerService ledgerService;

    @Operation(summary = "我的账本列表")
    @GetMapping
    public ApiResult<List<LedgerView>> mine() {
        return ApiResult.ok(ledgerService.listMine(SecurityUtils.currentUserId()));
    }

    @Operation(summary = "当前账本", description = "上次切换到的账本；没切换过或已不是成员时返回个人账本")
    @GetMapping("/current")
    public ApiResult<LedgerView> current() {
        return ApiResult.ok(ledgerService.current(SecurityUtils.currentUserId()));
    }

    @Operation(summary = "切换当前账本", description = "记在账号上，换设备登录后仍然打开这个账本")
    @PutMapping("/current")
    public ApiResult<LedgerView> switchTo(@Valid @RequestBody SwitchLedgerRequest req) {
        return ApiResult.ok(ledgerService.switchTo(SecurityUtils.currentUserId(), req.getLedgerId()));
    }

    @Operation(summary = "账本详情")
    @GetMapping("/{ledgerId}")
    public ApiResult<LedgerView> detail(@PathVariable Long ledgerId) {
        return ApiResult.ok(ledgerService.detail(ledgerId, SecurityUtils.currentUserId()));
    }
}
