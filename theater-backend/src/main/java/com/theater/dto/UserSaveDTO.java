package com.theater.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.List;

/**
 * 后台新增 / 编辑用户
 */
@Data
public class UserSaveDTO {

    /** 编辑时必传，新增时为空 */
    private Long id;

    @NotBlank(message = "请输入用户名")
    @Size(min = 4, max = 20, message = "用户名长度需 4-20 位")
    private String username;

    /** 新增必填；编辑时留空表示不修改密码 */
    private String password;

    private String nickname;
    private String phone;
    private String email;

    /** 1正常 0禁用 */
    private Integer status;

    /** 分配的角色ID */
    private List<Long> roleIds;
}
