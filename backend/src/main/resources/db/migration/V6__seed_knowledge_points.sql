-- V6：为仍缺少知识点的学习模块补齐知识点
-- V2 种了 8 条（模块 1/4/5/7），V5 种了 10 条（模块 16/17/18/19/20/21），
-- 仍有 11 个模块（Linux 进程/systemd、网络防火墙、数据库索引/备份、Java、Docker）知识点为 0，
-- 导致学习路线详情页显示 0/0。本迁移为每个缺失模块补齐 3 条，id 由 AUTO_INCREMENT 自动分配。

INSERT INTO knowledge_point (module_id, title, content, category, difficulty_level, tags, sort_order) VALUES
-- 模块 2：Linux 进程与系统资源（path=1 LINUX）
(2, '进程查看与 ps 命令', 'ps 用于查看进程快照：\n\n- ps aux：显示所有进程的 CPU/内存占用\n- ps -ef：显示完整命令行与父子关系\n- ps -eo pid,ppid,stat,cmd：自定义字段输出\n\n关键字段：PID（进程号）、PPID（父进程）、STAT（状态，S 睡眠 / R 运行 / Z 僵尸）、TIME（累计 CPU 时间）。\n\n排查场景：服务假死时先 ps -ef | grep 服务名，定位进程是否存在、由谁拉起。', 'LINUX', 'BEGINNER', '进程,ps', 1),
(2, '负载与 top 实时监控', 'top 实时展示系统负载与进程排行：\n\n- load average：1 / 5 / 15 分钟平均负载，大致等于可运行 + 不可中断进程数\n- 单核 CPU 负载长期大于 1 说明过载，多核需除以核数\n- 快捷键：P 按 CPU 排序、M 按内存排序、1 展开每核、q 退出\n\n排查场景：CPU 打满时用 top 找到占用最高的进程，再配合 ps 确认来源；内存吃紧关注 RES 与 swap 使用。', 'LINUX', 'BEGINNER', 'top,负载,CPU', 2),
(2, '进程信号与 kill', 'kill 用于向进程发送信号：\n\n- kill PID：默认发送 SIGTERM，给进程优雅退出机会\n- kill -9 PID：发送 SIGKILL，强制终止，不清理资源\n- kill -1 PID：SIGHUP，常用于让进程重读配置\n- pkill 按名称匹配批量终止\n\n最佳实践：先 SIGTERM 等几秒，确认未退出再 SIGKILL；避免误杀，终止前用 ps 核对 PID 与命令。', 'LINUX', 'BEGINNER', '进程,kill,信号', 3),

-- 模块 3：systemd 服务与日志（path=1 LINUX）
(3, 'systemctl 服务管理', 'systemctl 是 systemd 的服务管理入口：\n\n- systemctl start / stop / restart 服务名：启停与重启\n- systemctl status 服务名：查看运行状态与最近日志\n- systemctl enable / disable 服务名：设置开机自启\n- systemctl list-units --type=service：列出所有服务\n\n排查场景：服务启动失败先看 status 的退出码与报错，再配合 journalctl 看完整日志。', 'LINUX', 'BEGINNER', 'systemd,systemctl', 1),
(3, 'systemd 单元文件', '服务单元文件位于 /etc/systemd/system/ 或 /usr/lib/systemd/system/，以 .service 结尾：\n\n- [Unit]：Description 描述、After/Requires 声明依赖\n- [Service]：ExecStart 启动命令、Restart 重启策略、User 运行用户\n- [Install]：WantedBy 定义开机自启目标（multi-user.target）\n\n修改单元文件后需 systemctl daemon-reload 重载。Restart=on-failure 可让异常退出自动拉起。', 'LINUX', 'BEGINNER', 'systemd,unit,配置', 2),
(3, 'journalctl 日志排查', 'journalctl 查询 systemd 日志：\n\n- journalctl -u 服务名：查看指定服务日志\n- journalctl -f：持续跟踪最新日志\n- journalctl --since 10分钟前 / --until：按时间范围过滤\n- journalctl -p err：只看错误级别\n\n排查场景：服务反复重启，用 journalctl -u 服务名 -f 实时观察启动报错，定位配置或依赖问题。', 'LINUX', 'BEGINNER', 'journalctl,日志', 3),

