-- =====================================================================
--  剧院票务管理系统  ——  初始化数据脚本
--  说明：所有测试账号密码统一为 123456（BCrypt 加密存储）
-- =====================================================================

USE theater_db;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------
-- 1. 角色
-- ---------------------------------------------------------------------
INSERT INTO sys_role (id, role_code, role_name, description) VALUES
(1, 'SUPER_ADMIN', '超级管理员', '拥有全部权限，可管理用户与角色'),
(2, 'ADMIN', '普通管理员', '负责剧目、场次、订单等业务管理，不能管理用户与角色'),
(3, 'USER', '普通用户', '前台购票用户，仅能访问自己的数据');

-- ---------------------------------------------------------------------
-- 2. 权限（菜单 1 / 按钮与接口 2）
-- ---------------------------------------------------------------------
INSERT INTO sys_permission (id, parent_id, perm_code, perm_name, perm_type, path, sort) VALUES
(1,  0, 'menu:dashboard', '控制台菜单',   1, '/admin/dashboard', 1),
(2,  0, 'menu:play',      '剧目管理菜单', 1, '/admin/play',      2),
(7,  0, 'menu:hall',      '演出厅管理菜单', 1, '/admin/hall',    3),
(3,  0, 'menu:session',   '场次管理菜单', 1, '/admin/session',   4),
(4,  0, 'menu:order',     '订单管理菜单', 1, '/admin/order',     5),
(5,  0, 'menu:user',      '用户管理菜单', 1, '/admin/user',      6),
(6,  0, 'menu:role',      '角色管理菜单', 1, '/admin/role',      7),

(10, 2, 'play:list',      '查询剧目',     2, NULL, 1),
(11, 2, 'play:add',       '新增剧目',     2, NULL, 2),
(12, 2, 'play:edit',      '编辑剧目',     2, NULL, 3),
(13, 2, 'play:delete',    '删除剧目',     2, NULL, 4),

(20, 3, 'session:list',   '查询场次',     2, NULL, 1),
(21, 3, 'session:add',    '新增场次',     2, NULL, 2),
(22, 3, 'session:edit',   '编辑场次',     2, NULL, 3),
(23, 3, 'session:delete', '删除场次',     2, NULL, 4),

(30, 4, 'order:list',     '查询全部订单', 2, NULL, 1),
(31, 4, 'order:cancel',   '取消订单',     2, NULL, 2),
(32, 4, 'order:refund',   '办理退票',     2, NULL, 3),

(40, 5, 'user:list',      '查询用户',     2, NULL, 1),
(41, 5, 'user:add',       '新增用户',     2, NULL, 2),
(42, 5, 'user:edit',      '编辑用户',     2, NULL, 3),
(43, 5, 'user:delete',    '删除用户',     2, NULL, 4),
(44, 5, 'user:reset',     '重置密码',     2, NULL, 5),

(50, 6, 'role:list',      '查询角色',     2, NULL, 1),
(51, 6, 'role:assign',    '分配角色权限', 2, NULL, 2),

(70, 7, 'hall:list',      '查询演出厅',   2, NULL, 1),
(71, 7, 'hall:add',       '新增演出厅',   2, NULL, 2),
(72, 7, 'hall:edit',      '编辑演出厅',   2, NULL, 3),
(73, 7, 'hall:delete',    '删除演出厅',   2, NULL, 4),

(60, 1, 'stat:view',      '查看统计数据', 2, NULL, 1);

-- ---------------------------------------------------------------------
-- 3. 角色-权限关联
-- ---------------------------------------------------------------------
-- 超级管理员：全部权限
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 1, id FROM sys_permission;

-- 普通管理员：全部业务权限，排除用户管理与角色管理
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 2, id FROM sys_permission
WHERE perm_code NOT LIKE 'user:%'
  AND perm_code NOT LIKE 'role:%'
  AND perm_code NOT IN ('menu:user', 'menu:role');

-- 普通用户：不分配后台权限（前台接口只校验登录态）

