package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.annotation.RequirePermission;
import com.theater.common.PageResult;
import com.theater.common.Result;
import com.theater.dto.UserSaveDTO;
import com.theater.entity.SysUser;
import com.theater.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 后台用户管理接口
 * <p>
 * 整个类都标了权限注解，普通用户访问会直接 403。
 * 这就是「垂直越权」防护：越权调用管理员接口会被拦截器挡在 Controller 之前。
 */
@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
@Tag(name = "用户管理（后台）", description = "后台用户维护与重置密码")
public class UserController {

    private final UserService userService;

    @GetMapping
    @RequirePermission("user:list")
    public Result<PageResult<SysUser>> list(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) Integer status) {
        return Result.success(userService.page(pageNum, pageSize, keyword, status));
    }

    @PostMapping
    @RequirePermission("user:add")
    public Result<Void> create(@RequestBody @Valid UserSaveDTO dto) {
        userService.create(dto);
        return Result.success("新增用户成功", null);
    }

    @PutMapping("/{id}")
    @RequirePermission("user:edit")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid UserSaveDTO dto) {
        dto.setId(id);
        userService.update(dto);
        return Result.success("修改成功", null);
    }

    @DeleteMapping("/{id}")
    @RequirePermission("user:delete")
    public Result<Void> remove(@PathVariable Long id) {
        userService.remove(id);
        return Result.success("删除成功", null);
    }

    /** 重置密码为 123456 */
    @PostMapping("/{id}/reset-password")
    @RequirePermission("user:reset")
    public Result<Void> resetPassword(@PathVariable Long id) {
        userService.resetPassword(id);
        return Result.success("密码已重置为 123456", null);
    }
}
