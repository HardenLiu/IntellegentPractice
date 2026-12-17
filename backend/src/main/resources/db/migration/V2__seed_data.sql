-- =====================================================================
-- MedOps Lab 种子数据 (V2)：学习路线 / 模块 / 知识点 / 面试题
-- 演示账户 admin 由应用启动时 DataInitializer 创建（BCrypt 加密）。
-- =====================================================================

-- ---------- 学习路线 ----------
INSERT INTO learning_path (id, name, code, description, category, difficulty_level, sort_order, icon, estimated_hours, status) VALUES
(1, 'Linux 系统运维基础', 'linux', '掌握 Linux 命令行、文件系统、进程、systemd 服务与日志排查，为医院服务器运维打下基础。', 'LINUX', 'BEGINNER', 1, 'terminal', 24, 1),
(2, '网络与协议基础', 'network', '学习 IP/子网、TCP/IP、DNS、端口与防火墙，理解医院内网与业务网络连通性排查。', 'NETWORK', 'BEGINNER', 2, 'network', 20, 1),
(3, 'MySQL 数据库运维', 'database', '掌握 SQL、索引、慢查询分析与备份恢复，保障 HIS/EMR 核心数据库稳定。', 'DATABASE', 'BEGINNER', 3, 'database', 28, 1),
(4, 'Java 应用运维', 'java', '理解 JVM 内存、GC 日志、Spring Boot 部署与 502/504 故障诊断。', 'JAVA', 'INTERMEDIATE', 4, 'java', 30, 1),
(5, 'Docker 容器化实战', 'docker', '学习镜像、容器、数据卷与 Compose，实现医院应用容器化部署与排障。', 'DOCKER', 'INTERMEDIATE', 5, 'docker', 26, 1),
(6, '智慧医疗信息化', 'medical', '掌握 HIS/EMR/LIS/PACS/RIS 系统架构、HL7/DICOM 与医院网络架构。', 'MEDICAL', 'INTERMEDIATE', 6, 'hospital', 32, 1),
(7, '安全运维与等保', 'security', '学习医疗数据安全、数据脱敏、等保要求与应急响应流程。', 'SECURITY', 'ADVANCED', 7, 'shield', 24, 1);

-- ---------- 学习模块 ----------
INSERT INTO learning_module (id, path_id, name, code, description, sort_order, estimated_minutes) VALUES
(1, 1, 'Linux 基础与文件系统', 'linux-basics', '常用命令与 Linux 文件系统层次结构（FHS）。', 1, 90),
(2, 1, '进程与系统资源', 'linux-process', '进程管理、CPU/内存监控与性能分析。', 2, 90),
(3, 1, 'systemd 服务与日志', 'linux-systemd', 'systemd 服务管理、journalctl 日志查询与故障排查。', 3, 90),
(4, 2, 'IP 地址与子网划分', 'net-ip', 'IP 编址、子网掩码与子网计算。', 1, 90),
(5, 2, 'TCP/IP 与 DNS 解析', 'net-tcpip', 'TCP 三次握手、DNS 解析流程与常见故障。', 2, 90),
(6, 2, '防火墙与端口检测', 'net-firewall', 'iptables/firewalld 规则、端口连通性检测。', 3, 90),
(7, 3, 'SQL 基础训练', 'db-sql', 'SELECT/INSERT/UPDATE/DELETE 与常用函数。', 1, 120),
(8, 3, '索引与慢查询分析', 'db-index', '索引原理、执行计划与慢 SQL 优化。', 2, 120),
(9, 3, '备份与恢复', 'db-backup', 'mysqldump 备份、恢复演练与容灾策略。', 3, 90),
(10, 4, 'JVM 内存管理', 'java-jvm', '堆/栈/元空间结构与 OOM 排查。', 1, 120),
(11, 4, 'GC 与日志分析', 'java-gc', 'GC 算法、GC 日志与调优。', 2, 120),
(12, 4, 'Spring Boot 部署', 'java-springboot', '打包部署、Nginx 反代与 502/504 诊断。', 3, 120),
(13, 5, 'Docker 基础', 'docker-basics', '镜像/容器/仓库核心概念与常用命令。', 1, 90),
(14, 5, 'Dockerfile 与镜像管理', 'docker-image', '编写 Dockerfile、多阶段构建与镜像优化。', 2, 90),
(15, 5, 'Compose 与网络', 'docker-compose', 'docker-compose 编排、网络与数据卷。', 3, 90),
(16, 6, 'HIS/EMR 医院信息系统', 'medical-his', '医院信息系统与电子病历的架构、流程与运维。', 1, 120),
(17, 6, 'PACS/RIS 影像系统', 'medical-pacs', '医学影像归档与放射信息系统的 DICOM 流程。', 2, 120),
(18, 6, '医疗集成与数据交换', 'medical-integration', 'HL7、集成平台与系统间数据交换。', 3, 120),
(19, 7, '医疗数据安全与脱敏', 'security-data', '数据分类分级、脱敏技术与访问控制。', 1, 120),
(20, 7, '等保基础', 'security-dengbao', '等级保护 2.0 要求与医疗行业落地。', 2, 120),
(21, 7, '应急响应', 'security-ir', '安全事件应急响应流程与复盘。', 3, 90);

