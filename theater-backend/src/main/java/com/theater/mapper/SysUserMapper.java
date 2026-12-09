package com.theater.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.theater.entity.SysUser;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户 Mapper
 * <p>
 * 角色与权限都是多对多，需要跨 3~4 张表联查。这里直接用注解写 SQL，
 * 避免为了几条关联查询再引入 XML 文件。
 */
public interface SysUserMapper extends BaseMapper<SysUser> {

    /** 查用户的角色编码集合 */
    @Select("SELECT r.role_code FROM sys_role r " +
            "JOIN sys_user_role ur ON ur.role_id = r.id " +
            "WHERE ur.user_id = #{userId} AND r.status = 1")
    List<String> selectRoleCodesByUserId(@Param("userId") Long userId);

    /** 查用户的角色名称集合，后台用户列表展示用 */
    @Select("SELECT r.role_name FROM sys_role r " +
            "JOIN sys_user_role ur ON ur.role_id = r.id " +
            "WHERE ur.user_id = #{userId} AND r.status = 1")
    List<String> selectRoleNamesByUserId(@Param("userId") Long userId);

    /**
     * 查用户拥有的全部权限码
     * 路径：user -> user_role -> role_permission -> permission
     */
    @Select("SELECT DISTINCT p.perm_code FROM sys_permission p " +
            "JOIN sys_role_permission rp ON rp.permission_id = p.id " +
            "JOIN sys_user_role ur ON ur.role_id = rp.role_id " +
            "JOIN sys_role r ON r.id = ur.role_id AND r.status = 1 " +
            "WHERE ur.user_id = #{userId}")
    List<String> selectPermissionCodesByUserId(@Param("userId") Long userId);

    /** 查某个角色已分配的权限ID集合，用于角色权限分配页回显 */
    @Select("SELECT permission_id FROM sys_role_permission WHERE role_id = #{roleId}")
    List<Long> selectPermissionIdsByRoleId(@Param("roleId") Long roleId);

    /** 给用户绑定一个角色 */
    @Insert("INSERT IGNORE INTO sys_user_role(user_id, role_id) VALUES(#{userId}, #{roleId})")
    int insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    /** 重新分配角色前先清空旧关联 */
    @Delete("DELETE FROM sys_user_role WHERE user_id = #{userId}")
    int deleteUserRoles(@Param("userId") Long userId);
}
