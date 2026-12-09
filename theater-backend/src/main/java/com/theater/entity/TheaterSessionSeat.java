package com.theater.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 场次座位实体 —— 防超卖的核心表
 * <p>
 * status：0 可售、1 锁定（已下单待支付）、2 已售（已支付）
 * 抢座时执行条件更新：
 * UPDATE theater_session_seat SET status = 1, order_id = ?
 * WHERE id = ? AND status = 0
 * 影响行数为 1 才算抢到，为 0 说明已被别人抢先。
 */
@Data
@TableName("theater_session_seat")
public class TheaterSessionSeat {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    /** 排号 */
    private Integer seatRow;

    /** 座号 */
    private Integer seatCol;

    /** 座位显示名，如 3排5座 */
    private String seatLabel;

    /** 0可售 1锁定 2已售 */
    private Integer status;

    private Long orderId;

    /** 锁座过期时间，定时任务据此释放座位 */
    private LocalDateTime lockExpireTime;
}