-- ---------- 知识点（Linux 基础模块 + 若干网络/数据库示例） ----------
INSERT INTO knowledge_point (id, module_id, title, content, category, difficulty_level, tags, sort_order) VALUES
(1, 1, 'pwd 命令', 'pwd（print working directory）用于显示当前所在目录的绝对路径。\n\n常见用法：\n- pwd：输出当前工作目录\n- pwd -P：显示物理路径（解析符号链接后的真实路径）\n\n排查场景：登录服务器后先确认当前目录，避免在错误目录执行 rm 等危险操作。', 'LINUX', 'BEGINNER', '命令,目录', 1),
(2, 1, 'ls 命令', 'ls 用于列出目录内容。\n\n常用参数：\n- ls -l：长格式，显示权限、属主、大小、时间\n- ls -a：显示隐藏文件（. 开头）\n- ls -lh：以人类可读格式显示文件大小\n- ls -lt：按修改时间倒序排列\n\n排查场景：查看日志目录下最新生成的日志文件，常用 ls -lht /var/log | head。', 'LINUX', 'BEGINNER', '命令,文件', 2),
(3, 1, 'cd 命令', 'cd（change directory）用于切换工作目录。\n\n- cd /path：进入绝对路径\n- cd ..：返回上级目录\n- cd -：返回上一次所在目录\n- cd ~：返回家目录\n\n小技巧：cd 是 shell 内建命令，频繁切换目录时可用 pushd/popd 维护目录栈。', 'LINUX', 'BEGINNER', '命令,目录', 3),
(4, 1, 'Linux 文件系统层次结构（FHS）', 'FHS 规范定义了 Linux 目录结构：\n\n- /bin、/sbin：基础命令与系统管理命令\n- /etc：系统配置文件\n- /var：可变数据（日志 /var/log、数据 /var/lib）\n- /usr：用户程序与库\n- /tmp：临时文件\n- /home：普通用户家目录\n- /proc、/sys：内核虚拟文件系统（进程与设备信息）\n\n运维重点：磁盘满常发生在 /var/log、/tmp 或数据目录，排查时用 df -h 定位。', 'LINUX', 'BEGINNER', '文件系统,FHS', 4),
(5, 1, '文件权限与 chmod', 'Linux 文件权限由 9 位组成：属主/属组/其他 各 rwx。\n\n- 数字表示：r=4, w=2, x=1\n- chmod 755 file：属主读写执行，属组/其他读执行\n- chmod -R 递归修改目录\n\n常见错误：权限过大（777）导致安全风险；权限过小导致应用无法读取配置。排查时用 ls -l 核对属主与权限。', 'LINUX', 'BEGINNER', '权限,chmod', 5),
(6, 4, 'IP 地址分类与子网掩码', 'IPv4 地址 = 网络位 + 主机位。子网掩码决定网络位长度。\n\n- A 类：/8，B 类：/16，C 类：/24\n- 私有地址段：10.0.0.0/8、172.16.0.0/12、192.168.0.0/16\n\n子网计算：/24 可用主机 = 2^8 - 2 = 254。医院内网常按科室划分 VLAN 与子网。', 'NETWORK', 'BEGINNER', 'IP,子网', 1),
(7, 5, 'TCP 三次握手', 'TCP 建立连接需三次握手：\n1. 客户端发送 SYN\n2. 服务端回复 SYN+ACK\n3. 客户端发送 ACK\n\n排查场景：用 ss -tn 查看连接状态，大量 SYN-SENT 说明连接建立失败，常见于防火墙拦截或服务未监听。', 'NETWORK', 'BEGINNER', 'TCP,握手', 1),
(8, 7, 'SELECT 查询基础', 'SELECT 用于从表中检索数据：\n\nSELECT 字段列表 FROM 表名 WHERE 条件 ORDER BY 字段 LIMIT 条数;\n\n- WHERE 过滤行，ORDER BY 排序，LIMIT 限制条数\n- 聚合函数：COUNT/SUM/AVG/MAX/MIN\n\n医院业务示例：查询某科室今日挂号量。避免 SELECT * 全表扫描。', 'DATABASE', 'BEGINNER', 'SQL,SELECT', 1);

