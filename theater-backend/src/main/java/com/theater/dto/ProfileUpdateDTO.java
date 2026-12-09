package com.theater.dto;

import lombok.Data;

import javax.validation.constraints.Email;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * 修改个人资料请求
 * <p>
 * 只开放昵称 / 手机 / 邮箱三个字段。
 * 用户名、状态、角色都不在这里 —— 允许用户自己改这些等于把越权漏洞直接送出去：
 * 改 status 就能解禁被封账号，改角色就能给自己加管理员。
 */
@Data
public class ProfileUpdateDTO {

    @Size(max = 20, message = "昵称不能超过 20 个字符")
    private String nickname;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    private String email;

    /** 头像地址，由 /upload/avatar 接口返回的相对路径 */
    @Size(max = 255, message = "头像地址过长")
    private String avatar;
}
