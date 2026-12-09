package com.theater.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.theater.entity.TheaterOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单 Mapper
 */
public interface TheaterOrderMapper extends BaseMapper<TheaterOrder> {

    /**
     * 订单分页查询，关联下单人
     * userId 不为空时只查该用户的订单 —— 这就是「水平越权」防护的落地方式：
     * 普通用户查询时强制带上自己的 userId，不接受前端传别人的 id。
     */
    @Select("<script>" +
            "SELECT o.*, u.username AS username, u.nickname AS nickname " +
            "FROM theater_order o LEFT JOIN sys_user u ON u.id = o.user_id " +
            "<where>" +
            "  <if test='userId != null'> AND o.user_id = #{userId} </if>" +
            "  <if test='status != null'> AND o.status = #{status} </if>" +
            "  <if test='keyword != null and keyword != \"\"'> " +
            "    AND (o.order_no LIKE CONCAT('%', #{keyword}, '%') " +
            "         OR o.play_title LIKE CONCAT('%', #{keyword}, '%')) " +
            "  </if>" +
            "</where>" +
            "ORDER BY o.create_time DESC" +
            "</script>")
    IPage<TheaterOrder> selectOrderPage(IPage<TheaterOrder> page,
                                        @Param("userId") Long userId,
                                        @Param("status") Integer status,
                                        @Param("keyword") String keyword);

    /** 查出所有已超时未支付的订单号，供定时任务批量取消 */
    @Select("SELECT * FROM theater_order " +
            "WHERE status = 0 AND expire_time < NOW() LIMIT 200")
    List<TheaterOrder> selectTimeoutOrders();

    /** 统计今日销售额（只算已支付/已完成） */
    @Select("SELECT IFNULL(SUM(pay_amount), 0) FROM theater_order " +
            "WHERE status IN (1, 3) AND DATE(pay_time) = CURDATE()")
    java.math.BigDecimal sumTodayAmount();

    /** 统计今日订单数 */
    @Select("SELECT COUNT(*) FROM theater_order WHERE DATE(create_time) = CURDATE()")
    Integer countTodayOrders();

    /** 按剧目统计已支付订单销量 Top N */
    @Select("SELECT play_title AS playTitle, COUNT(*) AS quantity FROM theater_order " +
            "WHERE status IN (1, 3) GROUP BY play_title ORDER BY COUNT(*) DESC LIMIT 5")
    List<java.util.Map<String, Object>> selectTopPlays();

    /** 近 7 天每日销售额 */
    @Select("SELECT DATE_FORMAT(pay_time, '%Y-%m-%d') AS day, IFNULL(SUM(pay_amount), 0) AS amount " +
            "FROM theater_order WHERE status IN (1, 3) " +
            "AND pay_time >= DATE_SUB(CURDATE(), INTERVAL 6 DAY) " +
            "GROUP BY DATE_FORMAT(pay_time, '%Y-%m-%d') ORDER BY day")
    List<java.util.Map<String, Object>> selectWeekSales();

    /** 统计某场次在指定时间段内某个用户是否重复下单（简单风控用） */
    @Select("SELECT COUNT(*) FROM theater_order " +
            "WHERE user_id = #{userId} AND session_id = #{sessionId} " +
            "AND status = 0 AND create_time > #{after}")
    Integer countUserPendingOrder(@Param("userId") Long userId,
                                  @Param("sessionId") Long sessionId,
                                  @Param("after") LocalDateTime after);
}