-- ---------- 面试题（Phase1 少量示例，后续阶段扩充） ----------
INSERT INTO interview_question (id, category, type, question, options, answer, analysis, difficulty_level, tags) VALUES
(1, 'LINUX', 'SINGLE', '查看磁盘分区使用情况的命令是？', '["A. free","B. df -h","C. du -sh","D. top"]', 'B', 'df -h 用于查看文件系统磁盘空间使用情况；free 查看内存；du 查看目录大小；top 查看进程与 CPU。', 'BEGINNER', '磁盘,df'),
(2, 'LINUX', 'SINGLE', '如何查看某个进程占用的端口？', '["A. netstat -anp | grep 进程名","B. ps aux","C. top","D. free -m"]', 'A', 'netstat -anp 或 ss -tlnp 可以显示端口与进程的对应关系，是端口排查的常用命令。', 'BEGINNER', '进程,端口'),
(3, 'NETWORK', 'SINGLE', 'TCP 建立连接需要几次握手？', '["A. 1","B. 2","C. 3","D. 4"]', 'C', 'TCP 采用三次握手建立连接：SYN -> SYN+ACK -> ACK。', 'BEGINNER', 'TCP'),
(4, 'DATABASE', 'SINGLE', 'MySQL 中查看慢查询日志的常见做法是？', '["A. 开启 slow_query_log 并分析慢日志","B. 直接重启数据库","C. 删除所有索引","D. 查看系统日志"]', 'A', '开启 slow_query_log，配合 mysqldumpslow 或 pt-query-digest 分析慢 SQL。', 'BEGINNER', 'MySQL,慢查询'),
(5, 'JAVA', 'SINGLE', 'Java 应用频繁 Full GC 通常说明什么问题？', '["A. 内存分配不足或存在内存泄漏","B. CPU 主频太低","C. 磁盘空间不足","D. 网络延迟过高"]', 'A', '频繁 Full GC 通常由堆内存过小、内存泄漏或大量大对象引起，需结合 GC 日志与堆转储分析。', 'INTERMEDIATE', 'JVM,GC'),
(6, 'MEDICAL', 'SINGLE', 'HL7 标准主要用于？', '["A. 医学影像存储","B. 医疗信息系统间数据交换","C. 数据库备份","D. 网络防火墙"]', 'B', 'HL7（Health Level 7）是医疗信息系统间交换临床与管理数据的标准协议。', 'INTERMEDIATE', 'HL7,集成');
