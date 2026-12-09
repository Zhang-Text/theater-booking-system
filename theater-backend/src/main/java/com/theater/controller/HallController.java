package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.annotation.RequirePermission;
import com.theater.common.BusinessException;
import com.theater.common.Result;
import com.theater.dto.HallSaveDTO;
import com.theater.entity.TheaterHall;
import com.theater.service.HallService;
import com.theater.vo.HallVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 演出厅接口（后台）
 * <p>
 * 前台的厅下拉走 SessionController 的 GET /halls，只返回启用中的厅，
 * 这里管的是后台的增删改查。
 */
@RestController
@RequestMapping("/admin/halls")
@RequiredArgsConstructor
@Tag(name = "演出厅管理", description = "后台演出厅增删改查与启停用")
public class HallController {

    private final HallService hallService;

    /** 后台列表：含停用厅，带总座位数与已排场次数 */
    @GetMapping
    @RequirePermission("hall:list")
    public Result<List<HallVO>> list() {
        return Result.success(hallService.list());
    }

    /** 新增演出厅 */
    @PostMapping
    @RequirePermission("hall:add")
    public Result<Void> create(@RequestBody @Valid HallSaveDTO dto) {
        hallService.create(dto);
        return Result.success("新增演出厅成功", null);
    }

    /** 修改演出厅（已排过场次的厅不允许改行列数） */
    @PutMapping("/{id}")
    @RequirePermission("hall:edit")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid HallSaveDTO dto) {
        if (dto.getId() != null && !dto.getId().equals(id)) {
            throw new BusinessException("参数不一致，请刷新后重试");
        }
        dto.setId(id);
        hallService.update(dto);
        return Result.success("修改成功", null);
    }

    /** 删除演出厅（有场次时拒绝，提示改为停用） */
    @DeleteMapping("/{id}")
    @RequirePermission("hall:delete")
    public Result<Void> remove(@PathVariable Long id) {
        hallService.remove(id);
        return Result.success("删除成功", null);
    }
}
