package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.annotation.RequirePermission;
import com.theater.common.PageResult;
import com.theater.common.Result;
import com.theater.entity.TheaterPlay;
import com.theater.service.PlayService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 剧目接口
 * <p>
 * 前台读接口不加权限注解（游客也能浏览），
 * 后台写接口用 @RequirePermission 限定权限码。
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "剧目", description = "前台剧目浏览 + 后台剧目维护（含上下架）")
public class PlayController {

    private final PlayService playService;

    // ---------------- 前台 ----------------

    /** 剧目列表（只返回上架剧目，游客可访问） */
    @GetMapping("/plays")
    public Result<PageResult<TheaterPlay>> list(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "12") int pageSize,
                                                @RequestParam(required = false) String category,
                                                @RequestParam(required = false) String keyword) {
        return Result.success(playService.page(pageNum, pageSize, 1, category, keyword));
    }

    /** 剧目详情 */
    @GetMapping("/plays/{id}")
    public Result<TheaterPlay> detail(@PathVariable Long id) {
        return Result.success(playService.detail(id));
    }

    // ---------------- 后台 ----------------

    /** 后台剧目列表：可以按上下架状态筛选 */
    @GetMapping("/admin/plays")
    @RequirePermission("play:list")
    public Result<PageResult<TheaterPlay>> adminList(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize,
                                                     @RequestParam(required = false) Integer status,
                                                     @RequestParam(required = false) String category,
                                                     @RequestParam(required = false) String keyword) {
        return Result.success(playService.page(pageNum, pageSize, status, category, keyword));
    }

    /** 新增剧目 */
    @PostMapping("/admin/plays")
    @RequirePermission("play:add")
    public Result<Void> create(@RequestBody TheaterPlay play) {
        playService.create(play);
        return Result.success("新增成功", null);
    }

    /** 修改剧目 */
    @PutMapping("/admin/plays/{id}")
    @RequirePermission("play:edit")
    public Result<Void> update(@PathVariable Long id, @RequestBody TheaterPlay play) {
        play.setId(id);
        playService.update(play);
        return Result.success("修改成功", null);
    }

    /** 删除剧目 */
    @DeleteMapping("/admin/plays/{id}")
    @RequirePermission("play:delete")
    public Result<Void> remove(@PathVariable Long id) {
        playService.remove(id);
        return Result.success("删除成功", null);
    }
}
