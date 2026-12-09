package com.theater.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 个人中心展示用的用户信息
 * <p>
 * 不复用 SysUser：实体里带着 password（虽已 @JsonIgnore）、deleted 这类字段，
 * 直接返回容易在后续改动中漏掉某个字段导致敏感信息外泄。VO 只挑前端要用的。
 */
@Data
public class ProfileVO {

    private Long id;
    private String username;
    private String nickname;
    private String phone;
    private String email;
    private String avatar;

    /** 1正常 0禁用 */
    private Integer status;

    /** 角色编码，前端用来显示「普通用户 / 管理员」标签 */
    private List<String> roles;

    /** 角色中文名 */
    private List<String> roleNames;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 累计购票数（已完成 + 已支付），个人中心展示 */
    private Long orderCount;

    /** 累计消费金额 */
    private java.math.BigDecimal totalSpent;
}
