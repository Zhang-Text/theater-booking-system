package com.theater.security;

import lombok.Data;

import java.util.List;

/**
 * 当前登录用户上下文
 * <p>
 * 为什么用 ThreadLocal 而不是每次从 request 里取？
 * 因为 Service 层拿不到 HttpServletRequest（也不该拿），
 * 用 ThreadLocal 可以让任意层通过 UserContext.getUserId() 拿到当前用户。
 * <p>
 * 关键安全点：所有写操作需要的 userId 一律从这里取，绝不相信前端传的 userId。
 */
@Data
public class LoginUser {

    private Long userId;
    private String username;
    private String nickname;

    /** 角色编码，如 SUPER_ADMIN */
    private List<String> roleCodes;

    /** 权限码集合，如 play:add */
    private List<String> permissionCodes;

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 请求结束后必须清理，否则线程复用会造成用户身份串号 */
    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 当前登录用户ID
     * <p>
     * 注意这里的方法名不能叫 getUserId()：如果和 Lombok @Data 生成的实例 getter 同名，
     * Lombok 会跳过生成，user.getUserId() 就会递归调用到这个静态方法，直接 StackOverflowError。
     */
    public static Long currentUserId() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getUserId();
    }

    public static String currentUsername() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getUsername();
    }

    /** 是否超级管理员 */
    public boolean isSuperAdmin() {
        return roleCodes != null && roleCodes.contains("SUPER_ADMIN");
    }

    /**
     * 是否拥有某个权限码（超级管理员默认拥有全部）
     * 用于 Controller 里区分「后台视角」和「普通用户视角」，
     * 比只判断 isSuperAdmin() 更准确：普通管理员也该能看后台数据。
     */
    public boolean hasPermission(String code) {
        if (isSuperAdmin()) {
            return true;
        }
        return code != null && permissionCodes != null && permissionCodes.contains(code);
    }
}
