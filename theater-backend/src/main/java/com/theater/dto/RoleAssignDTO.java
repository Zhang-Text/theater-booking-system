package com.theater.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 角色权限分配请求
 */
@Data
public class RoleAssignDTO {

    @NotNull(message = "请选择角色")
    private Long roleId;

    /** 要分配的权限ID集合，传空列表表示清空该角色所有权限 */
    private List<Long> permissionIds;
}
