-- ---------------------------------------------------------------------
-- 升级脚本：新增「演出厅管理」模块的权限与菜单
--
-- 适用场景：已经按 01_schema.sql + 02_data.sql 建过库的环境。
-- 全新安装不需要执行本脚本（01/02 里已经包含这些数据）。
--
-- 执行方式：
--   mysql -uroot -p theater_db < sql/03_upgrade_hall_module.sql
-- ---------------------------------------------------------------------

USE theater_db;

-- 1. 菜单与按钮权限（可重复执行）
INSERT INTO sys_permission (id, parent_id, perm_code, perm_name, perm_type, path, sort) VALUES
(7,  0, 'menu:hall',   '演出厅管理菜单', 1, '/admin/hall', 3),
(70, 7, 'hall:list',   '查询演出厅',     2, NULL, 1),
(71, 7, 'hall:add',    '新增演出厅',     2, NULL, 2),
(72, 7, 'hall:edit',   '编辑演出厅',     2, NULL, 3),
(73, 7, 'hall:delete', '删除演出厅',     2, NULL, 4)
ON DUPLICATE KEY UPDATE
    perm_name = VALUES(perm_name),
    perm_type = VALUES(perm_type),
    path      = VALUES(path),
    sort      = VALUES(sort);

-- 2. 菜单排序：演出厅插在「剧目」和「场次」之间
UPDATE sys_permission SET sort = 4 WHERE id = 3;
UPDATE sys_permission SET sort = 5 WHERE id = 4;
UPDATE sys_permission SET sort = 6 WHERE id = 5;
UPDATE sys_permission SET sort = 7 WHERE id = 6;

-- 3. 授权：超级管理员与普通管理员都拿到新权限（普通管理员本来就有全部业务权限）
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT 1, id FROM sys_permission WHERE perm_code IN ('menu:hall', 'hall:list', 'hall:add', 'hall:edit', 'hall:delete');

INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT 2, id FROM sys_permission WHERE perm_code IN ('menu:hall', 'hall:list', 'hall:add', 'hall:edit', 'hall:delete');

-- 4. 校验
SELECT r.role_code, COUNT(*) AS hall_perms
FROM sys_role_permission rp
JOIN sys_role r ON r.id = rp.role_id
JOIN sys_permission p ON p.id = rp.permission_id
WHERE p.perm_code LIKE 'hall:%'
GROUP BY r.role_code;
