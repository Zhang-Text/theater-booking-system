package com.theater.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户实体
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** 密码用 BCrypt 加密存储，返回给前端时一律屏蔽 */
    @JsonIgnore
    private String password;

    private String nickname;
    private String phone;
    private String email;
    private String avatar;

    /** 1正常 0禁用 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    @JsonIgnore
    private Integer deleted;

    /** 非数据库字段：角色编码集合，登录后由 Service 填充 */
    @TableField(exist = false)
    private List<String> roleCodes;

    /** 非数据库字段：权限码集合 */
    @TableField(exist = false)
    private List<String> permissionCodes;

    /** 非数据库字段：角色名称，用于后台列表展示 */
    @TableField(exist = false)
    private List<String> roleNames;
}