-- 模块 6：防火墙与端口检测（path=2 NETWORK）
(6, '常见端口与协议', '医院业务系统常用端口：\n\n- 22 SSH、80 HTTP、443 HTTPS\n- 3306 MySQL、6379 Redis\n- 8080 应用服务、8443 应用 HTTPS\n\n排查场景：业务无法访问时，先确认目标端口是否监听（ss -ltn），再判断是否被防火墙拦截；不要只盯着应用日志。', 'NETWORK', 'BEGINNER', '端口,协议', 1),
(6, '防火墙规则基础', 'Linux 防火墙常用 firewalld 或 iptables：\n\n- firewalld：firewall-cmd --list-all 查看规则、--add-port 开放端口\n- iptables：按链（INPUT/OUTPUT/FORWARD）与匹配规则控制流量\n- 默认策略：未匹配流量按链默认策略处理（ACCEPT/DROP）\n\n排查场景：端口通了但业务超时，检查防火墙是否只放行了部分端口或来源 IP。', 'NETWORK', 'BEGINNER', '防火墙,firewalld,iptables', 2),
(6, '端口连通性检测', '端口连通性排查工具：\n\n- ss -ltn：查看本机监听端口\n- nc -zv 主机 端口：测试 TCP 连通性\n- telnet 主机 端口：交互式探测\n- ping：测 ICMP 连通，但不代表端口可用\n\n排查顺序：本机监听 → 同网段可达 → 跨网段路由 → 防火墙放行。逐层排除，快速定位断点。', 'NETWORK', 'BEGINNER', '端口,连通性,nc', 3),

-- 模块 8：索引与慢查询分析（path=3 DATABASE）
(8, '索引原理与类型', '索引是加速数据检索的有序结构：\n\n- B+Tree 索引：最常用，支持等值与范围查询\n- 主键索引：聚簇，数据按主键排序存储\n- 唯一索引：保证列值唯一\n- 联合索引：多列组合，遵循最左前缀原则\n\n要点：索引加速查询但拖慢写入；不要为低区分度字段（如性别）建索引；联合索引字段顺序要贴合查询条件。', 'DATABASE', 'BEGINNER', '索引,B+Tree', 1),
(8, 'EXPLAIN 执行计划分析', 'EXPLAIN 用于分析 SQL 执行方式：\n\n- type：访问类型，const/ref 优于 ALL（全表扫描）\n- key：实际使用的索引，NULL 表示未走索引\n- rows：预估扫描行数，越大越慢\n- Extra：Using filesort / Using temporary 提示需要优化\n\n排查场景：接口变慢时用 EXPLAIN 定位全表扫描，再通过加索引或改写 SQL 优化。', 'DATABASE', 'BEGINNER', 'EXPLAIN,执行计划,优化', 2),
(8, '慢查询日志与优化', '慢查询日志记录执行时间超过阈值的 SQL：\n\n- slow_query_log 开启、long_query_time 设置阈值\n- mysqldumpslow 汇总分析慢日志\n- 常见优化：加索引、避免 SELECT *、避免函数作用于索引列、减少大事务\n\n排查场景：数据库 CPU 高时，从慢查询日志找出高频慢 SQL 逐条优化，比盲目扩容更有效。', 'DATABASE', 'BEGINNER', '慢查询,日志,优化', 3),

-- 模块 9：备份与恢复（path=3 DATABASE）
(9, 'mysqldump 逻辑备份', 'mysqldump 导出 SQL 文本备份：\n\n- mysqldump -u root -p 库名 > backup.sql：整库备份\n- --single-transaction：InnoDB 一致性快照备份\n- --databases 多库 / --all-databases 全库\n\n要点：逻辑备份可跨版本恢复，但大库速度慢；生产备份建议结合物理备份与 binlog 增量。', 'DATABASE', 'BEGINNER', '备份,mysqldump', 1),
(9, 'binlog 与增量恢复', 'binlog 记录所有变更，支持增量恢复：\n\n- 全量备份 + binlog 可实现恢复到任意时间点\n- mysqlbinlog 解析二进制日志\n- 恢复流程：先恢复全量备份，再重放之后的 binlog\n\n要点：定期备份 binlog、开启 GTID 便于主从切换；误删数据后可基于 binlog 精确回滚。', 'DATABASE', 'BEGINNER', 'binlog,增量恢复', 2),
(9, '恢复演练与容灾策略', '备份的价值在于可恢复，必须定期演练：\n\n- 定期在测试环境执行完整恢复，验证备份可用\n- 制定 RPO（可容忍丢失数据量）与 RTO（可容忍恢复时长）目标\n- 容灾手段：主从复制、异地备份、故障切换\n\n要点：从不演练的备份等于没有备份；把恢复步骤文档化，故障时按清单操作而非临时摸索。', 'DATABASE', 'BEGINNER', '容灾,恢复演练,RPO', 3),

