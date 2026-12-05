package com.sugarjar.module.admin;

import com.sugarjar.common.ApiResult;
import com.sugarjar.config.AiRecognitionProperties;
import com.sugarjar.module.ledger.mapper.LedgerMapper;
import com.sugarjar.module.user.mapper.AppUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** 管理接口统一在 /admin/** 下，只有 ADMIN 角色能访问（见 SecurityConfig）。 */
@Tag(name = "管理后台")
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AppUserMapper userMapper;
    private final LedgerMapper ledgerMapper;
    private final AiRecognitionProperties aiProps;

    @Operation(summary = "概览：用户数、账本数、当前识别模型")
    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userCount", userMapper.selectCount(null));
        data.put("ledgerCount", ledgerMapper.selectCount(null));
        data.put("recognitionPrimary", aiProps.getPrimary() == null ? null : aiProps.getPrimary().masked());
        data.put("recognitionFallback", aiProps.getFallback() == null ? null : aiProps.getFallback().masked());
        return ApiResult.ok(data);
    }
}