-- ---------------------------------------------------------------------
-- 4. 用户（密码均为 123456）
-- ---------------------------------------------------------------------
INSERT INTO sys_user (id, username, password, nickname, phone, email, status) VALUES
(1, 'admin',   '$2b$10$rfAVo3jn64n/DcWfL72K6Ofc7QeVj82bUXQKsdiVrC12hykBKZYhG', '超级管理员', '13800000001', 'admin@theater.com',   1),
(2, 'manager', '$2b$10$rfAVo3jn64n/DcWfL72K6Ofc7QeVj82bUXQKsdiVrC12hykBKZYhG', '运营小李',   '13800000002', 'manager@theater.com', 1),
(3, 'user',    '$2b$10$rfAVo3jn64n/DcWfL72K6Ofc7QeVj82bUXQKsdiVrC12hykBKZYhG', '测试观众',   '13800000003', 'user@theater.com',    1),
(4, 'zhangwei','$2b$10$rfAVo3jn64n/DcWfL72K6Ofc7QeVj82bUXQKsdiVrC12hykBKZYhG', '张伟',       '13900000004', 'zhangwei@qq.com',     1),
(5, 'lina',    '$2b$10$rfAVo3jn64n/DcWfL72K6Ofc7QeVj82bUXQKsdiVrC12hykBKZYhG', '李娜',       '13900000005', 'lina@qq.com',         1),
(6, 'wangfang','$2b$10$rfAVo3jn64n/DcWfL72K6Ofc7QeVj82bUXQKsdiVrC12hykBKZYhG', '王芳',       '13900000006', 'wangfang@qq.com',     1),
(7, 'liuyang', '$2b$10$rfAVo3jn64n/DcWfL72K6Ofc7QeVj82bUXQKsdiVrC12hykBKZYhG', '刘洋',       '13900000007', 'liuyang@qq.com',      1),
(8, 'chenjing','$2b$10$rfAVo3jn64n/DcWfL72K6Ofc7QeVj82bUXQKsdiVrC12hykBKZYhG', '陈静',       '13900000008', 'chenjing@qq.com',     0);

-- 用户-角色关联
INSERT INTO sys_user_role (user_id, role_id) VALUES
(1, 1),  -- admin    -> 超级管理员
(2, 2),  -- manager  -> 普通管理员
(3, 3), (4, 3), (5, 3), (6, 3), (7, 3), (8, 3);  -- 其余为普通用户

-- ---------------------------------------------------------------------
-- 5. 演出厅
-- ---------------------------------------------------------------------
INSERT INTO theater_hall (id, hall_name, row_count, col_count, description, status) VALUES
(1, '1号厅·大剧场', 12, 16, '主剧场，可容纳192人，配备升降舞台', 1),
(2, '2号厅·中剧场', 10, 14, '中型剧场，可容纳140人',           1),
(3, '3号厅·小剧场',  8, 12, '实验小剧场，可容纳96人',            1),
(4, '4号厅·音乐厅', 10, 16, '音乐专场，声学设计',               1);

