package com.theater.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款记录
 * <p>
 * 为什么要单独建表，而不是只在订单上加个「已退款」状态？
 * <p>
 * 1. 状态只能说明「现在是什么」，说明不了「什么时候退的、退了多少钱、谁操作的、为什么退」。
 * 2. 真实场景里退款可能失败重试、部分退款、平台先垫付后结算，一笔订单对应多条流水。
 * 3. 财务对账要按退款单号查，订单状态用来对账是查不出来的。
 * <p>
 * 本例只做「整单全额退款 + 一次成功」，但表结构留了 refund_type / operator / reason，
 * 为后续做部分退款和退款失败重试留出空间。
 */
@Data
@TableName("theater_refund")
public class TheaterRefund {

    /** 1 用户自助退票 */
    public static final int TYPE_USER = 1;
    /** 2 管理员代退 */
    public static final int TYPE_ADMIN = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 退款单号，对账用，形如 RF202612091837120001 */
    private String refundNo;

    private Long orderId;
    private String orderNo;
    private Long userId;

    /** 退款金额（当前为整单全额，字段做成 DECIMAL 便于扩展部分退款） */
    private BigDecimal amount;

    /** 1用户自助 2管理员代退 */
    private Integer refundType;

    /** 用户填写的退票原因 */
    private String reason;

    /** 1退款成功（当前只有成功才落库，失败的直接抛异常回滚） */
    private Integer status;

    /** 操作人：用户自助记用户名，管理员代退记管理员用户名 */
    private String operator;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    // ---------------- 非数据库字段：后台列表展示用 ----------------

    /** 下单人用户名 */
    @TableField(exist = false)
    private String username;

    /** 下单人昵称 */
    @TableField(exist = false)
    private String nickname;

    /** 剧目名称（来自订单快照） */
    @TableField(exist = false)
    private String playTitle;

    /** 演出时间（来自订单快照） */
    @TableField(exist = false)
    private LocalDateTime sessionTime;
}
