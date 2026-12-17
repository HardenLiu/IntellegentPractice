-- =====================================================================
-- MedOps Lab V1.0：网络/MySQL/Java/Docker/虚拟医院实验 + 运维平台（工单/监控/审计）
-- 说明：增量迁移，不修改历史迁移。所有医疗数据均为虚构教学数据。
-- =====================================================================

-- 1. 新增实验环境（ID 沿用自增：his=1 lis=2 pacs=3，以下依次为 4~8）
INSERT INTO lab_environment (name, code, type, description, hostname, ip, os, cpu, memory_mb, disk_mb) VALUES
('MySQL 数据库服务器', 'mysql-server', 'MYSQL', '数据库实验室：独立训练数据库，练习建库建表、CRUD、JOIN 与授权。', 'mysql-server', '192.168.10.40', 'Ubuntu Server 24.04', 2, 4096, 40960),
('Java 应用服务器', 'java-server', 'JAVA', 'Java 应用运维实验室：JAR 部署、端口冲突、JVM 内存与 GC 分析。', 'java-server', '192.168.10.50', 'Ubuntu Server 24.04', 2, 4096, 40960),
('Docker 容器宿主机', 'docker-host', 'DOCKER', 'Docker 实验室：镜像、容器、网络、数据卷与容器故障排查。', 'docker-host', '192.168.10.60', 'Ubuntu Server 24.04', 4, 8192, 102400),
('虚拟医院核心环境', 'hospital', 'HOSPITAL', '虚拟医院：门诊/住院/检验/影像/药房等系统与网络拓扑，用于故障演练。', 'hospital-core', '192.168.10.70', 'Ubuntu Server 24.04', 8, 16384, 204800),
('网络实验室', 'network-lab', 'NETWORK', '网络运维实验室：IP/子网、连通性诊断、端口与服务故障排查。', 'network-lab', '192.168.20.1', 'Ubuntu Server 24.04', 2, 2048, 20480);

-- 2. 新增实验任务（environment_id 对应：4=mysql 5=java 6=docker 7=hospital 8=network）
-- 网络实验室
INSERT INTO lab_task (environment_id, title, description, objective, background, symptom, initial_state, target_state, hints, solution, expected_commands, diagnosis_commands, verify_commands, score, difficulty_level, sort_order) VALUES
(8, '网络连通性诊断', '掌握 ping / traceroute / nslookup 等网络诊断命令。', '使用 ping、traceroute、nslookup 检查网络连通性与 DNS 解析。', '网络排障的第一步是判断「通不通、哪里不通」，连通性诊断是基本功。', '网络当前正常，无故障注入。', '[]', '[]', '先 ping 网关，再 traceroute 跟踪路径，用 nslookup 验证 DNS。', 'ping 192.168.20.1 && traceroute 192.168.20.12 && nslookup web-1', '["ping 192.168.20.1","ping 192.168.20.12","traceroute","nslookup web-1"]', '["ping","traceroute","nslookup","ip addr"]', '["ping 192.168.20.1"]', 100, 'BEGINNER', 1),
(8, '端口监听与服务连通性', '定位并恢复停止的 Web 服务端口。', '发现 8080 端口无法访问，排查并恢复 web 服务。', '业务系统无法访问，监控显示 8080 端口无监听。', 'curl http://localhost:8080 返回 Connection refused。', '[{"op":"stop_service","name":"web"}]', '[{"type":"service","name":"web","state":"active"},{"type":"port","port":8080,"listening":true}]', '用 ss -tlnp 查看监听端口，用 systemctl status web 查看状态，再启动服务。', 'ss -tlnp → systemctl status web → systemctl start web → ss -tlnp 验证', '["systemctl start web","service web start"]', '["ss -tlnp","systemctl status web","netstat -anp","curl http://localhost:8080"]', '["ss -tlnp","systemctl status web"]', 150, 'INTERMEDIATE', 2);