-- ---------------------------------------------------------------------
-- 6. 剧目（22 部）
-- ---------------------------------------------------------------------
INSERT INTO theater_play (id, title, category, director, actors, duration, poster, description, status) VALUES
(1,  '雷雨',           '话剧',   '曹禺',       '濮存昕,龚丽君,杨立新', 150, NULL, '曹禺经典代表作。一个闷热的雷雨之夜，周、鲁两家三十年的恩怨在一昼夜内集中爆发，是中国现代话剧的里程碑之作。', 1),
(2,  '茶馆',           '话剧',   '焦菊隐',     '于是之,郑榕,蓝天野',   165, NULL, '老舍先生的话剧巅峰。以北京裕泰茶馆为窗口，横跨清末、民初、抗战胜利三个时代，写尽五十年市井沧桑。', 1),
(3,  '骆驼祥子',       '话剧',   '梅阡',       '李婉芬,英若诚',        140, NULL, '改编自老舍同名小说。人力车夫祥子三起三落的买车梦，折射出旧北平底层人的命运浮沉。', 1),
(4,  '暗恋桃花源',     '话剧',   '赖声川',     '金士杰,林青霞,李立群', 145, NULL, '两个剧组共用一个舞台，一悲一喜互相干扰。台湾表演工作坊的经典之作，悲喜交织的剧场魔术。', 1),
(5,  '恋爱的犀牛',     '话剧',   '孟京辉',     '郭涛,吴越,段奕宏',     120, NULL, '中国当代先锋戏剧代表作。马路的偏执爱情与明明的冷漠，构成一场关于爱与偏执的极致独白。', 1),
(6,  '日出',           '话剧',   '曹禺',       '陈好,靳东',            150, NULL, '交际花陈白露在纸醉金迷中走向毁灭，金八爷的阴影笼罩着整个社会，是曹禺最富社会批判力的作品。', 1),
(7,  '原野',           '话剧',   '曹禺',       '胡军,袁泉',            135, NULL, '仇虎复仇的故事，充满表现主义色彩。焦母、金子、大星，一场关于仇恨与救赎的梦魇。', 1),
(8,  '北京人',         '话剧',   '曹禺',       '郑榕,顾威',            160, NULL, '曾家三代人的没落史，愫方的隐忍与瑞贞的出走，写出旧家族必然衰亡的宿命。', 0),
(9,  '恋爱的犀牛·2026版', '话剧', '孟京辉',   '刘晓晔,黄湘丽',        125, NULL, '经典重排版，全新舞台视觉设计，保留原作的偏执与诗意。', 1),

(10, '猫',             '音乐剧', '特雷弗·纳恩', '伊莲·佩姬,约翰·米尔斯', 150, NULL, '韦伯根据艾略特诗集改编。杰里科猫家族一年一度的聚会，选出升天的猫，《Memory》传唱全球。', 1),
(11, '悲惨世界',       '音乐剧', '特雷弗·纳恩', '康姆·威尔金森,菲利普·夸斯特', 165, NULL, '雨果名著改编的音乐剧巨作。冉阿让的救赎、芳汀的悲歌、街垒的热血，25周年纪念版常演不衰。', 1),
(12, '歌剧魅影',       '音乐剧', '哈罗德·普林斯', '莎拉·布莱曼,迈克尔·克劳福德', 155, NULL, '巴黎歌剧院地下湖的魅影，克里斯汀的天籁之音，水晶吊灯坠落是全剧最震撼的舞台奇观。', 1),
(13, '妈妈咪呀',       '音乐剧', '菲利达·劳埃德', '梅丽尔·斯特里普,皮尔斯·布鲁斯南', 140, NULL, 'ABBA 金曲串成的希腊小岛婚礼喜剧，全场合唱《Dancing Queen》，最欢快的音乐剧之一。', 1),
(14, '汉密尔顿',       '音乐剧', '托马斯·凯尔', '林-曼努尔·米兰达,小莱斯利·奥多姆', 160, NULL, '嘻哈与百老汇的跨界革命，讲述美国开国元勋汉密尔顿的一生，拿遍托尼奖与普利策奖。', 1),

(20, '小王子',         '儿童剧', '圣埃克苏佩里', '王磊,张萌萌',          75, NULL, '星球旅行、玫瑰与狐狸。用孩子的眼睛看大人的世界，亲子必看。', 1),
(21, '白雪公主',       '儿童剧', '格林兄弟',   '李晓,赵蕾',            70, NULL, '经典格林童话改编，七个小矮人与魔镜，互动式舞台让孩子参与救援公主。', 1),
(22, '丑小鸭',         '儿童剧', '安徒生',     '孙悦,韩雪',            65, NULL, '从被嘲笑到振翅，一堂关于自我认同的成长课，全场欢呼的结尾。', 1),
(23, '三只小猪',       '儿童剧', '约瑟夫·雅各布斯', '王涛,朱丽',        60, NULL, '大灰狼与三座房子的故事。会吹气的大灰狼道具与小朋友隔空互动，笑点密集。', 1),

