-- =====================================================================
-- MedOps Lab Phase 2 最终：三台医疗服务器环境 + 15 个实验任务 + 快照 + 状态持久化
-- 说明：不修改已执行的历史迁移；本迁移为增量迁移。
-- 所有医疗数据均为虚构教学数据。
-- =====================================================================

-- 1. 环境补充字段
ALTER TABLE lab_environment ADD COLUMN hostname VARCHAR(64);
ALTER TABLE lab_environment ADD COLUMN ip VARCHAR(32);
ALTER TABLE lab_environment ADD COLUMN os VARCHAR(64);
ALTER TABLE lab_environment ADD COLUMN cpu INT;
ALTER TABLE lab_environment ADD COLUMN memory_mb BIGINT;
ALTER TABLE lab_environment ADD COLUMN disk_mb BIGINT;

-- 2. 将原 linux-server 更新为 HIS 服务器，并新增 LIS / PACS
UPDATE lab_environment
SET name = 'HIS 综合业务服务器', code = 'his-server', hostname = 'his-server', ip = '192.168.10.10',
    os = 'Ubuntu Server 24.04', cpu = 4, memory_mb = 8192, disk_mb = 51200,
    description = '医院核心业务服务器：HIS 综合业务系统 + MySQL 数据库 + Nginx 反向代理。'
WHERE code = 'linux-server';

INSERT INTO lab_environment (name, code, type, description, hostname, ip, os, cpu, memory_mb, disk_mb) VALUES
('LIS 检验服务器', 'lis-server', 'LINUX', '检验业务服务器：LIS 检验系统 + 检验数据接口服务。', 'lis-server', '192.168.10.20', 'Ubuntu Server 24.04', 2, 4096, 40960),
('PACS 影像服务器', 'pacs-server', 'LINUX', '医学影像服务器：PACS 影像系统 + DICOM 影像传输 + 影像存储服务。', 'pacs-server', '192.168.10.30', 'Ubuntu Server 24.04', 4, 8192, 512000);

-- 3. 任务补充字段
ALTER TABLE lab_task ADD COLUMN background TEXT;
ALTER TABLE lab_task ADD COLUMN symptom TEXT;
ALTER TABLE lab_task ADD COLUMN initial_state TEXT;
ALTER TABLE lab_task ADD COLUMN target_state TEXT;
ALTER TABLE lab_task ADD COLUMN hints TEXT;
ALTER TABLE lab_task ADD COLUMN solution TEXT;
ALTER TABLE lab_task ADD COLUMN diagnosis_commands TEXT;
ALTER TABLE lab_task ADD COLUMN verify_commands TEXT;

-- 4. 会话状态持久化 + 快照表
ALTER TABLE lab_session ADD COLUMN state_json TEXT;