-- MySQL 实验室
INSERT INTO lab_task (environment_id, title, description, objective, background, symptom, initial_state, target_state, hints, solution, expected_commands, diagnosis_commands, verify_commands, score, difficulty_level, sort_order) VALUES
(4, '数据库与表创建', '掌握 CREATE DATABASE / CREATE TABLE 语句。', '创建 clinic 数据库，并在其中创建 doctors 表。', '医院新开一家诊所，需要独立的数据库与医生信息表。', '当前仅存在 hospital 与 his 两个库。', '[]', '[{"type":"mysql_database","name":"clinic","exists":true},{"type":"mysql_table","database":"clinic","name":"doctors","exists":true}]', '使用 mysql -e 执行 CREATE DATABASE 与 CREATE TABLE。', 'mysql -e "CREATE DATABASE clinic" && mysql -e "USE clinic; CREATE TABLE doctors (id int, name varchar(64), dept varchar(64))"', '["CREATE DATABASE clinic","CREATE TABLE doctors"]', '["SHOW DATABASES","USE clinic","SHOW TABLES"]', '["SHOW TABLES"]', 100, 'BEGINNER', 1),
(4, '数据查询与 JOIN', '掌握 INSERT / SELECT / JOIN 多表关联查询。', '向 patients 表插入一名新患者，并用 JOIN 查询其挂号信息。', '门诊患者信息与挂号记录分表存储，需要关联查询。', 'patients 与 orders 表已存在，通过 patient_id 关联。', '[]', '[{"type":"mysql_row","database":"hospital","table":"patients","column":"name","value":"赵六","exists":true}]', '先 INSERT 新患者，再用 SELECT ... JOIN ... ON 关联 orders 表查询。', 'mysql -e "INSERT INTO patients (id,name,age,department) VALUES (4,''赵六'',50,''内科'')" && mysql -e "SELECT p.name,o.doctor,o.status FROM patients p JOIN orders o ON p.id=o.patient_id"', '["INSERT INTO patients","SELECT","JOIN"]', '["SELECT","SHOW TABLES"]', '["SELECT * FROM patients"]', 120, 'INTERMEDIATE', 2),
(4, '用户与授权管理', '掌握 GRANT 用户授权语句。', '为业务账号创建数据库访问权限。', '应用连接数据库需要独立账号与最小权限，避免 root 直连。', '当前仅 root 与默认用户。', '[]', '[{"type":"mysql_database","name":"hospital","exists":true}]', '使用 GRANT 语句为应用账号授权。', 'mysql -e "GRANT ALL ON hospital.* TO ''app_user''@''%''"', '["GRANT ALL","GRANT SELECT"]', '["SHOW DATABASES"]', '["SHOW DATABASES"]', 120, 'INTERMEDIATE', 3),
(4, '数据库连接故障排查', '定位并恢复停止的 MySQL 服务。', '发现业务无法连接数据库，排查并恢复 MySQL 服务。', '应用报错「Connection refused」，怀疑数据库服务异常。', 'systemctl status mysql 显示服务已停止。', '[{"op":"stop_service","name":"mysql"}]', '[{"type":"service","name":"mysql","state":"active"},{"type":"port","port":3306,"listening":true}]', '检查 mysql 服务状态与 3306 端口，恢复服务。', 'systemctl status mysql → systemctl start mysql → ss -tlnp 验证 3306', '["systemctl start mysql","service mysql start"]', '["systemctl status mysql","ss -tlnp","journalctl -u mysql"]', '["systemctl status mysql","ss -tlnp"]', 150, 'INTERMEDIATE', 4);

-- Java 实验室
INSERT INTO lab_task (environment_id, title, description, objective, background, symptom, initial_state, target_state, hints, solution, expected_commands, diagnosis_commands, verify_commands, score, difficulty_level, sort_order) VALUES
(5, 'JAR 部署与启动', '掌握 java -jar 启动 Spring Boot 应用。', '启动 /opt/app/his-app.jar 业务应用并验证进程。', '医院应用升级后需要重新部署启动。', '应用尚未启动，8080 端口无监听。', '[{"op":"stop_service","name":"his-app"}]', '[{"type":"process","name":"his-app","running":true}]', '使用 java -jar 启动应用，用 jps 或 ps 查看进程。', 'java -jar /opt/app/his-app.jar && jps', '["java -jar","jps","ps aux"]', '["ps aux","jps","ls /opt/app"]', '["jps","ps aux"]', 100, 'BEGINNER', 1),
(5, '端口冲突排查', '定位并终止占用端口的进程。', '发现 8080 端口被占用导致应用无法启动，定位并释放端口。', '新部署应用启动失败，日志提示「Port 8080 was already in use」。', '一个残留进程占用了 8080 端口。', '[{"op":"spawn_process","command":"java -jar old-app.jar","cpu":10,"mem":300}]', '[{"type":"port","port":8080,"listening":true},{"type":"process","name":"his-app","running":true}]', '用 ss -tlnp 找到占用端口的 PID，kill 后再启动应用。', 'ss -tlnp | grep 8080 → kill <PID> → java -jar /opt/app/his-app.jar', '["kill","java -jar","ss -tlnp"]', '["ss -tlnp","netstat -anp","jps"]', '["ss -tlnp"]', 150, 'INTERMEDIATE', 2),
(5, 'JVM 内存与 GC 分析', '掌握 jstat / jmap / jstack 分析 JVM。', '使用 jstat、jmap、jstack 查看 JVM 内存、堆与线程状态。', '应用运行缓慢，需要分析 JVM 内存与 GC 情况。', '应用正常运行，无故障。', '[]', '[]', '先 jps 找到 PID，再用 jstat -gc、jmap -heap、jstack 分析。', 'jps → jstat -gc <PID> → jmap -heap <PID> → jstack <PID>', '["jps","jstat","jmap","jstack"]', '["jps","jstat","jmap","jstack"]', '["jps"]', 120, 'INTERMEDIATE', 3);