(30, '牡丹亭',         '戏曲',   '汤显祖',     '张继青,沈世华',        160, NULL, '昆曲经典。杜丽娘游园惊梦，情不知所起一往而深，水磨腔一唱三叹，六百年的东方美学。', 1),
(31, '霸王别姬',       '戏曲',   '梅兰芳',     '张君秋,叶少兰',        145, NULL, '梅派代表作。虞姬剑舞与霸王乌江自刎，项羽的悲壮与虞姬的决绝，京剧武戏与文戏的完美融合。', 1),
(32, '贵妃醉酒',       '戏曲',   '梅兰芳',     '李胜素,于魁智',        90,  NULL, '杨贵妃百花亭候驾未至，独自饮酒至醉。梅派最负盛名的折子戏，卧鱼、下腰功底尽显。', 0),

(40, '红色娘子军',     '舞剧',   '李承祥',     '中央芭蕾舞团',         110, NULL, '中国芭蕾的标杆。足尖上的革命叙事，洪常青与吴琼花，芭蕾与海南黎族舞蹈的融合。', 1),
(41, '天鹅湖',         '舞剧',   '柴可夫斯基', '马林斯基芭蕾舞团',     150, NULL, '柴可夫斯基四大芭蕾之首。白天鹅与黑天鹅的双重演绎，32圈挥鞭转是全剧的技术巅峰。', 1),
(42, '丝路花雨',       '舞剧',   '刘少雄',     '甘肃省歌舞剧院',       130, NULL, '敦煌壁画活化而成。反弹琵琶的经典造型，英国插队的历史与波斯商人的友谊，中国舞剧的里程碑。', 1);

-- ---------------------------------------------------------------------
-- 7. 场次：为每个上架剧目生成 3 个场次
--    日期按剧目ID错开（2~5 天、5~7 天、9~13 天），时间在 18:00-20:00 之间浮动，
--    避免所有剧目集中在同一天同一时刻，看起来不像真实排期。
-- ---------------------------------------------------------------------
INSERT INTO theater_session (play_id, hall_id, start_time, end_time, price, total_seats, sold_seats, status)
SELECT p.id,
       1 + (p.id % 4),
       DATE_ADD(DATE_ADD(CURDATE(), INTERVAL (2 + (p.id % 4)) DAY), INTERVAL (18 + (p.id % 3)) HOUR),
       DATE_ADD(DATE_ADD(CURDATE(), INTERVAL (2 + (p.id % 4)) DAY), INTERVAL ((18 + (p.id % 3)) * 60 + p.duration) MINUTE),
       180.00 + (p.id % 5) * 40,
       0, 0, 1
FROM theater_play p WHERE p.status = 1;

INSERT INTO theater_session (play_id, hall_id, start_time, end_time, price, total_seats, sold_seats, status)
SELECT p.id,
       1 + (p.id % 4),
       DATE_ADD(DATE_ADD(CURDATE(), INTERVAL (5 + (p.id % 3)) DAY), INTERVAL (14 * 60 + (p.id % 2) * 60 + 30) MINUTE),
       DATE_ADD(DATE_ADD(CURDATE(), INTERVAL (5 + (p.id % 3)) DAY), INTERVAL (14 * 60 + (p.id % 2) * 60 + 30 + p.duration) MINUTE),
       180.00 + (p.id % 5) * 40,
       0, 0, 1
FROM theater_play p WHERE p.status = 1;

INSERT INTO theater_session (play_id, hall_id, start_time, end_time, price, total_seats, sold_seats, status)
SELECT p.id,
       1 + (p.id % 4),
       DATE_ADD(DATE_ADD(CURDATE(), INTERVAL (9 + (p.id % 5)) DAY), INTERVAL (19 * 60 + (p.id % 2) * 30) MINUTE),
       DATE_ADD(DATE_ADD(CURDATE(), INTERVAL (9 + (p.id % 5)) DAY), INTERVAL (19 * 60 + (p.id % 2) * 30 + p.duration) MINUTE),
       180.00 + (p.id % 5) * 40,
       0, 0, 1
FROM theater_play p WHERE p.status = 1;

