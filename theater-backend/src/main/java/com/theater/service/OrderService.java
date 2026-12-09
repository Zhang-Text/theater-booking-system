package com.theater.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.theater.common.BusinessException;
import com.theater.common.OrderExpiredException;
import com.theater.common.PageResult;
import com.theater.dto.OrderCreateDTO;
import com.theater.entity.*;
import com.theater.mapper.*;
import com.theater.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 订单服务 —— 系统的核心
 * <p>
 * 下单流程一共做了三层防护，任何一层单独拿出来都不够：
 * <p>
 * 第一层：场次余票的条件更新（UPDATE ... WHERE sold_seats + n <= total_seats）
 *         把「判断」和「扣减」合成一条原子 SQL，防止总量超卖。
 * 第二层：座位行的条件更新（UPDATE ... WHERE id = ? AND status = 0）
 *         保证同一个座位只会被一个事务锁定，防止重座。
 * 第三层：数据库唯一索引 uk_session_seat(session_id, seat_row, seat_col)
 *         即便前两层因为代码 bug 失效，索引也会拒绝重复数据。
 * <p>
 * 另外：所有涉及「谁的订单」的操作，userId 一律从 JWT 解析（LoginUser），
 * 绝不接收前端传的 userId —— 这是防水平越权的根本。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final TheaterOrderMapper orderMapper;
    private final TheaterSessionMapper sessionMapper;
    private final TheaterSessionSeatMapper seatMapper;
    private final TheaterPlayMapper playMapper;
    private final TheaterHallMapper hallMapper;
    private final TheaterRefundMapper refundMapper;

    @Value("${theater.order.pay-timeout-seconds:900}")
    private Long payTimeoutSeconds;

    /**
     * 用户自助退票截止时间：开演前多少分钟停止自助退票
     * <p>
     * 真实剧院都这么限制 —— 临近开演的座位已经卖不出去了，
     * 放开退等于让剧院白亏一张票。想退只能看管理员是否同意代退。
     */
    @Value("${theater.order.refund-cutoff-minutes:120}")
    private Long refundCutoffMinutes;

    private static final int MAX_TICKETS_PER_ORDER = 6;

    // =================================================================
    //  一、下单
    // =================================================================
    @Transactional(rollbackFor = Exception.class)
    public TheaterOrder create(OrderCreateDTO dto, Long userId) {
        // ---------- 1. 校验场次 ----------
        TheaterSession session = sessionMapper.selectById(dto.getSessionId());
        if (session == null) {
            throw new BusinessException("场次不存在");
        }
        if (session.getStatus() == null || session.getStatus() != 1) {
            throw new BusinessException("该场次已停止售票");
        }
        if (session.getStartTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException("该场次已开演，无法购票");
        }
        // 场次还在售 ≠ 能买：剧目可能已经下架。
        // 只校验场次状态的话，直接拿旧的场次链接照样能下单，下架就形同虚设。
        TheaterPlay sellingPlay = playMapper.selectById(session.getPlayId());
        if (sellingPlay == null || sellingPlay.getStatus() == null || sellingPlay.getStatus() != 1) {
            throw new BusinessException("该剧目已下架，暂不可购票");
        }

        // ---------- 2. 座位去重与数量校验 ----------
        List<Long> seatIds = new ArrayList<>(dto.getSeatIds());
        seatIds = new ArrayList<>(new java.util.LinkedHashSet<>(seatIds));
        if (seatIds.isEmpty()) {
            throw new BusinessException("请至少选择一个座位");
        }
        if (seatIds.size() > MAX_TICKETS_PER_ORDER) {
            throw new BusinessException("单笔订单最多购买 " + MAX_TICKETS_PER_ORDER + " 张票");
        }

        // ---------- 3. 查出座位并校验归属 ----------
        List<TheaterSessionSeat> seats = seatMapper.selectBatchIds(seatIds);
        if (seats.size() != seatIds.size()) {
            throw new BusinessException("座位信息不存在，请刷新后重试");
        }
        for (TheaterSessionSeat seat : seats) {
            // 关键校验：座位必须属于本次下单的场次
            // 不然用户可以拿别的场次的低价座位 ID 来下这场的单
            if (!seat.getSessionId().equals(dto.getSessionId())) {
                throw new BusinessException("座位与场次不匹配");
            }
            if (seat.getStatus() != 0) {
                throw BusinessException.conflict("座位「" + seat.getSeatLabel() + "」已被他人选购，请重新选座");
            }
        }
        // 按排、座排序，保证座位标签和订单展示顺序稳定
        seats.sort(Comparator.comparing(TheaterSessionSeat::getSeatRow)
                .thenComparing(TheaterSessionSeat::getSeatCol));

        // ---------- 4. 第一层防护：扣减余票（原子条件更新）----------
        int affected = sessionMapper.increaseSoldSeats(session.getId(), seats.size());
        if (affected == 0) {
            throw BusinessException.conflict("该场次余票不足，请选择其他场次");
        }

        // ---------- 5. 组装订单快照 ----------
        TheaterPlay play = sellingPlay;
        TheaterHall hall = hallMapper.selectById(session.getHallId());
        StringBuilder labels = new StringBuilder();
        for (int i = 0; i < seats.size(); i++) {
            if (i > 0) {
                labels.append(",");
            }
            labels.append(seats.get(i).getSeatLabel());
        }

        BigDecimal unitPrice = session.getPrice();
        int quantity = seats.size();
        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity));

        LocalDateTime now = LocalDateTime.now();
        TheaterOrder order = new TheaterOrder();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setSessionId(session.getId());
        // 快照：下单瞬间抄一份，之后剧目改名改价都与本订单无关
        order.setPlayTitle(play == null ? "未知剧目" : play.getTitle());
        order.setHallName(hall == null ? "未知厅" : hall.getHallName());
        order.setSessionTime(session.getStartTime());
        order.setSeatLabels(labels.toString());
        order.setUnitPrice(unitPrice);
        order.setQuantity(quantity);
        order.setTotalAmount(total);
        order.setPayAmount(BigDecimal.ZERO);
        order.setStatus(TheaterOrder.STATUS_UNPAID);
        order.setCreateTime(now);
        order.setExpireTime(now.plusSeconds(payTimeoutSeconds));
        orderMapper.insert(order);

        // ---------- 6. 第二层防护：逐个锁座 ----------
        for (TheaterSessionSeat seat : seats) {
            int locked = seatMapper.lockSeat(seat.getId(), order.getId(), order.getExpireTime());
            if (locked == 0) {
                // 抛异常触发整个事务回滚：
                // 已扣的余票、已插入的订单、已锁的其他座位全部撤销
                throw BusinessException.conflict("座位「" + seat.getSeatLabel() + "」刚被他人抢走，请重新选座");
            }
        }

        log.info("下单成功 orderNo={} userId={} sessionId={} seats={}",
                order.getOrderNo(), userId, session.getId(), labels);
        return order;
    }

    // =================================================================
    //  二、支付（模拟支付）
    // =================================================================

    /**
     * 支付
     * <p>
     * 这里有两个容易出错的点：
     * 1) 订单已超时：要「先取消并释放座位，再返回失败」。如果直接抛普通异常，
     *    事务回滚会把取消动作一起 undo，用户看到「已超时取消」但库里还是待支付。
     *    所以抛 OrderExpiredException 并声明 noRollbackFor，让取消动作正常提交。
     * 2) 用户连点两次支付：不能只查状态再更新，必须用「带状态条件的更新」抢占，
     *    影响行数为 0 说明已被别的请求改过状态。
     */
    @Transactional(rollbackFor = Exception.class, noRollbackFor = OrderExpiredException.class)
    public TheaterOrder pay(Long orderId, Long userId) {
        TheaterOrder order = getOwnOrder(orderId, userId);

        if (order.getStatus() != TheaterOrder.STATUS_UNPAID) {
            throw BusinessException.conflict("当前订单状态不可支付，请刷新后重试");
        }
        if (order.getExpireTime() != null && order.getExpireTime().isBefore(LocalDateTime.now())) {
            // 先真正取消（释放座位、回补余票），再抛不触发回滚的异常
            closeOrder(order, TheaterOrder.STATUS_UNPAID, "超时未支付");
            throw new OrderExpiredException("订单已超时取消，座位已释放，请重新下单");
        }

        // 状态抢占：只有仍然处于「待支付」的订单才能被置为已支付
        TheaterOrder update = new TheaterOrder();
        update.setId(orderId);
        update.setStatus(TheaterOrder.STATUS_PAID);
        update.setPayAmount(order.getTotalAmount());
        update.setPayTime(LocalDateTime.now());
        int changed = orderMapper.update(update, Wrappers.<TheaterOrder>lambdaUpdate()
                .eq(TheaterOrder::getId, orderId)
                .eq(TheaterOrder::getStatus, TheaterOrder.STATUS_UNPAID));
        if (changed == 0) {
            throw BusinessException.conflict("订单状态已变化，请刷新后重试");
        }

        // 座位：锁定 -> 已售。数量对不上说明座位已被超时任务释放，回滚整笔支付
        int confirmed = seatMapper.confirmSeatsByOrder(orderId);
        if (confirmed == 0) {
            throw BusinessException.conflict("订单座位已失效，请重新下单");
        }

        order.setStatus(TheaterOrder.STATUS_PAID);
        order.setPayAmount(update.getPayAmount());
        order.setPayTime(update.getPayTime());
        log.info("支付成功 orderNo={} amount={}", order.getOrderNo(), order.getTotalAmount());
        return order;
    }

    // =================================================================
    //  三、取消 / 退票
    // =================================================================

    /** 用户取消自己的待支付订单 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long orderId, Long userId) {
        TheaterOrder order = getOwnOrder(orderId, userId);
        if (order.getStatus() != TheaterOrder.STATUS_UNPAID) {
            throw BusinessException.conflict("仅待支付订单可以取消，请刷新后重试");
        }
        if (!closeOrder(order, TheaterOrder.STATUS_UNPAID, "用户主动取消")) {
            throw BusinessException.conflict("订单状态已变化，请刷新后重试");
        }
    }

    /**
     * 用户自助退票
     * <p>
     * 比管理员退票多两道限制：
     * 1. 只能退自己的订单（水平越权防护，userId 来自 JWT）
     * 2. 必须在开演前 N 分钟（默认 120 分钟）申请，临近开演需要联系客服
     */
    @Transactional(rollbackFor = Exception.class)
    public void refundByUser(Long orderId, Long userId, String reason) {
        TheaterOrder order = getOwnOrder(orderId, userId);
        if (order.getSessionTime() != null) {
            LocalDateTime deadline = LocalDateTime.now().plusMinutes(refundCutoffMinutes);
            if (order.getSessionTime().isBefore(deadline)) {
                throw new BusinessException("距开演不足 " + refundCutoffMinutes
                        + " 分钟，无法自助退票，请联系客服处理");
            }
        }
        String operator = LoginUser.currentUsername();
        doRefund(order, TheaterRefund.TYPE_USER, reason, operator);
    }

    /**
     * 管理员代客户退票
     * <p>
     * 不限制「开演前 N 分钟」—— 现场突发情况（演员生病、观众临时有事）需要管理员兜底。
     * 但演出已经开始的仍然拒绝，票已经消费掉了。
     */
    @Transactional(rollbackFor = Exception.class)
    public void refundByAdmin(Long orderId, String reason) {
        TheaterOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        String operator = LoginUser.currentUsername();
        doRefund(order, TheaterRefund.TYPE_ADMIN, reason, "管理员 " + (operator == null ? "" : operator));
    }

    /**
     * 退票的统一实现：校验 → 关闭订单（释放座位、回补余票）→ 写退款流水
     * <p>
     * 三步在同一个事务里，任何一步失败都整体回滚，
     * 不会出现「座位已经放出去了但没记退款」这种对不上账的中间状态。
     */
    private void doRefund(TheaterOrder order, int refundType, String reason, String operator) {
        if (order.getStatus() != TheaterOrder.STATUS_PAID) {
            if (order.getStatus() == TheaterOrder.STATUS_FINISHED) {
                throw BusinessException.conflict("演出已结束，订单已归档，无法退票");
            }
            throw BusinessException.conflict("仅已支付订单可以退票，请刷新后重试");
        }
        if (order.getSessionTime() != null && order.getSessionTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException("演出已开始，无法退票");
        }
        // 唯一索引 uk_order_id 是最终兜底，这里先查一次给出友好提示，
        // 避免并发重复提交时把 DuplicateKeyException 抛到用户脸上
        if (refundMapper.selectByOrderId(order.getId()) != null) {
            throw BusinessException.conflict("该订单已退款，请勿重复申请");
        }

        if (!closeOrder(order, TheaterOrder.STATUS_PAID, "退票退款")) {
            throw BusinessException.conflict("订单状态已变化，请刷新后重试");
        }

        TheaterRefund refund = new TheaterRefund();
        refund.setRefundNo(generateRefundNo());
        refund.setOrderId(order.getId());
        refund.setOrderNo(order.getOrderNo());
        refund.setUserId(order.getUserId());
        // 实付金额可能为 0（历史脏数据/全额优惠），退款金额以实付为准，不用 total_amount
        refund.setAmount(order.getPayAmount() == null ? order.getTotalAmount() : order.getPayAmount());
        refund.setRefundType(refundType);
        refund.setReason(truncate(reason, 200));
        refund.setStatus(1);
        refund.setOperator(truncate(operator, 50));
        refundMapper.insert(refund);

        log.info("退票成功 orderNo={} 金额={} 类型={} 操作人={}",
                order.getOrderNo(), refund.getAmount(), refundType, operator);
    }

    /** 退款记录分页（后台） */
    public PageResult<TheaterRefund> refundPage(String keyword, Integer refundType, int pageNum, int pageSize) {
        Page<TheaterRefund> page = new Page<>(pageNum, pageSize);
        return PageResult.of(refundMapper.selectRefundPage(page, keyword, refundType));
    }

    /**
     * 关闭订单的统一实现（取消 / 退票 / 超时）
     * <p>
     * 必须「先按期望状态条件更新，再动座位」：
     * 只有把 status 从 expectedStatus 改成「已取消」成功的那一个线程，
     * 才有资格释放座位、回补余票。这样即使「支付」和「超时取消」同时发生，
     * 也只会有一方生效，不会出现已付款订单被定时任务退款、或座位被重复回补。
     *
     * @param expectedStatus 期望的原状态（待支付 0 / 已支付 1）
     * @return true 本次调用真正完成了关闭；false 说明状态已被其他请求改变
     */
    private boolean closeOrder(TheaterOrder order, int expectedStatus, String reason) {
        TheaterOrder update = new TheaterOrder();
        update.setId(order.getId());
        update.setStatus(TheaterOrder.STATUS_CANCELLED);
        update.setCancelTime(LocalDateTime.now());
        int changed = orderMapper.update(update, Wrappers.<TheaterOrder>lambdaUpdate()
                .eq(TheaterOrder::getId, order.getId())
                .eq(TheaterOrder::getStatus, expectedStatus));
        if (changed == 0) {
            return false;
        }
        // 释放座位拿到真实数量，用它回补余票，比用 order.quantity 更准确
        int released = seatMapper.releaseSeatsByOrder(order.getId());
        if (released > 0) {
            sessionMapper.decreaseSoldSeats(order.getSessionId(), released);
        }
        log.info("订单已关闭 orderNo={} 释放座位={} 原因={}", order.getOrderNo(), released, reason);
        return true;
    }

    /**
     * 定时任务调用：取消所有超时未支付的订单
     * 独立事务，单条失败不影响其他订单
     */
    @Transactional(rollbackFor = Exception.class)
    public int cancelTimeoutOrder(Long orderId) {
        TheaterOrder order = orderMapper.selectById(orderId);
        if (order == null || order.getStatus() != TheaterOrder.STATUS_UNPAID) {
            return 0;
        }
        return closeOrder(order, TheaterOrder.STATUS_UNPAID, "超时未支付") ? 1 : 0;
    }

    /**
     * 定时任务调用：把演出已结束的已支付订单标记为「已完成」
     * <p>
     * 没有这一步的话，订单会一直停留在「已支付」，
     * 前台「已完成」标签页就永远是空的。
     *
     * @return 本次标记完成的数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int markCompleted() {
        return orderMapper.markCompletedOrders();
    }

    // =================================================================
    //  四、查询
    // =================================================================

    /** 我的订单：userId 强制从登录态取，前端无法通过改参数看别人的订单 */
    public PageResult<TheaterOrder> myOrders(Long userId, Integer status, int pageNum, int pageSize) {
        Page<TheaterOrder> page = new Page<>(pageNum, pageSize);
        IPage<TheaterOrder> result = orderMapper.selectOrderPage(page, userId, status, null);
        return PageResult.of(result);
    }

    /** 后台订单列表：可查全部用户 */
    public PageResult<TheaterOrder> adminOrders(Integer status, String keyword, int pageNum, int pageSize) {
        Page<TheaterOrder> page = new Page<>(pageNum, pageSize);
        IPage<TheaterOrder> result = orderMapper.selectOrderPage(page, null, status, keyword);
        return PageResult.of(result);
    }

    /**
     * 订单详情
     * <p>
     * 水平越权的经典场景就在这个接口：用户 A 把 URL 里的 id 改成 B 的订单号。
     * 所以这里必须校验「订单归属」，不能只靠 RBAC —— A 确实有「查看订单」的权限，
     * RBAC 挡不住他查看别人的数据。
     */
    public TheaterOrder detail(Long orderId, boolean admin) {
        TheaterOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        if (!admin) {
            Long currentUserId = LoginUser.currentUserId();
            if (!order.getUserId().equals(currentUserId)) {
                throw BusinessException.forbidden("无权查看该订单");
            }
        }
        // 详情里带上退款记录：已退款的订单前端要显示退款时间、金额、单号
        order.setRefund(refundMapper.selectByOrderId(orderId));
        return order;
    }

    /** 取「属于当前用户」的订单，不满足直接 403 */
    private TheaterOrder getOwnOrder(Long orderId, Long userId) {
        TheaterOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw BusinessException.forbidden("无权操作该订单");
        }
        return order;
    }

    // =================================================================
    //  五、工具
    // =================================================================

    /**
     * 订单号：TH + 毫秒时间戳(17) + 4 位进程内自增序号
     * <p>
     * 为什么不用「秒级时间 + 4 位随机数」：
     * 那样同一秒内的订单只有 9000 个随机空间，并发下单时撞号（唯一索引报错）是迟早的事。
     * 换成毫秒 + 原子自增，同一 JVM 内严格不重复；多实例部署时再由
     * GlobalExceptionHandler 捕获 DuplicateKeyException 兜底。
     * 总长度 23 位，符合 order_no VARCHAR(32)。
     */
    private static final AtomicInteger ORDER_SEQ =
            new AtomicInteger(ThreadLocalRandom.current().nextInt(10000));

    private String generateOrderNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));
        int seq = Math.floorMod(ORDER_SEQ.getAndIncrement(), 10000);
        return "TH" + time + String.format("%04d", seq);
    }

    /** 退款单号：RF + 毫秒时间戳 + 4 位序号，与订单号同一套规则，财务对账时列宽一致 */
    private String generateRefundNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));
        int seq = Math.floorMod(ORDER_SEQ.getAndIncrement(), 10000);
        return "RF" + time + String.format("%04d", seq);
    }

    /** 截断超长文本，避免超 VARCHAR 长度导致插入失败 */
    private String truncate(String text, int maxLength) {
        if (text == null) {
            return null;
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    /** 统计待支付订单数（前端提示「您有 X 笔订单待支付」） */
    public Long countUnpaid(Long userId) {
        return orderMapper.selectCount(Wrappers.<TheaterOrder>lambdaQuery()
                .eq(TheaterOrder::getUserId, userId)
                .eq(TheaterOrder::getStatus, TheaterOrder.STATUS_UNPAID)
                .gt(TheaterOrder::getExpireTime, LocalDateTime.now()));
    }
}