-- Docker 实验室
INSERT INTO lab_task (environment_id, title, description, objective, background, symptom, initial_state, target_state, hints, solution, expected_commands, diagnosis_commands, verify_commands, score, difficulty_level, sort_order) VALUES
(6, '容器与镜像基础', '掌握 docker ps / docker images 等基础命令。', '查看运行中的容器与本地镜像，理解容器状态。', '容器化是医院应用部署的主流方式，先熟悉基础命令。', '宿主机已有若干运行中的容器。', '[]', '[]', '用 docker ps 查看容器，docker images 查看镜像，docker inspect 查看详情。', 'docker ps && docker images && docker inspect web', '["docker ps","docker images","docker inspect"]', '["docker ps","docker images"]', '["docker ps"]', 100, 'BEGINNER', 1),
(6, '容器启动与故障排查', '恢复停止的容器服务。', '发现业务容器 web 已停止，排查并重新启动。', '医院门户容器异常停止，访问失败。', 'docker ps -a 显示 web 容器状态为 Exited。', '[{"op":"docker_stop","name":"web"}]', '[{"type":"docker_container","name":"web","running":true}]', '用 docker ps -a 查看状态，docker logs 查看日志，docker start 启动。', 'docker ps -a → docker logs web → docker start web → docker ps 验证', '["docker start web","docker restart web"]', '["docker ps -a","docker logs web","docker inspect web"]', '["docker ps"]', 150, 'INTERMEDIATE', 2),
(6, '容器日志与资源监控', '掌握 docker logs / docker stats 排障。', '查看容器日志与资源占用，定位异常容器。', '监控显示宿主机资源占用升高，需要定位容器。', '容器运行正常，无故障。', '[]', '[]', '用 docker logs 查看日志，docker stats 查看资源占用。', 'docker logs web && docker stats --no-stream', '["docker logs","docker stats"]', '["docker logs","docker stats","docker ps"]', '["docker logs web"]', 120, 'INTERMEDIATE', 3),
(6, 'Docker 网络与数据卷', '掌握 docker network / docker volume。', '查看并理解容器网络与数据卷配置。', '容器间通信依赖网络，数据持久化依赖数据卷。', '宿主机已有 bridge 网络与 db-data 数据卷。', '[]', '[]', '用 docker network ls 查看网络，docker volume ls 查看数据卷。', 'docker network ls && docker volume ls', '["docker network","docker volume"]', '["docker network ls","docker volume ls"]', '["docker network ls"]', 120, 'INTERMEDIATE', 4);

