package com.theater.task;

import com.theater.entity.TheaterOrder;
import com.theater.mapper.TheaterOrderMapper;
import com.theater.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 订单相关定时任务
 * <p>
 * 两个任务，各解决一个真实问题：
 * <p>
 * 1) 超时未支付自动取消
 *    用户下单后会锁定座位，如果一直不支付，座位就被一个人占死，
 *    其他观众买不到票，造成「虚假售罄」。
 * <p>
 * 2) 演出结束后标记「已完成」
 *    没有这个任务，订单会永远停在「已支付」，「已完成」标签页永远是空的。
 * <p>
 * 实现方式对比（面试可讲）：
 * 1) 定时任务轮询数据库 —— 本方案，简单可靠，缺点是实时性取决于扫描间隔
 * 2) Redis 过期键 + 监听 —— 实时性好，但依赖 Redis 可用性
 * 3) 延迟队列（RabbitMQ / RocketMQ）—— 生产推荐，精确到秒且不占数据库
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutTask {

    private final TheaterOrderMapper orderMapper;
    private final OrderService orderService;

    /**
     * 每 10 秒扫描一次超时未支付订单
     * <p>
     * 为什么不是 60 秒：用户点「支付」时如果订单刚好过期，
     * 最长要等 60 秒座位才会释放，期间该座位对其他人都是不可售的（假售罄）。
     * 10 秒足够轻量（走 idx_status_expire 索引），体验明显更好。
     * <p>
     * fixedDelay 表示「上一次执行结束后再等 10 秒」，避免任务堆积。
     */
    @Scheduled(fixedDelay = 10_000, initialDelay = 10_000)
    public void cancelTimeoutOrders() {
        List<TheaterOrder> timeoutOrders = orderMapper.selectTimeoutOrders();
        if (timeoutOrders.isEmpty()) {
            return;
        }
        int success = 0;
        for (TheaterOrder order : timeoutOrders) {
            try {
                success += orderService.cancelTimeoutOrder(order.getId());
            } catch (Exception e) {
                // 单条失败不影响其他订单，记录日志后继续
                log.error("自动取消订单失败 orderNo={}", order.getOrderNo(), e);
            }
        }
        log.info("超时订单扫描完成：待处理 {} 笔，实际取消 {} 笔", timeoutOrders.size(), success);
    }

    /**
     * 每 5 分钟把演出已结束的已支付订单标记为「已完成」
     * 频率不需要高：状态流转不及时对用户没有实质影响，只是列表标签的展示问题。
     */
    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void completeFinishedOrders() {
        try {
            int count = orderService.markCompleted();
            if (count > 0) {
                log.info("订单完成流转：{} 笔已支付订单标记为已完成", count);
            }
        } catch (Exception e) {
            log.error("订单完成流转失败", e);
        }
    }
}
