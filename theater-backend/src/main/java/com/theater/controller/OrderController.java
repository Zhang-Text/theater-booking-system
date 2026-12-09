package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.annotation.RequirePermission;
import com.theater.common.PageResult;
import com.theater.common.Result;
import com.theater.dto.OrderCreateDTO;
import com.theater.dto.RefundApplyDTO;
import com.theater.entity.TheaterOrder;
import com.theater.entity.TheaterRefund;
import com.theater.security.LoginUser;
import com.theater.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 订单接口
 * <p>
 * RESTful 语义说明：
 * POST   /orders            创建订单（购票）
 * GET    /orders/my         我的订单列表
 * GET    /orders/{id}       订单详情
 * POST   /orders/{id}/pay   支付（状态流转，用子资源动作表达）
 * DELETE /orders/{id}       取消订单（取消即作废这一资源）
 * <p>
 * 注意：所有接口都不接收 userId 参数，一律从 JWT 解析。
 * 这是防水平越权的第一道闸门 —— 前端根本没机会传别人的 id。
 */
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@Tag(name = "订单与退票", description = "选座下单、支付、取消、用户自助退票、后台退款记录")
public class OrderController {

    private final OrderService orderService;

    /** 选座下单 */
    @PostMapping
    public Result<TheaterOrder> create(@RequestBody @Valid OrderCreateDTO dto) {
        TheaterOrder order = orderService.create(dto, LoginUser.currentUserId());
        return Result.success("下单成功，请在 15 分钟内完成支付", order);
    }

    /** 我的订单 */
    @GetMapping("/my")
    public Result<PageResult<TheaterOrder>> myOrders(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize,
                                                     @RequestParam(required = false) Integer status) {
        return Result.success(orderService.myOrders(LoginUser.currentUserId(), status, pageNum, pageSize));
    }

    /** 待支付订单数量 */
    @GetMapping("/unpaid/count")
    public Result<Long> unpaidCount() {
        return Result.success(orderService.countUnpaid(LoginUser.currentUserId()));
    }

    /** 订单详情（内部会校验归属） */
    @GetMapping("/{id}")
    public Result<TheaterOrder> detail(@PathVariable Long id) {
        // 「后台视角」按权限判断，而不是只认超级管理员：
        // 否则普通管理员（有 order:list）点开任意订单详情都会被 403 挡住
        LoginUser current = LoginUser.get();
        boolean admin = current != null && current.hasPermission("order:list");
        return Result.success(orderService.detail(id, admin));
    }

    /** 支付（模拟支付，直接置为已支付） */
    @PostMapping("/{id}/pay")
    public Result<TheaterOrder> pay(@PathVariable Long id) {
        return Result.success("支付成功", orderService.pay(id, LoginUser.currentUserId()));
    }

    /** 取消待支付订单 */
    @DeleteMapping("/{id}")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id, LoginUser.currentUserId());
        return Result.success("订单已取消，座位已释放", null);
    }

    /**
     * 用户自助退票
     * <p>
     * 与后台退票的区别：这里限「开演前 2 小时」且只能退自己的订单。
     * userId 从 JWT 取，路径里只有订单号，前端改不了别人的订单。
     */
    @PostMapping("/{id}/refund")
    public Result<Void> refundByUser(@PathVariable Long id,
                                     @RequestBody(required = false) @Valid RefundApplyDTO dto) {
        orderService.refundByUser(id, LoginUser.currentUserId(), dto == null ? null : dto.getReason());
        return Result.success("退票成功，票款将在 1-3 个工作日原路退回", null);
    }

    // ---------------- 后台 ----------------

    /** 后台订单列表（全部用户） */
    @GetMapping("/admin/list")
    @RequirePermission("order:list")
    public Result<PageResult<TheaterOrder>> adminList(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      @RequestParam(required = false) Integer status,
                                                      @RequestParam(required = false) String keyword) {
        return Result.success(orderService.adminOrders(status, keyword, pageNum, pageSize));
    }

    /** 后台退款记录列表 */
    @GetMapping("/admin/refunds")
    @RequirePermission("order:list")
    public Result<PageResult<TheaterRefund>> refundList(@RequestParam(defaultValue = "1") int pageNum,
                                                        @RequestParam(defaultValue = "10") int pageSize,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) Integer refundType) {
        return Result.success(orderService.refundPage(keyword, refundType, pageNum, pageSize));
    }

    /** 管理员代客户退票 */
    @PostMapping("/admin/{id}/refund")
    @RequirePermission("order:refund")
    public Result<Void> refund(@PathVariable Long id,
                              @RequestBody(required = false) @Valid RefundApplyDTO dto) {
        orderService.refundByAdmin(id, dto == null ? null : dto.getReason());
        return Result.success("退票成功，款项将原路退回", null);
    }
}