-- ---------------------------------------------------------------------
-- 8. 座位生成 + 模拟订单（存储过程）
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS proc_init_seats_and_orders;
DELIMITER $$
CREATE PROCEDURE proc_init_seats_and_orders()
BEGIN
    DECLARE done INT DEFAULT 0;
    DECLARE v_session_id BIGINT;
    DECLARE v_hall_id BIGINT;
    DECLARE v_rows INT;
    DECLARE v_cols INT;
    DECLARE v_price DECIMAL(10, 2);
    DECLARE v_play_title VARCHAR(100);
    DECLARE v_hall_name VARCHAR(50);
    DECLARE v_start_time DATETIME;
    DECLARE v_r INT;
    DECLARE v_c INT;
    DECLARE v_seat_count INT DEFAULT 0;
    DECLARE v_sold INT DEFAULT 0;
    DECLARE v_seq INT DEFAULT 0;

    DECLARE cur CURSOR FOR
        SELECT s.id, s.hall_id, h.row_count, h.col_count, s.price, p.title, h.hall_name, s.start_time
        FROM theater_session s
                 JOIN theater_hall h ON h.id = s.hall_id
                 JOIN theater_play p ON p.id = s.play_id
        ORDER BY s.id;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = 1;

    OPEN cur;
    read_loop:
    LOOP
        FETCH cur INTO v_session_id, v_hall_id, v_rows, v_cols, v_price, v_play_title, v_hall_name, v_start_time;
        IF done = 1 THEN
            LEAVE read_loop;
        END IF;

        -- 8.1 按厅的行列数生成座位
        SET v_r = 1;
        WHILE v_r <= v_rows DO
            SET v_c = 1;
            WHILE v_c <= v_cols DO
                INSERT INTO theater_session_seat (session_id, seat_row, seat_col, seat_label, status)
                VALUES (v_session_id, v_r, v_c, CONCAT(v_r, '排', v_c, '座'), 0);
                SET v_c = v_c + 1;
            END WHILE;
            SET v_r = v_r + 1;
        END WHILE;

        SET v_seat_count = v_rows * v_cols;

        -- 8.2 制造一部分「已售」座位：确定性规则 (row*3+col*7) % 10 < 2，约占 20%
        --     对应生成已支付订单，让选座页有真实分布
        SET v_sold = 0;
        SET v_r = 1;
        WHILE v_r <= v_rows DO
            SET v_c = 1;
            WHILE v_c <= v_cols DO
                IF (v_r * 3 + v_c * 7) % 10 < 2 THEN
                    SET v_seq = v_seq + 1;
                    INSERT INTO theater_order (order_no, user_id, session_id, play_title, hall_name,
                                               session_time, seat_labels, unit_price, quantity,
                                               total_amount, pay_amount, status, create_time, expire_time, pay_time)
                    VALUES (CONCAT('TH', DATE_FORMAT(NOW(), '%Y%m%d'), LPAD(v_seq, 8, '0')),
                            3 + (v_seq % 5),
                            v_session_id, v_play_title, v_hall_name, v_start_time,
                            CONCAT(v_r, '排', v_c, '座'), v_price, 1,
                            v_price, v_price, 1,
                            DATE_SUB(NOW(), INTERVAL (v_seq % 240) HOUR),
                            DATE_SUB(NOW(), INTERVAL (v_seq % 240) HOUR) + INTERVAL 15 MINUTE,
                            DATE_SUB(NOW(), INTERVAL (v_seq % 240) HOUR) + INTERVAL 2 MINUTE);

                    UPDATE theater_session_seat
                    SET status = 2, order_id = LAST_INSERT_ID()
                    WHERE session_id = v_session_id AND seat_row = v_r AND seat_col = v_c;

                    SET v_sold = v_sold + 1;
                END IF;
                SET v_c = v_c + 1;
            END WHILE;
            SET v_r = v_r + 1;
        END WHILE;

        -- 8.3 回写场次售卖统计
        UPDATE theater_session
        SET total_seats = v_seat_count, sold_seats = v_sold
        WHERE id = v_session_id;
    END LOOP;
    CLOSE cur;
END$$
DELIMITER ;

CALL proc_init_seats_and_orders();
DROP PROCEDURE IF EXISTS proc_init_seats_and_orders;

