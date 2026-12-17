# MedOps Lab · 智慧医疗运维工程师实训平台

一个面向智慧医疗运维工程师的 **学习、实操、故障模拟与面试训练** Web 平台。用户通过浏览器即可模拟医院信息化运维环境，学习 Linux、网络、数据库、Java 应用、Docker、监控、医疗信息系统、安全运维与故障应急处理。

> 当前进度：**第二阶段（Linux 命令模拟器与交互式终端）已完成；第一阶段（项目骨架 + 认证 + 学习首页 + 知识库 + 学习路线）已完成并通过测试。**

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

Flyway 管理数据库版本，共 17 张表：

`sys_user`、`learning_path`、`learning_module`、`knowledge_point`、`user_learning_progress`、
`lab_environment`、`lab_task`、`lab_session`、`lab_operation_record`、
`simulation_scenario`、`simulation_instance`、`simulation_event`、
`interview_question`、`exam_record`、`user_answer_record`、`user_ability_score`、`user_error_record`。

种子数据：7 条学习路线、21 个模块、8 个 Linux 知识点、6 道面试题。

## 功能规划与进度

| 阶段 | 内容 | 状态 |
| --- | --- | --- |
| Phase 1 | 项目骨架、认证、学习首页、知识库、学习路线、数据库设计 | ✅ 已完成 |
| Phase 2 | Linux 命令模拟器与交互式终端 | ✅ 已完成 |
| Phase 3 | 网络 / MySQL / Java / Docker 训练模块 | ⏳ 待开发 |
| Phase 4 | 智慧医疗知识中心与医院系统拓扑 | ⏳ 待开发 |
| Phase 5 | 故障模拟引擎与 20+ 故障场景 | ⏳ 待开发 |
| Phase 6 | 监控中心、面试题库、学习报告 | ⏳ 待开发 |
| Phase 7 | 测试完善、部署、文档、整体验收 | ⏳ 待开发 |

## 测试

```bash
# 后端：单元 + 集成测试（使用 H2 MODE=MySQL 内存库，自动执行 Flyway）
cd backend && mvn test

# 前端：类型检查 + 生产构建
cd frontend && npm run build
```

## 安全要求落实

- 密码使用 BCrypt 加密存储，JWT 无状态认证。
- Linux 终端（Phase 2）仅运行受限模拟命令，不执行宿主机 Shell。
- 使用虚构患者与医疗数据，不接入真实医院业务系统。
- 用户操作记录可审计（`lab_operation_record` 等表）。
- 实验环境按用户隔离，故障演练不影响真实医疗业务。

## 文档

- 功能验收清单：见 `docs/验收清单.md`

## License

本项目用于学习与实训目的，不提供任何生产环境保障。