-- 模块 10：JVM 内存管理（path=4 JAVA）
(10, 'JVM 内存结构', 'JVM 内存分为共享区与线程私有区：\n\n- 堆：对象实例与数组，GC 主战场，分新生代/老年代\n- 方法区/元空间：类元数据、常量池\n- 栈：每线程独立，存局部变量与帧\n- 本地方法栈、程序计数器\n\n要点：对象引用关系决定可达性；内存泄漏多因对象被长生命周期引用持有而无法回收。', 'JAVA', 'INTERMEDIATE', 'JVM,内存结构', 1),
(10, 'OOM 常见原因与排查', 'OutOfMemoryError 常见类型：\n\n- Java heap space：堆内存不足，对象持续增长\n- Metaspace：类加载过多\n- unable to create native thread：线程数超限\n\n排查：加 -XX:+HeapDumpOnOutOfMemoryError 导出堆转储，用分析工具找大对象与泄漏点；结合 jmap/jstat 观察趋势。', 'JAVA', 'INTERMEDIATE', 'OOM,内存泄漏', 2),
(10, '堆参数与调优', '常用 JVM 堆参数：\n\n- -Xms / -Xmx：初始与最大堆，生产建议设为相同值避免动态扩容抖动\n- -Xmn：新生代大小\n- -XX:MaxMetaspaceSize：元空间上限\n\n要点：堆并非越大越好，过大导致 GC 停顿变长；先监控实际使用曲线，再按业务峰值留 20%-30% 余量。', 'JAVA', 'INTERMEDIATE', 'JVM,参数调优', 3),

-- 模块 11：GC 与日志分析（path=4 JAVA）
(11, 'GC 算法与分代回收', '常见 GC 算法：\n\n- 标记-清除：标记存活对象后清理，易产生碎片\n- 复制：新生代常用，存活对象复制到空闲区\n- 标记-整理：老年代常用，回收后整理消除碎片\n\n分代假设：大多数对象朝生夕死，新生代频繁回收、老年代低频回收，从而降低整体停顿。', 'JAVA', 'INTERMEDIATE', 'GC,算法', 1),
(11, '主流垃圾回收器', '常用垃圾回收器：\n\n- Serial / Parallel：单线程 / 并行，停顿明显\n- CMS：低停顿，老年代并发回收，已逐步废弃\n- G1：分区化，兼顾吞吐与停顿，JDK9 后默认\n- ZGC：超低停顿，适合大堆\n\n选择依据：响应敏感业务选 G1/ZGC，吞吐优先批处理可选 Parallel。', 'JAVA', 'INTERMEDIATE', 'GC,回收器,G1', 2),
(11, 'GC 日志解读与调优', 'GC 日志关键信息：\n\n- Young GC / Full GC 次数与耗时\n- GC 前后各代大小与堆占用\n- 停顿时间（pause time）\n\n排查：频繁 Full GC 说明老年代空间不足或存在泄漏，先看对象是否应回收；调优目标是减少 Full GC、控制单次停顿。', 'JAVA', 'INTERMEDIATE', 'GC,日志,调优', 3),

-- 模块 12：Spring Boot 部署（path=4 JAVA）
(12, 'Spring Boot 打包与启动', 'Spring Boot 应用部署：\n\n- mvn package 生成可执行 jar，内嵌 Tomcat\n- java -jar app.jar 启动，--server.port 指定端口\n- 生产建议用 systemd 管理进程，设置 Restart=on-failure\n\n要点：配置文件分环境（application-prod.yml），敏感配置（数据库密码）用环境变量或配置中心注入，不硬编码进 jar。', 'JAVA', 'INTERMEDIATE', 'SpringBoot,部署', 1),
(12, 'Nginx 反向代理与负载均衡', 'Nginx 作为应用前置代理：\n\n- location / 反向代理到 upstream 后端\n- upstream 配置多实例实现负载均衡（轮询/加权）\n- 静态资源由 Nginx 直接返回，减轻应用压力\n\n要点：代理层统一处理 SSL 终止、限流与超时；后端健康检查可剔除故障实例。', 'JAVA', 'INTERMEDIATE', 'Nginx,负载均衡', 2),
(12, '502/504 故障诊断', '常见网关错误定位：\n\n- 502 Bad Gateway：后端服务未启动或崩溃，检查进程与端口\n- 504 Gateway Timeout：后端响应超时，检查慢 SQL / 慢接口\n- 排查顺序：先看应用是否存活（ps/端口），再看 Nginx error.log 与后端应用日志\n\n要点：502 多为后端挂了，504 多为后端太慢，两类排查方向不同。', 'JAVA', 'INTERMEDIATE', '502,504,故障诊断', 3),

