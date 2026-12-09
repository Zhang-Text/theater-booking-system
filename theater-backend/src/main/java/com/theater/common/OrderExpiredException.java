package com.theater.common;

/**
 * 订单已超时（支付时才发现过期的专用异常）
 * <p>
 * 为什么不直接用 BusinessException：
 * 支付接口发现订单过期时，需要「先把订单取消、座位释放掉，再返回失败」。
 * 普通异常会触发整笔事务回滚，取消动作就白做了（消息说已取消，数据库里还是待支付）。
 * <p>
 * 所以在 OrderService.pay 上声明 {@code noRollbackFor = OrderExpiredException.class}：
 * 抛这个异常时事务照常提交，取消动作落库；前端仍会收到失败提示。
 */
public class OrderExpiredException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public OrderExpiredException(String message) {
        super(Result.CONFLICT, message);
    }
}
