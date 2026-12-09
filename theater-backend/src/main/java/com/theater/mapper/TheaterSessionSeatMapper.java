package com.theater.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.theater.entity.TheaterSessionSeat;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 场次座位 Mapper —— 防超卖的第一层（条件更新 + 唯一索引）
 */
public interface TheaterSessionSeatMapper extends BaseMapper<TheaterSessionSeat> {

    /**
     * 锁定一个座位
     * <p>
     * 核心：WHERE id = ? AND status = 0
     * 多个用户同时抢同一个座位，MySQL 的行锁会让它们排队执行，
     * 只有第一个事务能把 status 从 0 改成 1，其余的影响行数都是 0。
     * 这就是「乐观锁 / 条件更新」，不需要先查再改。
     *
     * @return 1 抢座成功，0 已被别人抢走
     */
    @Update("UPDATE theater_session_seat " +
            "SET status = 1, order_id = #{orderId}, lock_expire_time = #{expireTime} " +
            "WHERE id = #{seatId} AND status = 0")
    int lockSeat(@Param("seatId") Long seatId,
                 @Param("orderId") Long orderId,
                 @Param("expireTime") LocalDateTime expireTime);

    /**
     * 支付成功：把该订单锁定的座位改为已售
     */
    @Update("UPDATE theater_session_seat SET status = 2, lock_expire_time = NULL " +
            "WHERE order_id = #{orderId} AND status = 1")
    int confirmSeatsByOrder(@Param("orderId") Long orderId);

    /**
     * 取消订单 / 超时释放 / 退票：把座位退回可售，并清空订单关联
     * <p>
     * 注意 status IN (1, 2)：
     * 1 是「待支付锁定」，2 是「已售」。退票退的是已支付订单，
     * 它的座位是 status = 2，如果只写 status = 1，退票就只改了订单状态、
     * 座位永远锁死在已售，余票也不会回补 —— 这是实际踩过的坑。
     */
    @Update("UPDATE theater_session_seat " +
            "SET status = 0, order_id = NULL, lock_expire_time = NULL " +
            "WHERE order_id = #{orderId} AND status IN (1, 2)")
    int releaseSeatsByOrder(@Param("orderId") Long orderId);

    /** 查出某订单实际锁定的座位（用于回滚 sold_seats 时确定数量） */
    @Select("SELECT * FROM theater_session_seat WHERE order_id = #{orderId} AND status = 1")
    List<TheaterSessionSeat> selectLockedByOrder(@Param("orderId") Long orderId);

    /** 查询某场次全部座位，按排、座排序，前端据此渲染座位图 */
    @Select("SELECT * FROM theater_session_seat WHERE session_id = #{sessionId} ORDER BY seat_row, seat_col")
    List<TheaterSessionSeat> selectBySessionId(@Param("sessionId") Long sessionId);

    /** 找出已经超时但还处于锁定状态的座位（定时任务用） */
    @Select("SELECT * FROM theater_session_seat " +
            "WHERE status = 1 AND lock_expire_time IS NOT NULL AND lock_expire_time < NOW()")
    List<TheaterSessionSeat> selectExpiredLockedSeats();

    /**
     * 批量生成座位
     * 一条 INSERT 插入整场座位（192 个）比循环 192 次 INSERT 快一个数量级
     */
    @org.apache.ibatis.annotations.Insert("<script>" +
            "INSERT INTO theater_session_seat(session_id, seat_row, seat_col, seat_label, status) VALUES " +
            "<foreach collection='list' item='s' separator=','>" +
            "(#{s.sessionId}, #{s.seatRow}, #{s.seatCol}, #{s.seatLabel}, 0)" +
            "</foreach>" +
            "</script>")
    int insertBatch(@Param("list") List<TheaterSessionSeat> list);

    /** 统计某场次已售出的座位数（status = 2） */
    @Select("SELECT COUNT(*) FROM theater_session_seat WHERE session_id = #{sessionId} AND status = 2")
    int countSold(@Param("sessionId") Long sessionId);

    /** 统计某场次不可动的座位数（锁定中 + 已售），换厅前必须为 0 */
    @Select("SELECT COUNT(*) FROM theater_session_seat WHERE session_id = #{sessionId} AND status <> 0")
    int countUnavailable(@Param("sessionId") Long sessionId);

    /** 删除某场次全部座位（删场次时连带清理） */
    @org.apache.ibatis.annotations.Delete("DELETE FROM theater_session_seat WHERE session_id = #{sessionId}")
    int deleteBySessionId(@Param("sessionId") Long sessionId);
}