-- 模块 13：Docker 基础（path=5 DOCKER）
(13, '镜像 / 容器 / 仓库', 'Docker 三大核心概念：\n\n- 镜像（Image）：只读模板，分层存储\n- 容器（Container）：镜像的运行实例，可读写层 + 配置\n- 仓库（Registry）：镜像的存储与分发，如 Docker Hub、私有 Harbor\n\n要点：同一镜像可启动多个相互隔离的容器；镜像分层使构建与下载可复用，层越多管理越复杂。', 'DOCKER', 'INTERMEDIATE', 'Docker,镜像,容器', 1),
(13, '常用容器命令', 'Docker 常用操作：\n\n- docker run -d -p 宿主机端口:容器端口 镜像：后台启动并映射端口\n- docker ps -a：查看所有容器\n- docker exec -it 容器 sh：进入容器\n- docker logs -f 容器：跟踪日志\n- docker rm / docker rmi：删除容器 / 镜像\n\n要点：容器默认随启动命令结束而退出，长期服务需 -d 后台运行并配置重启策略。', 'DOCKER', 'INTERMEDIATE', 'Docker,命令', 2),
(13, '容器生命周期与状态', '容器状态流转：\n\n- created → running → paused / stopped / exited\n- 退出原因：主进程结束、OOM 被杀、手动停止\n- docker inspect 查看详情与退出码\n\n排查：容器反复退出，先用 docker logs 看最后输出，再 docker inspect 确认退出码与重启策略。', 'DOCKER', 'INTERMEDIATE', 'Docker,生命周期', 3),

-- 模块 14：Dockerfile 与镜像管理（path=5 DOCKER）
(14, 'Dockerfile 常用指令', 'Dockerfile 关键指令：\n\n- FROM：基础镜像\n- RUN：构建期执行命令（安装依赖）\n- COPY / ADD：复制文件进镜像\n- WORKDIR：设置工作目录\n- CMD / ENTRYPOINT：容器启动命令\n\n要点：每行 RUN 产生一层，尽量合并命令并用 && 减少层数；COPY 优于 ADD，避免隐式解压。', 'DOCKER', 'INTERMEDIATE', 'Dockerfile,镜像', 1),
(14, '多阶段构建与镜像瘦身', '多阶段构建减小镜像体积：\n\n- 第一个阶段用完整 SDK 编译\n- 第二个阶段只复制构建产物到精简运行时镜像\n- 基础镜像选 alpine / slim 变体\n\n要点：构建依赖不进最终镜像，既减小体积又降低攻击面；镜像越小分发越快、越安全。', 'DOCKER', 'INTERMEDIATE', '多阶段构建,镜像优化', 2),
(14, '镜像仓库与推送', '镜像发布流程：\n\n- docker tag 源镜像 仓库地址/命名空间/名称:标签\n- docker login 登录仓库\n- docker push 推送到远端\n\n要点：生产镜像用语义化标签（版本号），避免 latest 漂移导致不可回滚；私有仓库控制访问权限与镜像签名。', 'DOCKER', 'INTERMEDIATE', '镜像仓库,push', 3),