-- 虚拟医院故障演练
INSERT INTO lab_task (environment_id, title, description, objective, background, symptom, initial_state, target_state, hints, solution, expected_commands, diagnosis_commands, verify_commands, score, difficulty_level, sort_order) VALUES
(7, 'HIS 系统无法访问', '恢复停止的 HIS 门诊住院系统。', '发现 HIS 系统无法访问，排查并恢复 his-service。', '医生工作站反馈 HIS 页面打不开，影响门诊挂号。', 'curl http://localhost:8080 返回 Connection refused。', '[{"op":"stop_service","name":"his-service"}]', '[{"type":"service","name":"his-service","state":"active"},{"type":"port","port":8080,"listening":true}]', '检查 his-service 服务状态与 8080 端口，恢复服务。', 'systemctl status his-service → systemctl start his-service → curl 验证', '["systemctl start his-service"]', '["systemctl status his-service","ss -tlnp","journalctl -u his-service"]', '["systemctl status his-service","curl http://localhost:8080"]', 200, 'INTERMEDIATE', 1),
(7, '数据库连接失败', '恢复核心数据库并让业务系统恢复健康。', '发现 HIS 报数据库连接失败，排查并恢复 MySQL。', 'HIS 应用日志报「Cannot connect to database」，MySQL 服务异常。', 'his-service 状态降级为 degraded:mysql，MySQL 已停止。', '[{"op":"stop_service","name":"mysql"}]', '[{"type":"service","name":"mysql","state":"active"},{"type":"service_health","name":"his-service","health":"healthy"}]', '先恢复 MySQL 服务，再检查 his-service 是否恢复健康。', 'systemctl status mysql → systemctl start mysql → systemctl status his-service', '["systemctl start mysql"]', '["systemctl status mysql","systemctl status his-service","journalctl -u mysql"]', '["systemctl status mysql","systemctl status his-service"]', 200, 'INTERMEDIATE', 2),
(7, '门户网关访问异常', '恢复停止的 Nginx 门户网关。', '发现医院门户无法访问，排查并恢复 Nginx。', '外网用户反馈医院门户打不开。', 'curl http://localhost 返回 Connection refused，nginx 服务停止。', '[{"op":"stop_service","name":"nginx"}]', '[{"type":"service","name":"nginx","state":"active"},{"type":"port","port":80,"listening":true}]', '检查 nginx 服务与 80 端口，恢复服务。', 'systemctl status nginx → systemctl start nginx → curl http://localhost', '["systemctl start nginx"]', '["systemctl status nginx","ss -tlnp","journalctl -u nginx"]', '["systemctl status nginx","curl http://localhost"]', 200, 'INTERMEDIATE', 3),
(7, '医院网络中断', '恢复停止的边界防火墙，恢复网络连通。', '发现医院内网与外部网络中断，排查并恢复防火墙。', '院区网络中断，无法访问外部网络与业务系统。', 'firewall 服务停止，网络拓扑中防火墙设备 DOWN。', '[{"op":"stop_service","name":"firewall"},{"op":"device_down","name":"firewall"}]', '[{"type":"service","name":"firewall","state":"active"},{"type":"topology_device","name":"firewall","status":"UP"}]', '检查防火墙服务状态，恢复防火墙服务。', 'systemctl status firewall → systemctl start firewall', '["systemctl start firewall"]', '["systemctl status firewall","ping 192.168.10.1"]', '["systemctl status firewall"]', 200, 'INTERMEDIATE', 4),
(7, '磁盘空间不足', '定位并清理占满磁盘的大文件。', '发现根分区磁盘使用率告警，定位并删除大文件。', '监控告警：磁盘使用率超过 95%。', '一个日志归档文件占满了磁盘空间。', '[{"op":"write_file","path":"/tmp/his-archive.log","size_mb":180000}]', '[{"type":"file","path":"/tmp/his-archive.log","exists":false}]', '用 df -h 查看使用率，du -sh 定位大文件，rm 删除。', 'df -h → du -sh /tmp/* → rm /tmp/his-archive.log → df -h 验证', '["rm /tmp/his-archive.log","rm his-archive.log","df -h","du -sh"]', '["df -h","du -sh","ls -lh /tmp"]', '["df -h"]', 200, 'INTERMEDIATE', 5),
(7, 'Java 服务崩溃', '定位并终止失控进程，恢复业务服务。', '发现业务响应异常，定位失控 Java 进程并恢复。', 'HIS 服务频繁重启，存在失控的 Java 进程。', '一个占用大量 CPU 的失控 Java 进程导致系统响应缓慢。', '[{"op":"spawn_process","command":"java -Xmx4g runaway-service","cpu":92,"mem":3000}]', '[{"type":"process","name":"runaway-service","running":false}]', '用 top 或 ps 找到高 CPU 进程，kill 终止。', 'top → 找到 runaway-service 的 PID → kill <PID> → top 确认', '["kill","top","ps aux"]', '["top","ps aux","uptime"]', '["top","ps aux"]', 200, 'INTERMEDIATE', 6),
(7, '日志暴增', '定位并终止产生大量日志的进程。', '发现磁盘与日志异常增长，定位并终止日志暴增进程。', '监控发现 /var/log 目录快速增长。', '一个故障进程持续向日志写入大量错误。', '[{"op":"spawn_process","command":"faulty-logger --loop","cpu":20,"mem":80}]', '[{"type":"process","name":"faulty-logger","running":false}]', '用 ps 找到日志进程，kill 终止，再清理异常日志。', 'ps aux | grep faulty-logger → kill <PID>', '["kill","ps aux","grep"]', '["ps aux","du -sh /var/log","journalctl"]', '["ps aux"]', 200, 'ADVANCED', 7),
(7, '医疗系统响应缓慢', '定位高负载进程并恢复系统性能。', '发现 HIS 响应缓慢，定位 CPU 高负载进程并恢复。', '门诊窗口反馈系统卡顿，缴费排队严重。', '一个 stress 进程占用大量 CPU，导致整体响应缓慢。', '[{"op":"spawn_process","command":"stress --cpu 8","cpu":95,"mem":10}]', '[{"type":"process","name":"stress","running":false}]', '用 top 定位高 CPU 进程，kill 终止，观察 CPU 恢复。', 'top → kill <PID> → top 确认 CPU 下降', '["kill","top","ps aux"]', '["top","uptime","ps aux"]', '["top","uptime"]', 200, 'INTERMEDIATE', 8);