CREATE TABLE lab_snapshot (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT       NOT NULL,
    user_id    BIGINT       NOT NULL,
    name       VARCHAR(128) NOT NULL,
    state_json TEXT         NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_lab_snapshot_session ON lab_snapshot (session_id);

-- 5. 重建实验任务（15 个）
DELETE FROM lab_task;

INSERT INTO lab_task (environment_id, title, description, objective, background, symptom, initial_state, target_state, hints, solution, expected_commands, diagnosis_commands, verify_commands, score, difficulty_level, sort_order) VALUES
(1, 'Linux 文件系统基础操作', '掌握最常用的文件与目录操作命令。', '在家目录创建 ops 目录，写入一个文件并查看，最后删除该文件。', '运维日常离不开文件操作，熟练使用 mkdir/touch/cat/rm 是基本功。', '当前家目录干净，无 ops 目录。', '[]', '[{"type":"file","path":"/home/medops/ops","exists":true}]', '先用 mkdir 建目录，再用 touch 建文件，用 cat 查看。', 'mkdir ops && touch ops/file.txt && echo hello > ops/file.txt && cat ops/file.txt && rm ops/file.txt', '["mkdir ops","touch ops/file.txt","cat ops/file.txt","rm ops/file.txt"]', '["pwd","ls","mkdir"]', '["ls"]', 100, 'BEGINNER', 1),
(1, '用户和用户组管理', '掌握 whoami/id/groups/su 等用户相关命令。', '查看当前用户身份，并切换到 operator 用户观察权限差异。', '最小权限原则是医疗信息安全的基石，理解用户与组很关键。', '当前登录用户为 medops（sudo 组），系统还有 operator 普通用户。', '[]', '[]', '用 whoami 查看当前用户，用 id 查看 uid/gid，用 su operator 切换。', 'whoami && id && groups && su operator && whoami && exit', '["whoami","id","groups","su operator","su - operator"]', '["whoami","id","groups"]', '["whoami"]', 100, 'BEGINNER', 2),
(1, '文件权限故障排查', '修复文件权限，使普通用户可读取受保护文件。', '将 /opt/his/config.txt 权限修正为 644，使所有用户可读。', '配置文件被错误设置为仅 root 可读（0600），导致应用启动时读取失败。', 'cat /opt/his/config.txt 提示 Permission denied。', '[{"op":"write_file","path":"/opt/his/config.txt","content":"db.password=secret123\n","owner":"root","mode":600}]', '[{"type":"file_mode","path":"/opt/his/config.txt","mode":"644"}]', '普通用户无权读取，需要 sudo 查看内容，再用 chmod 修正权限。', 'sudo cat /opt/his/config.txt && sudo chmod 644 /opt/his/config.txt && cat /opt/his/config.txt', '["sudo cat /opt/his/config.txt","chmod 644 /opt/his/config.txt","sudo chmod 644 /opt/his/config.txt"]', '["ls -l /opt/his/config.txt","cat /opt/his/config.txt","stat /opt/his/config.txt"]', '["cat /opt/his/config.txt","ls -l /opt/his/config.txt"]', 120, 'INTERMEDIATE', 3),
(1, '系统日志分析', '掌握查看系统与服务日志的方法。', '通过 journalctl 和日志文件定位 MySQL 服务的运行记录。', '日志是排障的第一手证据，学会按服务、按条数查看日志。', '系统运行正常，无异常日志。', '[]', '[]', 'journalctl -u mysql 查看服务日志，cat /var/log/mysql/error.log 查看错误日志。', 'journalctl -u mysql && cat /var/log/mysql/error.log && journalctl -u nginx', '["journalctl -u mysql","cat /var/log/mysql/error.log","journalctl -u nginx"]', '["journalctl","cat /var/log/syslog","tail /var/log/mysql/error.log"]', '["journalctl -u mysql"]', 100, 'BEGINNER', 4),
(1, 'CPU 高负载排查', '定位并终止占用 CPU 的异常进程。', '发现服务器 CPU 持续 90% 以上，定位并终止异常进程。', '监控告警显示 his-server CPU 使用率持续超过 90%。', 'top 显示一个名为 stress 的进程占用极高 CPU。', '[{"op":"spawn_process","command":"stress --cpu 4","cpu":95,"mem":10}]', '[{"type":"process","name":"stress","running":false}]', '用 top 或 ps aux 找到高 CPU 进程 PID，再用 kill 终止。', 'top 查看 PID → kill <PID> → top 确认 CPU 下降', '["kill","top","ps aux"]', '["top","ps aux","uptime"]', '["top","ps aux"]', 150, 'INTERMEDIATE', 5),
(1, '内存不足排查', '定位并终止占用大量内存的进程。', '发现内存被异常进程占满，定位并终止。', 'free -m 显示内存使用率接近 100%。', '存在一个 leaky-app 进程占用大量内存。', '[{"op":"spawn_process","command":"java -Xmx2g leaky-app","cpu":10,"mem":3000}]', '[{"type":"process","name":"leaky-app","running":false}]', '用 free -m 查看内存，用 ps aux 找到大内存进程，kill 终止。', 'free -m → ps aux 定位 leaky-app → kill <PID> → free -m 确认', '["kill","free -m","ps aux"]', '["free -m","top","ps aux"]', '["free -m"]', 150, 'INTERMEDIATE', 6),
(1, '磁盘空间不足排查', '定位并清理占用磁盘的大文件。', '发现根分区磁盘使用率接近 100%，定位并删除大文件。', 'df -h 显示根分区使用率超过 95%。', '一个位于 /tmp/bigfile.dat 的大文件占满了磁盘。', '[{"op":"write_file","path":"/tmp/bigfile.dat","size_mb":49000}]', '[{"type":"file","path":"/tmp/bigfile.dat","exists":false}]', '用 df -h 查看使用率，用 du -sh 定位大文件，再 rm 删除。', 'df -h → du -sh /tmp/* → rm /tmp/bigfile.dat → df -h 确认', '["rm /tmp/bigfile.dat","rm bigfile.dat","df -h","du -sh"]', '["df -h","du -sh","ls -lh /tmp"]', '["df -h"]', 150, 'INTERMEDIATE', 7),
(1, 'Nginx 服务故障排查', '恢复停止的 Nginx 服务。', '发现 Web 服务无法访问，排查并恢复 Nginx。', '医院门户页面无法打开，用户反馈访问失败。', 'curl http://localhost 返回 Connection refused，Nginx 服务停止。', '[{"op":"stop_service","name":"nginx"}]', '[{"type":"service","name":"nginx","state":"active"},{"type":"port","port":80,"listening":true}]', '先 systemctl status nginx 查看状态，再用 systemctl start nginx 启动。', 'systemctl status nginx → systemctl start nginx → curl 验证', '["systemctl start nginx","service nginx start","systemctl restart nginx"]', '["systemctl status nginx","journalctl -u nginx","ss -tulnp","ps aux"]', '["systemctl status nginx","curl http://localhost"]', 150, 'INTERMEDIATE', 8),
(1, 'MySQL 服务故障排查', '恢复停止的 MySQL 数据库服务。', '发现数据库连接失败，排查并恢复 MySQL。', 'HIS 业务报数据库连接失败，初步判断 MySQL 异常。', 'systemctl status mysql 显示 inactive (dead)，3306 端口未监听。', '[{"op":"stop_service","name":"mysql"}]', '[{"type":"service","name":"mysql","state":"active"},{"type":"process","name":"mysqld","running":true},{"type":"port","port":3306,"listening":true}]', '先确认服务状态，再启动 MySQL，最后验证端口监听。', 'systemctl status mysql → systemctl start mysql → ss -tulnp 验证 3306', '["systemctl start mysql","service mysql start","systemctl restart mysql"]', '["systemctl status mysql","journalctl -u mysql","ss -tulnp","ps aux"]', '["systemctl status mysql","ss -tulnp","systemctl is-active mysql"]', 150, 'INTERMEDIATE', 9),
(1, 'HIS 应用无法连接数据库', '恢复 MySQL 使 HIS 业务系统恢复正常。', 'MySQL 停止导致 HIS 服务降级，恢复数据库并验证 HIS 恢复。', 'HIS 页面报 500 错误，日志显示 database connection refused。', 'HIS 服务显示 degraded，依赖的 MySQL 已停止。', '[{"op":"stop_service","name":"mysql"}]', '[{"type":"service","name":"mysql","state":"active"},{"type":"service_health","name":"his-service","health":"healthy"}]', 'HIS 依赖 MySQL：先恢复 MySQL，再观察 his-service 健康状态。', 'journalctl -u his-service 定位 → systemctl start mysql → systemctl status his-service 验证', '["systemctl start mysql","service mysql start"]', '["curl http://localhost:8080","systemctl status his-service","systemctl status mysql","journalctl -u his-service"]', '["systemctl status his-service","curl http://localhost:8080","systemctl status mysql"]', 200, 'ADVANCED', 10),
(1, 'Java 进程异常排查', '恢复异常的 Java 运行时进程。', '发现 Java 进程异常退出，排查并恢复。', 'HIS 应用依赖的 Java 运行时进程崩溃。', 'ps aux 中找不到 java 进程。', '[{"op":"stop_service","name":"java"}]', '[{"type":"service","name":"java","state":"active"},{"type":"process","name":"java","running":true}]', '用 ps aux 确认 java 进程缺失，用 systemctl start java 恢复。', 'ps aux → systemctl status java → systemctl start java → ps aux 验证', '["systemctl start java","service java start"]', '["ps aux","systemctl status java","journalctl -u java"]', '["ps aux","systemctl status java"]', 150, 'INTERMEDIATE', 11),
(2, 'LIS 接口服务异常', '恢复 LIS 检验数据接口服务。', '发现检验数据接口服务停止，排查并恢复。', '检验数据无法正常交换，LIS 接口服务异常。', 'interface-service 停止，8082 端口未监听，lis-service 降级。', '[{"op":"stop_service","name":"interface-service"}]', '[{"type":"service","name":"interface-service","state":"active"},{"type":"service_health","name":"lis-service","health":"healthy"}]', '先查 interface-service 状态，再启动，最后验证 lis-service 恢复。', 'systemctl status interface-service → systemctl start interface-service → systemctl status lis-service', '["systemctl start interface-service"]', '["systemctl status interface-service","journalctl -u interface-service","ss -tulnp"]', '["systemctl status interface-service","systemctl status lis-service"]', 150, 'INTERMEDIATE', 1),
(3, 'PACS 影像存储空间异常', '清理 PACS 影像存储空间的异常大文件。', '发现影像存储空间不足，定位并清理异常大文件。', 'PACS 存储空间告警，影像写入失败。', '/opt/images 下存在一个异常大文件 large-study.dat。', '[{"op":"write_file","path":"/opt/images/large-study.dat","size_mb":490000}]', '[{"type":"file","path":"/opt/images/large-study.dat","exists":false}]', 'df -h 查看空间，du -sh /opt/images 定位，rm 删除异常文件。', 'df -h → du -sh /opt/images → rm /opt/images/large-study.dat → df -h 验证', '["rm /opt/images/large-study.dat","rm large-study.dat"]', '["df -h","du -sh /opt/images","du -sh"]', '["df -h"]', 150, 'INTERMEDIATE', 1),
(1, '网络连接故障排查', '恢复 Nginx 使 HTTP 服务重新可达。', '发现 HTTP 服务不可达，用网络命令排查并恢复。', 'HIS 门户 HTTP 访问失败，疑似网络或服务问题。', 'curl 访问 localhost 失败，80 端口未监听。', '[{"op":"stop_service","name":"nginx"}]', '[{"type":"service","name":"nginx","state":"active"},{"type":"port","port":80,"listening":true}]', '用 ping/curl/ss/netstat 排查，再用 systemctl start nginx 恢复。', 'curl http://localhost → ss -tulnp → systemctl start nginx → curl 验证', '["systemctl start nginx"]', '["ping his-server","curl http://localhost","ss -tulnp","netstat -tulnp","nslookup his-server"]', '["curl http://localhost","ss -tulnp"]', 150, 'INTERMEDIATE', 12),
(1, '医疗业务系统综合故障排查', '同时恢复 MySQL 与 Nginx，使 HIS 业务全面恢复。', 'MySQL 与 Nginx 同时停止，逐项恢复并验证 HIS 业务恢复。', '医院 HIS 业务大面积不可用，多个服务异常。', 'MySQL 与 Nginx 均已停止，HIS 服务降级。', '[{"op":"stop_service","name":"mysql"},{"op":"stop_service","name":"nginx"}]', '[{"type":"service","name":"mysql","state":"active"},{"type":"service","name":"nginx","state":"active"},{"type":"service_health","name":"his-service","health":"healthy"}]', '先恢复 MySQL，再恢复 Nginx，最后验证 his-service 健康状态。', 'systemctl start mysql → systemctl start nginx → systemctl status his-service 验证', '["systemctl start mysql","systemctl start nginx","service mysql start","service nginx start"]', '["systemctl status mysql","systemctl status nginx","journalctl -u mysql","ss -tulnp"]', '["systemctl status mysql","systemctl status nginx","systemctl status his-service"]', 250, 'ADVANCED', 13);
