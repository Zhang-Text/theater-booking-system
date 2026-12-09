package com.theater.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.theater.entity.TheaterOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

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

    /**
     * 把「已支付且演出已结束」的订单标记为已完成（状态 1 -> 3）
     * <p>
     * 用 JOIN theater_session 取 end_time，而不是拿 session_time 比较：
     * 开演那一刻只是开始，演完才算完成，否则一开演订单就变「已完成」，
     * 用户还没入场就看到已完成，观感很怪。
     */
    @Update("UPDATE theater_order o JOIN theater_session s ON s.id = o.session_id " +
            "SET o.status = 3 " +
            "WHERE o.status = 1 AND s.end_time < NOW()")
    int markCompletedOrders();

    /** 统计今日销售额（只算已支付/已完成） */
    @Select("SELECT IFNULL(SUM(pay_amount), 0) FROM theater_order " +
            "WHERE status IN (1, 3) AND DATE(pay_time) = CURDATE()")
    java.math.BigDecimal sumTodayAmount();

    /**
     * 累计销售额
     * <p>
     * 用 SQL 聚合而不是「查出全部已支付订单再在 Java 里累加」：
     * 后者在订单量上万时会把整表加载进内存，是典型的性能坑。
     */
    @Select("SELECT IFNULL(SUM(pay_amount), 0) FROM theater_order WHERE status IN (1, 3)")
    java.math.BigDecimal sumTotalAmount();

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

    /** 个人中心：某用户的累计购票数（只算已支付/已完成） */
    @Select("SELECT COUNT(*) FROM theater_order WHERE user_id = #{userId} AND status IN (1, 3)")
    Long countPaidByUser(@Param("userId") Long userId);

    /** 个人中心：某用户的累计消费金额（只算已支付/已完成） */
    @Select("SELECT IFNULL(SUM(pay_amount), 0) FROM theater_order " +
            "WHERE user_id = #{userId} AND status IN (1, 3)")
    java.math.BigDecimal sumPaidAmountByUser(@Param("userId") Long userId);

    /** 统计某场次在指定时间段内某个用户是否重复下单（简单风控用） */
    @Select("SELECT COUNT(*) FROM theater_order " +
            "WHERE user_id = #{userId} AND session_id = #{sessionId} " +
            "AND status = 0 AND create_time > #{after}")
    Integer countUserPendingOrder(@Param("userId") Long userId,
                                  @Param("sessionId") Long sessionId,
                                  @Param("after") LocalDateTime after);
}