-- ---------------------------------------------------------------------
-- 9. 补充几种特殊状态的订单（便于演示状态筛选与超时释放）
-- ---------------------------------------------------------------------
-- 9.1 待支付订单（用测试账号 user，锁定 2 个座位，15 分钟后过期）
SET @today_session = (SELECT id FROM theater_session ORDER BY id LIMIT 1);
SET @t_price = (SELECT price FROM theater_session WHERE id = @today_session);
SET @t_title = (SELECT p.title FROM theater_play p JOIN theater_session s ON s.play_id = p.id WHERE s.id = @today_session);
SET @t_hall = (SELECT h.hall_name FROM theater_hall h JOIN theater_session s ON s.hall_id = h.id WHERE s.id = @today_session);
SET @t_time = (SELECT start_time FROM theater_session WHERE id = @today_session);

INSERT INTO theater_order (order_no, user_id, session_id, play_title, hall_name, session_time,
                           seat_labels, unit_price, quantity, total_amount, pay_amount, status,
                           create_time, expire_time)
VALUES (CONCAT('TH', DATE_FORMAT(NOW(), '%Y%m%d'), '90000001'), 3, @today_session, @t_title, @t_hall, @t_time,
        '1排1座,1排2座', @t_price, 2, @t_price * 2, 0, 0, NOW(), DATE_ADD(NOW(), INTERVAL 15 MINUTE));

UPDATE theater_session_seat
SET status = 1, order_id = LAST_INSERT_ID(), lock_expire_time = DATE_ADD(NOW(), INTERVAL 15 MINUTE)
WHERE session_id = @today_session AND ((seat_row = 1 AND seat_col = 1) OR (seat_row = 1 AND seat_col = 2));

-- 9.2 已取消订单（演示历史状态）
INSERT INTO theater_order (order_no, user_id, session_id, play_title, hall_name, session_time,
                           seat_labels, unit_price, quantity, total_amount, pay_amount, status,
                           create_time, expire_time, cancel_time)
VALUES (CONCAT('TH', DATE_FORMAT(NOW(), '%Y%m%d'), '90000002'), 3, @today_session, @t_title, @t_hall, @t_time,
        '5排8座', @t_price, 1, @t_price, 0, 2,
        DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY) + INTERVAL 15 MINUTE,
        DATE_SUB(NOW(), INTERVAL 2 DAY) + INTERVAL 8 MINUTE);

-- 9.3 已完成订单（已支付且已观演）
INSERT INTO theater_order (order_no, user_id, session_id, play_title, hall_name, session_time,
                           seat_labels, unit_price, quantity, total_amount, pay_amount, status,
                           create_time, expire_time, pay_time)
VALUES (CONCAT('TH', DATE_FORMAT(NOW(), '%Y%m%d'), '90000003'), 3, @today_session, @t_title, @t_hall, @t_time,
        '6排9座', @t_price, 1, @t_price, @t_price, 3,
        DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY) + INTERVAL 15 MINUTE,
        DATE_SUB(NOW(), INTERVAL 5 DAY) + INTERVAL 1 MINUTE);

UPDATE theater_session_seat
SET status = 2, order_id = (SELECT id FROM theater_order WHERE order_no LIKE '%90000003')
WHERE session_id = @today_session AND seat_row = 6 AND seat_col = 9;

-- ---------------------------------------------------------------------
-- 10. 数据校验
-- ---------------------------------------------------------------------
SELECT '角色' AS 表, COUNT(*) AS 行数 FROM sys_role
UNION ALL SELECT '权限', COUNT(*) FROM sys_permission
UNION ALL SELECT '角色权限关联', COUNT(*) FROM sys_role_permission
UNION ALL SELECT '用户', COUNT(*) FROM sys_user
UNION ALL SELECT '剧目', COUNT(*) FROM theater_play
UNION ALL SELECT '场次', COUNT(*) FROM theater_session
UNION ALL SELECT '座位', COUNT(*) FROM theater_session_seat
UNION ALL SELECT '订单', COUNT(*) FROM theater_order;

SET FOREIGN_KEY_CHECKS = 1;
