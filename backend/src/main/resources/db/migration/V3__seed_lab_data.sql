-- =====================================================================
-- MedOps Lab 种子数据 (V3)：Phase 2 Linux 实验室环境与任务
-- 说明：expected_commands 以 JSON 数组存储，用于判定任务完成度（不对外暴露）。
-- =====================================================================

INSERT INTO lab_environment (id, name, code, type, description, initial_state) VALUES
(1, 'Linux 服务器', 'linux-server', 'LINUX', '模拟的医院信息化运维服务器（HIS/EMR/MySQL/Nginx 等），可通过终端执行受限模拟命令。', NULL);

INSERT INTO lab_task (id, environment_id, title, description, objective, expected_commands, score, difficulty_level, sort_order) VALUES
(1, 1, '熟悉基础命令', '认识 Linux 终端，掌握最常用的两个命令。', '查看当前工作目录，并列出家目录中的文件。', '["pwd","ls"]', 100, 'BEGINNER', 1),
(2, 1, '查看应用日志', '运维人员最常用的排障动作之一：定位并阅读日志。', '切换到 /var/log 目录，使用 cat 查看 his.log 日志内容。', '["cd /var/log","cat his.log"]', 100, 'BEGINNER', 2),
(3, 1, '检查服务器资源', '掌握 CPU / 内存 / 磁盘三大资源的基本查看方法。', '分别查看进程列表、磁盘使用情况与内存使用情况。', '["ps","df -h","free -m"]', 150, 'BEGINNER', 3),
(4, 1, '检查服务状态', '医院业务系统由多个 systemd 服务支撑，掌握服务状态检查。', '查看 his-web 服务的运行状态。', '["systemctl status his-web"]', 100, 'INTERMEDIATE', 4);
