# MedOps Lab · 智慧医疗运维工程师实训平台

一个面向智慧医疗运维工程师的 **学习、实操、故障模拟与面试训练** Web 平台。用户通过浏览器即可模拟医院信息化运维环境，学习 Linux、网络、数据库、Java 应用、Docker、监控、医疗信息系统、安全运维与故障应急处理。

> 当前进度：**Phase 1（项目骨架 + 认证 + 学习首页 + 知识库 + 学习路线）与 Phase 2（Linux 命令模拟器与交互式终端）已完成并通过测试。** Phase 2 已升级为状态驱动的完整 V1.0：三台医疗服务器环境（HIS / LIS / PACS）、15 个实验任务、58 个模拟命令、状态快照与恢复、状态驱动评分。

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 前端 | Vue 3 · TypeScript · Vite · Element Plus · Pinia · Vue Router · ECharts · xterm.js |
| 后端 | Java 21 · Spring Boot 3 · Spring Security · MyBatis-Plus · WebSocket |
| 数据库 | MySQL 8 · Flyway |
| 部署 | Ubuntu 24.04 · Docker · Docker Compose · Nginx |

采用 **模块化单体** 架构，不引入微服务，不使用 Redis。

## 项目结构

```
MedOps-Lab/
├── backend/                 # Spring Boot 后端
│   ├── src/main/java/com/medops/
│   │   ├── common/          # 统一响应、异常、分页、JWT 安全
│   │   ├── config/          # Security、MyBatis-Plus、WebSocket、数据初始化
│   │   ├── entity/          # 17 张表实体
│   │   ├── mapper/          # MyBatis-Plus Mapper
│   │   └── module/          # 业务模块（auth / knowledge / learning / dashboard / lab）
│   └── src/main/resources/
│       ├── db/migration/    # Flyway 迁移脚本
│       └── application.yml
├── frontend/                # Vue 3 前端
│   └── src/
│       ├── api/             # axios 封装与 API
│       ├── layout/          # 深色控制台布局（侧边导航 + 顶栏）
│       ├── stores/          # Pinia 用户状态
│       ├── views/           # 页面
│       └── styles/          # 全局主题
├── docker-compose.yml       # 一键部署
└── docs/                    # 文档与验收清单
```

## 快速开始

### 方式一：Docker Compose 一键部署（推荐）

```bash
cp .env.example .env   # 按需修改数据库密码与 JWT 密钥
docker compose up -d --build
```

启动后访问 `http://localhost`。首次启动会自动执行 Flyway 迁移并写入种子数据。

### 方式二：本地开发

**后端**（需 Java 21 + Maven + MySQL 8）：

```bash
# 创建数据库与用户
mysql -uroot -p -e "CREATE DATABASE medops CHARACTER SET utf8mb4; CREATE USER 'medops'@'%' IDENTIFIED BY 'medops123'; GRANT ALL ON medops.* TO 'medops'@'%';"

cd backend
mvn spring-boot:run          # 默认连接 localhost:3306/medops
```

**前端**（需 Node 20+）：

```bash
cd frontend
npm install
npm run dev                  # 默认 http://localhost:5173，/api 代理到 8080
```

## 演示账户

| 账号 | 密码 | 角色 |
| --- | --- | --- |
| admin | admin123 | 管理员（启动时自动种子） |

注册接口开放的普通用户默认为 `STUDENT` 角色。

## 数据库设计

Flyway 管理数据库版本（V1～V5），共 22 张表：

`sys_user`、`learning_path`、`learning_module`、`knowledge_point`、`user_learning_progress`、
`lab_environment`、`lab_task`、`lab_session`、`lab_operation_record`、`lab_snapshot`、
`simulation_scenario`、`simulation_instance`、`simulation_event`、
`interview_question`、`exam_record`、`user_answer_record`、`user_ability_score`、`user_error_record`、
`ticket`、`monitoring_alert`、`monitoring_alert_rule`、`operation_log`。

种子数据：7 条学习路线、21 个模块（每个模块均含知识点，共 57 条）、14 道面试题、8 个实验室环境（HIS / LIS / PACS / MySQL / Java / Docker / 医院核心 / 网络）、36 个实验任务、9 个故障演练场景。

## 功能规划与进度

| 阶段 | 内容 | 状态 |
| --- | --- | --- |
| Phase 1 | 项目骨架、认证、学习首页、知识库、学习路线、数据库设计 | ✅ 已完成 |
| Phase 2 | Linux 命令模拟器与交互式终端（三服务器环境、15 任务、状态驱动评分） | ✅ 已完成 |
| Phase 3 | 网络 / MySQL / Java / Docker 训练模块 | ✅ 已完成 |
| Phase 4 | 智慧医疗知识中心与医院系统拓扑 | ✅ 已完成 |
| Phase 5 | 故障模拟引擎与故障演练场景 | ✅ 已完成 |
| Phase 6 | 监控中心、面试题库、学习评估、运维工单、日志中心、后台管理 | ✅ 已完成 |
| Phase 7 | 测试完善、部署、文档、整体验收 | ✅ 已完成 |

