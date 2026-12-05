package com.sugarjar.module.ledger.dto;

import com.sugarjar.module.ledger.entity.Ledger;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 我的账本列表项，带上我在这个账本里的角色。 */
@Data
@AllArgsConstructor
public class LedgerView {

    private Long id;
    private String name;
    private String type;
    private String currency;
    private String status;
    private String myRole;

    public static LedgerView of(Ledger l, String myRole) {
        return new LedgerView(l.getId(), l.getName(), l.getType(), l.getCurrency(), l.getStatus(), myRole);
    }
}