-- 模块 15：Compose 与网络（path=5 DOCKER）
(15, 'docker-compose 编排', 'docker-compose.yml 定义多容器服务：\n\n- services 下每个服务定义镜像、端口、环境变量、依赖\n- depends_on 声明启动顺序\n- docker compose up -d 一键启动整套服务\n\n要点：编排文件进版本库，环境差异用 .env 或环境变量覆盖；生产建议配合容器编排平台管理。', 'DOCKER', 'INTERMEDIATE', 'docker-compose,编排', 1),
(15, '容器网络模式', 'Docker 网络模式：\n\n- bridge：默认，容器经 NAT 桥接访问外网\n- host：与宿主机共享网络栈，性能好但隔离弱\n- none：无网络\n- 自定义网络：容器间通过服务名互相解析\n\n排查：容器间连不通时，确认是否在同一自定义网络，端口映射是否冲突。', 'DOCKER', 'INTERMEDIATE', 'Docker,网络', 2),
(15, '数据卷与持久化', '容器层可写但随容器删除而丢失，持久化需数据卷：\n\n- docker volume create 创建命名卷\n- -v 卷名:容器路径 挂载\n- bind mount 挂载宿主机目录\n\n要点：数据库、日志等有状态数据必须挂卷；否则容器重建即数据丢失。备份时直接备份数据卷。', 'DOCKER', 'INTERMEDIATE', '数据卷,持久化', 3);

-- 补充：模块 4/5/7 在 V2 仅各 1 条，补齐到 3 条使网络/数据库路径均衡
INSERT INTO knowledge_point (module_id, title, content, category, difficulty_level, tags, sort_order) VALUES
-- 模块 4：IP 地址与子网划分（path=2 NETWORK）
(4, '子网划分与 CIDR', 'CIDR 用「IP/前缀长度」表示网段：\n\n- /24 即前 24 位为网络位，可用主机 2^8-2=254\n- 划分子网：借主机位扩大网络位，如 /24 拆成两个 /25\n- 关键公式：可用主机数 = 2^(32-前缀) - 2（去网络地址与广播地址）\n\n排查场景：跨网段不通时，先核对两端的 IP、掩码与网关是否配置正确，掩码错误会导致本应直连的地址被当跨网段。', 'NETWORK', 'BEGINNER', 'CIDR,子网划分', 2),
(4, '网关与路由基础', '网关是跨网段通信的出口：\n\n- 主机发往其他网段的流量交给默认网关转发\n- route -n 查看本机路由表\n- 静态路由：手动指定目标网段的下一跳\n\n排查场景：同网段能通、跨网段不通，优先查网关配置与路由表，再查中间链路与防火墙。', 'NETWORK', 'BEGINNER', '网关,路由', 3),

-- 模块 5：TCP/IP 与 DNS 解析（path=2 NETWORK）
(5, 'TCP 四次挥手与连接状态', 'TCP 断开连接需四次挥手：\n\n1. 一方发送 FIN\n2. 对端回复 ACK\n3. 对端发送 FIN\n4. 发起方回复 ACK\n\n连接状态：ESTABLISHED 正常、TIME_WAIT 主动关闭方等待、CLOSE_WAIT 对端未关闭。\n\n排查场景：ss -tan 大量 TIME_WAIT 多为短连接过多，大量 CLOSE_WAIT 说明应用未及时关闭连接。', 'NETWORK', 'BEGINNER', 'TCP,四次挥手', 2),
(5, 'DNS 解析与故障排查', 'DNS 将域名解析为 IP：\n\n- /etc/resolv.conf 配置 DNS 服务器\n- nslookup / dig 查询解析结果\n- 解析顺序：本地 hosts → DNS 服务器 → 缓存\n\n排查场景：域名访问失败时，先 ping 域名看能否解析，再 nslookup 指定 DNS 服务器逐层排查；IP 能通域名不通多为 DNS 问题。', 'NETWORK', 'BEGINNER', 'DNS,解析', 3),

-- 模块 7：SQL 基础训练（path=3 DATABASE）
(7, 'INSERT/UPDATE/DELETE 数据操作', 'DML 数据操作语句：\n\n- INSERT INTO 表(列) VALUES(值)：插入数据\n- UPDATE 表 SET 列=值 WHERE 条件：更新数据\n- DELETE FROM 表 WHERE 条件：删除数据\n\n要点：UPDATE/DELETE 务必带 WHERE 条件，否则影响全表；生产环境先 SELECT 核对范围再执行。', 'DATABASE', 'BEGINNER', 'SQL,DML', 2),
(7, '聚合函数与 JOIN 连接查询', '聚合与关联查询：\n\n- 聚合函数：COUNT/SUM/AVG/MAX/MIN，配合 GROUP BY 分组\n- INNER JOIN：取两表交集\n- LEFT JOIN：保留左表全部，右表无匹配填 NULL\n\n医院场景：JOIN 患者表与挂号表统计各科室就诊量。要点：多表关联注意索引与关联条件，避免笛卡尔积。', 'DATABASE', 'BEGINNER', 'SQL,JOIN,聚合', 3);
