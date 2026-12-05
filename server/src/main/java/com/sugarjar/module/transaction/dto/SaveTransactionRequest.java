package com.sugarjar.module.transaction.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * 记一笔 / 改一笔。金额单位是「分」：前端把 25.80 元转成 2580 再传。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SaveTransactionRequest {

    /** 单笔上限 1 亿元 */
    public static final long MAX_AMOUNT = 100_000_000_00L;

    @NotBlank(message = "type 不能为空")
    @Pattern(regexp = "EXPENSE|INCOME", message = "type 只能是 EXPENSE 或 INCOME")
    private String type;

    @NotNull(message = "请输入金额")
    @Min(value = 1, message = "金额要大于 0")
    @Max(value = MAX_AMOUNT, message = "金额太大了")
    private Long amount;

    @NotNull(message = "请选择分类")
    private Long categoryId;

    /** 发生时间，格式 yyyy-MM-dd HH:mm:ss（按北京时间） */
    @NotNull(message = "请选择日期")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime occurredAt;

    @Size(max = 200, message = "备注最多 200 个字")
    private String note;

    /** 新增时可传：客户端生成的唯一 ID，同一个 clientId 重复提交只记一次。修改时忽略。 */
    @Size(max = 64, message = "clientId 最长 64 位")
    private String clientId;
}