-- 3. 运维工单表
CREATE TABLE ticket (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_no   VARCHAR(32)  NOT NULL,
    title       VARCHAR(255) NOT NULL,
    category    VARCHAR(64)  NOT NULL,
    priority    VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM',
    status      VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    description TEXT,
    solution    TEXT,
    creator_id  BIGINT       NOT NULL,
    assignee_id BIGINT,
    resolved_at DATETIME,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted     TINYINT      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_ticket_no ON ticket (ticket_no);
CREATE INDEX idx_ticket_creator ON ticket (creator_id);

-- 4. 监控告警规则与告警历史
CREATE TABLE monitoring_alert_rule (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(128) NOT NULL,
    metric     VARCHAR(32)  NOT NULL,
    operator   VARCHAR(8)   NOT NULL,
    threshold  DOUBLE       NOT NULL,
    severity   VARCHAR(16)  NOT NULL DEFAULT 'WARNING',
    target     VARCHAR(64),
    enabled    TINYINT      NOT NULL DEFAULT 1,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted    TINYINT      NOT NULL DEFAULT 0
);

CREATE TABLE monitoring_alert (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    rule_id     BIGINT,
    metric      VARCHAR(32) NOT NULL,
    target      VARCHAR(64),
    metric_value DOUBLE,
    message     VARCHAR(255),
    severity    VARCHAR(16) NOT NULL DEFAULT 'WARNING',
    status      VARCHAR(16) NOT NULL DEFAULT 'FIRING',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at DATETIME
);
CREATE INDEX idx_alert_metric ON monitoring_alert (metric);

-- 5. 操作审计日志
CREATE TABLE operation_log (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT,
    username   VARCHAR(64),
    module     VARCHAR(32),
    action     VARCHAR(64),
    detail     TEXT,
    ip         VARCHAR(64),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_operation_log_user ON operation_log (user_id);

-- 6. 监控告警规则种子
INSERT INTO monitoring_alert_rule (name, metric, operator, threshold, severity, target, enabled) VALUES
('CPU 使用率过高', 'CPU', '>', 90, 'CRITICAL', NULL, 1),
('内存使用率过高', 'MEMORY', '>', 85, 'WARNING', NULL, 1),
('磁盘使用率过高', 'DISK', '>', 90, 'CRITICAL', NULL, 1),
('服务停止', 'SERVICE', '==', 0, 'CRITICAL', NULL, 1);

-- 7. 智慧医疗知识库内容（模块 16~21）
INSERT INTO knowledge_point (module_id, title, content, category, difficulty_level, tags, sort_order) VALUES
(16, 'HIS 医院信息系统概述', 'HIS（Hospital Information System）是医院信息化的核心，覆盖门诊挂号、收费、住院、医嘱、药房等业务流程。\n\n- 门诊系统：挂号、分诊、收费\n- 住院系统：入出院、床位、医嘱、护理\n- 药房系统：药品库存、发药、盘点\n\n运维重点：HIS 是 7×24 核心业务，故障影响面大，需重点关注数据库可用性与高峰期性能。', 'MEDICAL', 'BEGINNER', 'HIS,医院信息化', 1),
(16, 'EMR 电子病历系统', 'EMR（Electronic Medical Record）记录患者诊疗全过程数据，是医疗信息化的数据核心。\n\n- 结构化病历：主诉、现病史、诊断、医嘱\n- 病历质控：时限、完整性、签名\n- 与 HIS、LIS、PACS 深度集成\n\n运维重点：EMR 数据量大、读写频繁，数据库与存储容量规划尤为关键。', 'MEDICAL', 'BEGINNER', 'EMR,电子病历', 2),
(17, 'LIS 检验信息系统', 'LIS（Laboratory Information System）管理检验标本、检验仪器与检验报告。\n\n- 标本流转：采集、送检、上机、审核\n- 检验仪器对接（双向通讯）\n- 检验报告发布与危急值提醒\n\n运维重点：LIS 与检验仪器通过接口服务（interface-service）实时对接，接口中断会导致标本积压。', 'MEDICAL', 'BEGINNER', 'LIS,检验', 1),
(17, 'PACS 医学影像系统', 'PACS（Picture Archiving and Communication System）负责医学影像的采集、存储、传输与调阅。\n\n- DICOM 标准：影像设备间传输协议\n- 影像存储：海量数据，容量规划重要\n- 调阅终端：医生工作站在线阅片\n\n运维重点：PACS 存储增长快、带宽占用高，存储服务（storage-service）故障会直接影响影像调阅。', 'MEDICAL', 'BEGINNER', 'PACS,DICOM,影像', 2),
(17, 'RIS 放射信息系统', 'RIS（Radiology Information System）管理放射科的预约、登记、报告与工作量统计。\n\n- 检查预约与登记\n- 报告书写与审核\n- 与 PACS 联动完成影像检查闭环\n\n运维重点：RIS 依赖 PACS 影像服务，PACS 故障会导致 RIS 无法完成报告。', 'MEDICAL', 'INTERMEDIATE', 'RIS,放射', 3),
(18, 'HL7 医疗数据交换标准', 'HL7（Health Level 7）是医疗信息系统间交换临床与管理数据的标准协议。\n\n- HL7 v2：消息制，常见 ADT（患者入出转）、ORM（医嘱）消息\n- HL7 v3/FHIR：基于模型与 REST 的现代标准\n- 集成平台：路由、转换、映射各系统消息\n\n运维重点：集成平台是系统间消息中枢，消息堆积或转换失败会导致数据不同步。', 'MEDICAL', 'INTERMEDIATE', 'HL7,FHIR,集成', 1),
(18, '医院网络架构', '医院网络通常采用「核心-汇聚-接入」三层架构，并按业务划分 VLAN。\n\n- 核心层：核心交换机、防火墙、边界网关\n- 汇聚层：楼宇/科室汇聚\n- 接入层：终端接入\n\n安全域划分：内网业务区、服务器区、DMZ、医疗设备专网。运维重点：跨域访问需经过防火墙策略，防火墙故障会导致跨域业务中断。', 'MEDICAL', 'INTERMEDIATE', '网络架构,VLAN', 2),
(19, '医疗数据安全与脱敏', '医疗数据属于敏感个人信息，需分类分级保护。\n\n- 数据分类：患者信息、诊疗数据、检验影像\n- 脱敏技术：替换、掩码、假名化\n- 访问控制：最小权限、审计\n\n运维重点：开发测试环境必须使用脱敏数据，禁止直接使用真实患者数据。', 'SECURITY', 'INTERMEDIATE', '数据安全,脱敏', 1),
(20, '等级保护 2.0 要求', '网络安全等级保护 2.0 对医疗行业提出明确要求。\n\n- 定级备案：核心业务系统通常定级三级\n- 安全技术：边界防护、访问控制、入侵防范、审计\n- 安全管理：制度、人员、运维\n\n运维重点：等保要求系统日志至少保存 6 个月，需规划日志存储。', 'SECURITY', 'INTERMEDIATE', '等保,合规', 1),
(21, '应急响应流程', '安全事件应急响应遵循 PDCA 闭环：\n\n1. 准备：预案、工具、人员\n2. 检测与分析：发现并定位事件\n3. 遏制、根除与恢复\n4. 复盘与改进\n\n运维重点：故障演练（如医院业务中断）是检验应急响应能力的重要手段。', 'SECURITY', 'INTERMEDIATE', '应急响应,演练', 1);

-- 8. 面试题扩充（多种题型）
INSERT INTO interview_question (category, type, question, options, answer, analysis, difficulty_level, tags) VALUES
('LINUX', 'SINGLE', '查看系统内存使用情况的命令是？', '["A. df -h","B. free -m","C. du -sh","D. lsblk"]', 'B', 'free -m 查看内存；df 查看磁盘；du 查看目录大小；lsblk 查看块设备。', 'BEGINNER', '内存,free'),
('LINUX', 'MULTIPLE', '以下哪些命令可以查看进程信息？', '["A. ps aux","B. top","C. free -m","D. systemctl list-units"]', 'A,B', 'ps aux 与 top 均可查看进程；free 查看内存；systemctl list-units 查看服务单元。', 'BEGINNER', '进程,ps,top'),
('LINUX', 'JUDGE', 'kill -9 是优雅终止进程的正确方式。', '["正确","错误"]', '错误', 'kill -9 强制终止，进程无法清理资源；应优先使用 kill（SIGTERM）优雅终止。', 'INTERMEDIATE', 'kill,信号'),
('NETWORK', 'SINGLE', '用于检测目标主机网络连通性的命令是？', '["A. nslookup","B. ping","C. netstat","D. route"]', 'B', 'ping 检测连通性；nslookup 解析域名；netstat/ss 查看端口；route 查看路由。', 'BEGINNER', 'ping,连通性'),
('NETWORK', 'JUDGE', 'TCP 三次握手中，客户端首先发送的是 ACK 包。', '["正确","错误"]', '错误', '客户端首先发送 SYN 包，服务端回复 SYN+ACK，客户端再发送 ACK。', 'BEGINNER', 'TCP,握手'),
('MYSQL', 'SINGLE', '用于查询表结构的语句是？', '["A. SHOW TABLES","B. DESCRIBE table","C. SELECT *","D. USE db"]', 'B', 'DESCRIBE（或 DESC）查看表结构；SHOW TABLES 列出表；SELECT 查询数据。', 'BEGINNER', 'MySQL,表结构'),
('MYSQL', 'MULTIPLE', '以下哪些是 MySQL 事务的 ACID 特性？', '["A. 原子性","B. 一致性","C. 隔离性","D. 持久性"]', 'A,B,C,D', 'ACID 即原子性(Atomicity)、一致性(Consistency)、隔离性(Isolation)、持久性(Durability)。', 'INTERMEDIATE', 'MySQL,事务'),
('JAVA', 'SINGLE', 'Java 应用 OOM 时，应优先排查什么？', '["A. 堆内存分配与内存泄漏","B. CPU 型号","C. 磁盘转速","D. 网卡速率"]', 'A', 'OOM 通常由堆内存不足或内存泄漏引起，需结合堆转储（jmap -dump）分析。', 'INTERMEDIATE', 'JVM,OOM'),
('JAVA', 'JUDGE', '频繁 Full GC 通常是应用健康的表现。', '["正确","错误"]', '错误', '频繁 Full GC 说明堆内存紧张或存在内存泄漏，需要优化。', 'INTERMEDIATE', 'JVM,GC'),
('DOCKER', 'SINGLE', '查看容器运行状态的命令是？', '["A. docker images","B. docker ps","C. docker build","D. docker volume"]', 'B', 'docker ps 查看容器；docker images 查看镜像；docker build 构建；docker volume 数据卷。', 'BEGINNER', 'Docker,容器'),
('DOCKER', 'SINGLE', '用于定义多容器编排的文件是？', '["A. Dockerfile","B. docker-compose.yml","C. package.json","D. nginx.conf"]', 'B', 'docker-compose.yml 定义多容器编排；Dockerfile 定义镜像构建。', 'BEGINNER', 'Docker,Compose'),
('MEDICAL', 'SINGLE', 'DICOM 标准主要用于？', '["A. 医学影像传输与存储","B. 数据库备份","C. 网络路由","D. 数据脱敏"]', 'A', 'DICOM 是医学影像设备间传输与存储的国际标准。', 'INTERMEDIATE', 'DICOM,PACS'),
('MEDICAL', 'MULTIPLE', '以下哪些属于医院信息系统的组成？', '["A. HIS","B. LIS","C. PACS","D. EMR"]', 'A,B,C,D', 'HIS、LIS、PACS、EMR 都是医院信息系统的核心组成部分。', 'BEGINNER', '医院信息化'),
('MEDICAL', 'SHORT', '简述医院 HIS 系统数据库连接失败的排查思路。', NULL, '先检查 MySQL 服务状态与 3306 端口监听，再查看应用连接配置与日志，确认网络连通性，最后检查数据库连接数是否耗尽。', '考察数据库故障排查的系统性思路，从服务、端口、配置、网络、连接数逐步定位。', 'INTERMEDIATE', '故障排查');

-- 9. 故障演练场景库（与医院环境故障任务对应，供后台管理与演练中心展示）
INSERT INTO simulation_scenario (name, code, category, background, business_impact, root_cause, diagnosis_steps, recovery_condition, scoring_rule, difficulty_level, initial_state, initial_logs) VALUES
('HIS 系统无法访问', 'his-unreachable', 'APPLICATION', '医生工作站反馈 HIS 页面打不开。', '门诊挂号与收费业务中断。', 'his-service 服务异常停止。', '检查服务状态与端口 → 恢复服务 → 验证。', 'his-service 恢复运行，8080 端口恢复监听。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'INTERMEDIATE', '[{"op":"stop_service","name":"his-service"}]', 'his-service 服务停止'),
('数据库连接失败', 'db-connection-fail', 'DATABASE', 'HIS 应用日志报无法连接数据库。', '核心业务数据读写中断。', 'MySQL 服务异常停止，his-service 降级。', '恢复 MySQL → 检查业务服务健康。', 'MySQL 恢复，his-service 恢复健康。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'INTERMEDIATE', '[{"op":"stop_service","name":"mysql"}]', 'mysqld 服务停止'),
('门户网关访问异常', 'gateway-down', 'NETWORK', '外网用户无法访问医院门户。', '门户访问中断。', 'Nginx 反向代理服务停止。', '检查 nginx 状态 → 恢复 → 验证 80 端口。', 'nginx 恢复运行，80 端口恢复监听。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'INTERMEDIATE', '[{"op":"stop_service","name":"nginx"}]', 'nginx 服务停止'),
('医院网络中断', 'network-outage', 'NETWORK', '院区网络与外部网络中断。', '跨域业务与外部访问中断。', '边界防火墙服务停止。', '检查防火墙状态 → 恢复 → 验证连通。', '防火墙恢复，网络拓扑设备恢复 UP。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'INTERMEDIATE', '[{"op":"stop_service","name":"firewall"},{"op":"device_down","name":"firewall"}]', '防火墙停止'),
('磁盘空间不足', 'disk-full', 'RESOURCE', '监控告警磁盘使用率超过 95%。', '系统写入失败，业务可能中断。', '日志归档文件占满磁盘。', 'df 定位 → du 定位大文件 → 清理。', '大文件被删除，磁盘空间释放。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'INTERMEDIATE', '[{"op":"write_file","path":"/tmp/his-archive.log","size_mb":180000}]', '磁盘告警'),
('Java 服务崩溃', 'java-crash', 'APPLICATION', '业务响应异常，存在失控 Java 进程。', '系统响应缓慢或不可用。', '失控 Java 进程占用大量资源。', '定位高负载进程 → 终止 → 验证。', '失控进程被终止。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'INTERMEDIATE', '[{"op":"spawn_process","command":"java -Xmx4g runaway-service","cpu":92,"mem":3000}]', '进程异常'),
('日志暴增', 'log-flood', 'APPLICATION', '日志目录快速增长，磁盘告警。', '磁盘被日志占满，可能影响业务。', '故障进程持续写入大量错误日志。', '定位日志进程 → 终止 → 清理日志。', '日志进程被终止。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'ADVANCED', '[{"op":"spawn_process","command":"faulty-logger --loop","cpu":20,"mem":80}]', '日志暴增'),
('医疗系统响应缓慢', 'slow-response', 'PERFORMANCE', '门诊窗口反馈系统卡顿。', '缴费排队严重，影响患者体验。', '高负载进程占用大量 CPU。', '定位高 CPU 进程 → 终止 → 验证。', '高负载进程被终止，CPU 恢复。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'INTERMEDIATE', '[{"op":"spawn_process","command":"stress --cpu 8","cpu":95,"mem":10}]', 'CPU 高负载'),
('Docker 容器异常', 'docker-container-down', 'CONTAINER', '医院门户容器异常停止。', '门户服务不可用。', '业务容器 web 停止运行。', '查看容器状态 → 查看日志 → 启动。', '容器 web 恢复运行。', '最终状态 + 处理操作 + 定位 + 验证综合评分。', 'INTERMEDIATE', '[{"op":"docker_stop","name":"web"}]', '容器停止');
