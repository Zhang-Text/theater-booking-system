package com.theater.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 权限实体
 * <p>
 * perm_code 就是接口鉴权的依据，例如 play:add。
 * 接口上标注 @RequirePermission("play:add")，拦截器会拿当前用户的权限集合做匹配。
 */
@Data
@TableName("sys_permission")
public class SysPermission {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId;

    /** 权限码，如 play:add */
    private String permCode;

    private String permName;

    /** 1菜单 2按钮/接口 */
    private Integer permType;

    private String path;
    private Integer sort;
}
