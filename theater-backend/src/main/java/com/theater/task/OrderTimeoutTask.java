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
 * 订单超时处理定时任务
 * <p>
 * 为什么需要它：
 * 用户下单后会锁定座位，如果一直不支付，座位就被一个人占死，
 * 其他观众买不到票，造成「虚假售罄」。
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
     * 每 60 秒扫描一次超时未支付订单
     * fixedDelay 表示「上一次执行结束后再等 60 秒」，避免任务堆积
     */
    @Scheduled(fixedDelay = 60_000, initialDelay = 10_000)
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
}
