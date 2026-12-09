package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.annotation.RequirePermission;
import com.theater.common.PageResult;
import com.theater.common.Result;
import com.theater.dto.SessionSaveDTO;
import com.theater.entity.TheaterHall;
import com.theater.entity.TheaterSession;
import com.theater.service.SessionService;
import com.theater.vo.SeatMapVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 场次与座位接口
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "场次与座位", description = "前台场次查询、座位图；后台排期管理")
public class SessionController {

    private final SessionService sessionService;

    // ---------------- 前台 ----------------

    /** 某剧目的在售场次列表（游客可访问） */
    @GetMapping("/sessions")
    public Result<PageResult<TheaterSession>> list(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "50") int pageSize,
                                                   @RequestParam(required = false) Long playId,
                                                   @RequestParam(defaultValue = "true") Boolean onlyFuture) {
        return Result.success(sessionService.page(pageNum, pageSize, playId, 1, onlyFuture, null, true));
    }

    /** 场次详情 */
    @GetMapping("/sessions/{id}")
    public Result<TheaterSession> detail(@PathVariable Long id) {
        return Result.success(sessionService.detail(id));
    }

    /** 座位图：选座页的核心数据 */
    @GetMapping("/sessions/{id}/seats")
    public Result<SeatMapVO> seats(@PathVariable Long id) {
        return Result.success(sessionService.seatMap(id));
    }

    /** 演出厅列表（下拉选择用，游客可访问无敏感信息） */
    @GetMapping("/halls")
    public Result<List<TheaterHall>> halls() {
        return Result.success(sessionService.halls());
    }

    // ---------------- 后台 ----------------

    /** 后台场次列表：可查停售场次、可跨剧目搜索 */
    @GetMapping("/admin/sessions")
    @RequirePermission("session:list")
    public Result<PageResult<TheaterSession>> adminList(@RequestParam(defaultValue = "1") int pageNum,
                                                        @RequestParam(defaultValue = "10") int pageSize,
                                                        @RequestParam(required = false) Long playId,
                                                        @RequestParam(required = false) Integer status,
                                                        @RequestParam(required = false) String keyword) {
        return Result.success(sessionService.page(pageNum, pageSize, playId, status, null, keyword, false));
    }

    /** 新增场次（会自动按厅生成座位） */
    @PostMapping("/admin/sessions")
    @RequirePermission("session:add")
    public Result<Void> create(@RequestBody @Valid SessionSaveDTO dto) {
        sessionService.create(dto);
        return Result.success("新增场次成功，已自动生成座位", null);
    }

    /** 修改场次 */
    @PutMapping("/admin/sessions/{id}")
    @RequirePermission("session:edit")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid SessionSaveDTO dto) {
        dto.setId(id);
        sessionService.update(dto);
        return Result.success("修改成功", null);
    }

    /** 删除场次 */
    @DeleteMapping("/admin/sessions/{id}")
    @RequirePermission("session:delete")
    public Result<Void> remove(@PathVariable Long id) {
        sessionService.remove(id);
        return Result.success("删除成功", null);
    }
}
