package com.sugarjar.module.ledger.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("bk_ledger_member")
public class LedgerMember {

    /** 创建人；情侣账本两人都是 ADMIN，权限对等 */
    public static final String ROLE_OWNER = "OWNER";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MEMBER = "MEMBER";
    public static final String ROLE_VIEWER = "VIEWER";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_LEFT = "LEFT";

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ledgerId;
    private Long userId;
    private String role;
    private String nickname;
    /** 按比例分摊时的默认份额（百分比 0-100） */
    private Integer defaultShareRatio;
    private String status;
    private LocalDateTime joinedAt;
    private LocalDateTime leftAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
