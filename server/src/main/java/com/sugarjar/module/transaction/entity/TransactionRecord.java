package com.sugarjar.module.transaction.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/** 一笔账。金额恒为正数（分），收支方向看 type。 */
@Data
@TableName("bk_transaction")
public class TransactionRecord {

    public static final String TYPE_EXPENSE = "EXPENSE";
    public static final String TYPE_INCOME = "INCOME";
    public static final String SPLIT_NONE = "NONE";
    public static final String SOURCE_MANUAL = "MANUAL";

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ledgerId;
    /** 客户端生成的唯一 ID，离线补传、网络重试时防重复 */
    private String clientId;
    private String type;
    /** 金额（分） */
    private Long amount;
    private Long categoryId;
    private LocalDateTime occurredAt;
    /** 清空备注时也要写进库（默认 updateById 会跳过 null 字段） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String note;
    private String merchant;
    /** 记账人 */
    private Long recorderId;
    /** 付款人；个人账本 = 记账人。情侣分摊（排期 I）时才会不同 */
    private Long payerId;
    /** NONE / TREAT / AA / RATIO，分摊功能做之前一律 NONE */
    private String splitMode;
    private Long accountId;
    /** MANUAL / SCREENSHOT / VOICE / AI / FILE */
    private String source;
    private Long importRecordId;
    @Version
    private Integer version;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