## Linux 实验室（Phase 2）

### 八个实验室环境

| 环境 | code | 类型 | 主机名 | IP |
| --- | --- | --- | --- | --- |
| HIS 综合业务服务器 | his-server | LINUX | his-server | 192.168.10.10 |
| LIS 检验服务器 | lis-server | LINUX | lis-server | 192.168.10.20 |
| PACS 影像服务器 | pacs-server | LINUX | pacs-server | 192.168.10.30 |
| MySQL 数据库服务器 | mysql-server | MYSQL | mysql-server | 192.168.10.40 |
| Java 应用服务器 | java-server | JAVA | java-server | 192.168.10.50 |
| Docker 容器宿主机 | docker-host | DOCKER | docker-host | 192.168.10.60 |
| 虚拟医院核心环境 | hospital | HOSPITAL | hospital-core | 192.168.10.70 |
| 网络实验室 | network-lab | NETWORK | network-lab | 192.168.20.1 |

### 核心能力

- **状态驱动模拟**：统一的 `SimulatedSystem` 状态模型（虚拟文件系统、用户、进程、服务、资源、网络、日志），所有命令共享并修改同一份状态；服务停止会联动关闭端口、终止进程、使依赖服务降级。
- **58 个模拟命令**：文件与目录、文本处理、用户与权限（sudo/su/chmod/chown）、系统与资源（top/ps/free/df）、服务管理（systemctl/journalctl）、网络（ip/ss/ping/curl/nslookup）等；支持管道 `|`、重定向 `>`/`>>`、单双引号。
- **安全隔离**：命令仅由模拟引擎解释，绝不调用宿主机 Shell；路径穿越、权限均按虚拟用户与文件 mode 判定。
- **15 个实验任务**：从入门到高级，覆盖文件操作、用户权限、日志分析、CPU/内存/磁盘故障、Nginx/MySQL 故障、HIS 依赖数据库、Java 进程、LIS 接口、PACS 存储、网络与综合故障。
- **状态驱动评分**：完成任务的核心是达到目标状态（服务恢复、端口监听、进程停止、文件清理），而非机械输入命令；评分 = 最终状态 40% + 处理操作 30% + 故障定位 20% + 验证 10%。
- **快照与恢复**：可随时保存当前系统状态快照、恢复到历史状态、一键重置环境。
- **前端交互**：实时资源指标（CPU / 内存 / 磁盘）、服务状态列表、任务背景/现象/提示、评分结果与参考解析、多服务器切换。

## V1.0 业务模块

在实验室引擎之上，V1.0 补齐了完整的业务闭环与模拟数据层（均为本地模拟，不依赖外部服务）：

- **监控中心**：模拟医院服务器集群的 CPU / 内存 / 磁盘 / 服务状态，告警规则按阈值触发活动告警。
- **日志中心**：查询 his-service / nginx / mysql 等服务日志，支持来源、级别与关键字筛选。
- **故障模拟中心**：9 个真实故障场景（HIS 无法访问、数据库连接失败、磁盘空间不足、Java 崩溃、日志暴增、Docker 容器异常等），一键开始演练并进入对应环境定位恢复，结束后获得状态驱动评分与演练历史。
- **面试题库**：14 道分类题库（Linux / 网络 / MySQL / Java / Docker / 智慧医疗），支持随机组卷模考、单选 / 多选 / 判断 / 简答判分、逐题解析与错题本。
- **学习评估**：综合实验与考试成绩，生成能力雷达图与提升建议。
- **运维工单**：学员报障、管理员派单与处理、状态流转与解决方案记录、分类统计。
- **日志/审计**：后台操作写入 `operation_log`，审计日志可检索。
- **后台管理**：平台统计、用户角色/状态管理、故障场景与告警规则维护、审计日志。

> 说明：监控、日志、故障注入、SQL/网络/Docker 模拟均为确定性本地模拟实现，不连接真实医院系统或外部服务；接口与页面结构保留，便于后续替换为真实后端。

## 测试

```bash
# 后端：单元 + 集成测试（使用 H2 MODE=MySQL 内存库，自动执行 Flyway）
cd backend && mvn test

# 前端：类型检查 + 生产构建
cd frontend && npm run build
```

## 安全要求落实

- 密码使用 BCrypt 加密存储，JWT 无状态认证；用户列表等接口不返回密码哈希（`WRITE_ONLY`）。
- `/api/admin/**` 仅管理员角色可访问（`hasRole("ADMIN")`）。
- Linux 终端仅运行受限模拟命令，不执行宿主机 Shell。
- 使用虚构患者与医疗数据，不接入真实医院业务系统。
- 用户操作记录可审计（`lab_operation_record`、`operation_log` 等表）。
- 实验环境按用户隔离，故障演练不影响真实医疗业务。

## 文档

- 功能验收清单：见 `docs/验收清单.md`

## License

本项目用于学习与实训目的，不提供任何生产环境保障。
