package com.sugarjar.module.ledger.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotNull;

/** 切换当前账本。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SwitchLedgerRequest {

    @NotNull(message = "ledgerId 不能为空")
    private Long ledgerId;
}
