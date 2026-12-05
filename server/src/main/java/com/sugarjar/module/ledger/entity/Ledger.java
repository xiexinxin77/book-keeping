package com.sugarjar.module.ledger.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 账本。个人、情侣、家庭账本同一张表，用 type 区分。 */
@Data
@TableName("bk_ledger")
public class Ledger {

    public static final String TYPE_PERSONAL = "PERSONAL";
    public static final String TYPE_COUPLE = "COUPLE";
    public static final String TYPE_FAMILY = "FAMILY";
    public static final String STATUS_ACTIVE = "ACTIVE";
    /** 情侣解绑后账本只读保留 */
    public static final String STATUS_ARCHIVED = "ARCHIVED";

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String type;
    private Long ownerId;
    private String avatarUrl;
    private String currency;
    private Boolean settlementEnabled;
    /** 情侣账本默认分摊方式：TREAT / AA / RATIO */
    private String defaultSplitMode;
    private String status;
    private LocalDateTime archivedAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
