package com.theater.vo;

import lombok.Data;

import java.util.List;

/**
 * 登录成功后返回给前端的信息
 */
@Data
public class LoginVO {

    private String token;

    /** token 有效期（秒），前端可据此做续期提示 */
    private Long expireSeconds;

    private Long userId;
    private String username;
    private String nickname;

    /** 头像相对路径，前端拼 /api 前缀显示；为空则用昵称首字兜底 */
    private String avatar;

    /** 角色编码 */
    private List<String> roles;

    /** 权限码，前端据此控制按钮显示（注意：这只是优化体验，真正的拦截在后端） */
    private List<String> permissions;
}
