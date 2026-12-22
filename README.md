# 云图库 yunpicture

AI 图片库系统：Spring Boot 2.7 后端 + Vue 3 前端。包含图片上传/审核/检索、个人与团队空间、空间用量分析、AI 配图方案、AI 图库助手（Milvus 向量检索 + 工具调用）、图片协同编辑（WebSocket）。

本文件是**唯一的配置与启动说明**；前端页面清单与设计约定见 [`yu-picture-frontend/README.md`](yu-picture-frontend/README.md)，视觉规范见 [`DESIGN.md`](DESIGN.md)。

> **先读这一句**：当前仓库里有两处代码问题会让后端直接启动失败（见「六、启动前必须处理的已知问题」）。在修好之前，任何启动命令都会在 Spring 初始化阶段报错退出。

---

## 一、目录结构

```
yunpicture-backend/
├─ src/main/java/com/web/yunpicturebackend/   后端源码
│  ├─ Controller/                             接口层（图片/空间/用户/文件/分析/配图方案）
│  ├─ Service/ manager/ mapper/ model/        业务、存储与数据访问
│  ├─ agent/                                  AI 助手（意图解析、Milvus 检索、工具调用）
│  ├─ config/                                 数据源、Redis、Milvus、Knife4j 配置
│  └─ siglipService/                          SigLIP 向量化的 Python 服务
├─ src/main/resources/                        application.yml、application-local.yml、docker-compose.yml
├─ sql/create_table.sql                       建库建表脚本
├─ docker/milvus/                             Milvus 本地 compose 与数据卷
├─ docs/                                      方案文档与前端截图
├─ yu-picture-frontend/                       前端工程（Vue 3 + Vite 6）
├─ DESIGN.md                                  视觉设计规范
└─ pom.xml
```

---

## 二、环境要求

- JDK 21（构建、运行、IDE 统一使用 21；`pom.xml` 编译目标保持 17，因为 Spring Boot 2.7.6 内置 ASM 不支持 Java 21 字节码）
- Maven 3.9+（本机 `D:\Maven\apache-maven-3.9.11`，已在 PATH）
- Node.js 20+ 与 npm（Vite 6 要求 Node 18+）
- MySQL 8（配置指向 `localhost:3307`，库 `yun-picture-db`，账号 `test/123456`）
- Docker Desktop 与 Milvus 2.4.6（**必需**，`MilvusServiceClient` 在启动时就要求连上 `19530`）
- Redis 6+（`local` profile 下可缺省，涉及缓存/Sa-Token 的功能需要它）
- Python 3.10+（可选，SigLIP 向量服务）

**Java 版本说明**：本机 PATH 第一个 `java` 是 JDK 1.8（系统 PATH），`JAVA_HOME` 是 JDK 21。`mvn` 读 `JAVA_HOME` 所以没问题；直接敲 `java -jar` 会用到 1.8 并报 `UnsupportedClassVersionError`。请用 `scripts\run-backend.ps1` 或 `"$env:JAVA_HOME\bin\java.exe"`。本目录的 `.vscode/settings.json` 和父目录的 `yunpicture-backend.code-workspace` 已把 VS Code 的 Java 运行时、集成终端都固定为 JDK 21。

---

## 三、启动后端（PowerShell）

### 1. 先确认依赖服务在跑

```powershell
# Milvus（首次会拉镜像，之后直接起）
cd D:\java-project\yunpicture-backend\docker\milvus
docker compose up -d
docker compose ps

# 检查 19530 是否监听
Get-NetTCPConnection -LocalPort 19530 -State Listen

# 检查 MySQL（配置要 3307，本机默认实例常在 3306）
Get-NetTCPConnection -LocalPort 3307,3306 -State Listen
```

### 2. 打包并启动（推荐，绕开 Windows 命令行长度限制）

```powershell
cd D:\java-project\yunpicture-backend
mvn clean package -DskipTests
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-backend.ps1

```

看到 `Tomcat started on port(s): 8080 (http)` 就成功了，接口在 <http://localhost:8080>。

> Maven 的 `pre-clean` / `prepare-package` 阶段会自动调用 `scripts\stop-backend.ps1`，停掉本项目正在运行的后端（Windows 上运行中的 jar 无法删除/重命名），所以不需要先手动停后端再构建。VS Code 中也可以直接运行任务 `后端: 重新构建 (JDK 21)` 和 `后端: 启动 (JDK 21, local)`。

加 `-o` 可以跳过远程元数据解析，本机实测首次构建约 5 分钟、后续约 1.5-3 分钟：

```powershell
mvn -o clean package -DskipTests
```

### 3. 用 IDEA 跑（开发调试首选）

打开项目，运行 `com.web.yunpicturebackend.YunpictureBackendApplication`，在 Run Configuration 里加 VM 参数：

```
-Dspring.profiles.active=local
```

IDEA 用 classpath 清单启动，不会触发下面这个报错。

### 4. 为什么不建议 `mvn spring-boot:run`

本机实测该命令会失败：

```
Could not exec java: CreateProcess error=206, 文件名或扩展名太长
```

原因是依赖数量太多，插件拼出的 classpath 超过 Windows 的命令行上限（32767 字符）。三条出路：用第 2 步的 jar 方式、用 IDEA 运行、或把 Maven 本地仓库挪到更短的路径（如 `C:\m2`）再试。

### 5. 完整 profile（启用分表 + Redis Session）

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar target\yunpicture-0.0.1-SNAPSHOT.jar
```

不指定 profile 时走 `application.yml`：ShardingSphere 按 `spaceId` 动态分表、Redis 存 session、Milvus 向量检索。需要 MySQL、Redis、Milvus 全部就绪。

### 6. 数据库初始化

```powershell
mysql -h 127.0.0.1 -P 3307 -u test -p < sql\create_table.sql
```

脚本里已含 `CREATE DATABASE IF NOT EXISTS \`yun-picture-db\``。若本机 MySQL 是默认的 3306（当前就是这个情况），改 `application.yml` 与 `application-local.yml` 里的 `url` 端口，或另起一个 3307 的实例。

---

## 四、启动前端

```powershell
cd D:\java-project\yunpicture-backend\yu-picture-frontend
npm install
npm.cmd run dev
```

打开 <http://localhost:5173>。开发服务器代理（见 `vite.config.ts`）：

- `/api` → `http://localhost:8080`，转发时去掉 `/api` 前缀
- `/ws` → `ws://localhost:8080`，图片协同编辑用的 WebSocket

所以前端请求统一写 `/api/xxx`，生产部署把 `/api` 反代到后端即可。

常用脚本：

```powershell
npm run build      # vue-tsc 类型检查 + 构建到 dist/
npm run build-only # 只构建
npm run preview    # 预览构建产物
npm run openapi    # 从后端重新生成 src/api
npm run lint       # ESLint 修复
npm run format     # Prettier 格式化
```

---

## 五、配置说明

配置文件：`src/main/resources/`

- `application.yml`：端口 8080、ShardingSphere 分表、Redis session、Milvus、阿里云 OSS、大模型 key、Knife4j
- `application-local.yml`：本地覆盖，直连 MySQL、排除 ShardingSphere 自动装配、session 存内存

关键项：

- **数据源**：`jdbc:mysql://localhost:3307/yun-picture-db`，`test/123456`，带 `serverTimezone=Asia/Shanghai`
- **Redis**：`127.0.0.1:6379`，`database=0`，session 30 天
- **Milvus**：`127.0.0.1:19530`，collection `picture_vector`，维度 768，COSINE
- **SigLIP 服务**：`localhost:8000`
- **阿里云 OSS**：endpoint / bucket / AccessKey 通过下面的环境变量配置，图片访问域名可用 `ALIYUN_OSS_HOST` 覆盖
- **上传上限**：单文件 10MB

环境变量（PowerShell，当前窗口有效；长期生效用 `setx` 后重开终端）：

```powershell
$env:ALIYUN_OSS_ENDPOINT          = "https://oss-cn-hangzhou.aliyuncs.com"
$env:ALIYUN_OSS_ACCESS_KEY_ID     = "你的 AccessKey ID"
$env:ALIYUN_OSS_ACCESS_KEY_SECRET = "你的 AccessKey Secret"
$env:ALIYUN_OSS_BUCKET            = "你的 Bucket 名称"
$env:ALIYUN_OSS_HOST              = "https://你的Bucket.oss-cn-hangzhou.aliyuncs.com"  # 可选，留空自动拼接
$env:DASHSCOPE_API_KEY     = "sk-xxx"   # qwen2.5-vl-72b-instruct
$env:OPENAI_API_KEY        = "sk-xxx"   # local profile 下作为 DeepSeek key
$env:ALIYUN_AI_API_KEY     = "sk-xxx"   # 可选
$env:TYPESAFE_API_KEY      = "你的 TypeSafe Key"  # Jev 意图判断；未配置时 hybrid 自动回落到 LLM
```

---

## 六、启动前必须处理的已知问题

以下都是在本机实测启动时逐个撞到的，按出现顺序排列。

**1. `AbstractMethodError: AiServiceScannerProcessor`**

`pom.xml` 里 `langchain4j-spring-boot-starter:1.0.0-beta3` 按 Spring Boot 3 / Spring 6 编译，与项目的 Spring 5.3.24 不兼容。项目的 AI 装配走 `agent/config/AgentConfig.java` 里手写的 `AiServices`，没用到这个 starter 的自动扫描，直接移除 `pom.xml` 第 75-80 行那段依赖即可。

**2. `ChatMemory` bean 找不到**

`agent/memory/AgentMemoryConfig.java` 用的是 `@Configurable`（AspectJ 注解），Spring 不会把它当配置类。改成 `@Configuration`：

```java
import org.springframework.context.annotation.Configuration;

@Configuration
public class AgentMemoryConfig { ... }
```

**3. Milvus 未启动导致 `milvusClient` 初始化失败**

报错形如 `Failed to initialize connection ... DEADLINE_EXCEEDED`。`MilvusServiceClient` 在构造时就握手，属于硬依赖，必须先 `docker compose up -d`。

**4. `Sync load waiting timeout cannot be larger than 300 seconds`**

`manager/vector/MilvusManager.java` 第 234、273 行把毫秒值（30000）传给了按**秒**校验的 SDK 方法。改成：

```java
.withSyncLoadWaitingTimeout(milvusProperties.getSyncLoadTimeoutMs() / 1000L)
.withSyncFlushWaitingTimeout(milvusProperties.getSyncFlushTimeoutMs() / 1000L)
```

**5. `pictureServiceImpl` 与 `vectorAsyncService` 循环依赖**

Spring Boot 2.6 起默认禁止循环引用。最省事是在 `application.yml` 加：

```yaml
spring:
  main:
    allow-circular-references: true
```

更干净的做法是给 `VectorAsyncService` 里对 `PictureService` 的注入加 `@Lazy`。

**6. MySQL 端口对不上**

配置写 3307，本机 MySQL 服务监听 3306。改配置或改实例端口，二者取一。

---

## 七、可选依赖服务（SigLIP）

图库基础功能不依赖它；AI 搜图、以图搜图的向量化需要它。

```powershell
cd D:\java-project\yunpicture-backend\src\main\java\com\web\yunpicturebackend\siglipService
pip install -r requirements.txt
python app.py
```

默认 `0.0.0.0:8000`，模型目录 `D:\models\siglip\base`，可用 `SIGLIP_MODEL_DIR`、`SIGLIP_PORT` 覆盖。

---

## 八、验证

- 后端文档：<http://localhost:8080/doc.html>（Knife4j），Swagger UI：<http://localhost:8080/swagger-ui.html>
- 前端：<http://localhost:5173>，未登录访问受限页会跳 `/user/login`
- WebSocket：`ws://localhost:8080/ws/picture/edit`，团队空间进入编辑态才连接

---

## 九、后端模块速览

- **Controller**：`PictureController`（图片 CRUD/上传/审核/以图搜图）、`SpaceController`/`SpaceUserController`（空间与成员）、`SpaceAnalyzeController`（六类分析）、`PlanController`（配图方案解析与检索：`/plan/parse`、`/plan/search`）、`AssistantController`（配图灵感助手统一入口：找图配方案 / 整理方案确认后执行）、`DesignPlanController`（设计方案库：保存/分页/查看/删除用户保存的配图方案）、`agent/controller/AgentController`（通用 AI 助手）、`UserController`、`FileController`、`MainController`
- **manager**：阿里云 OSS 存储、WebSocket 协同编辑（Disruptor 分发）、`PictureShardingAlgorithm` 分表算法、`vector`（Milvus 读写与异步向量化）
- **agent**：配图方案引擎（规则/词典骨架 + 文本大模型补充标签方案 + 代码校验 + 标签初筛 + 向量/全文兜底 + 已有 AI 字段排序与匹配理由）、意图解析（LLM / hybrid，Jev 四维判断 + 词典 + LLM 回落；规则层把「找/搜/查一张图片」强化为直接找图 FIND，与多组配图方案 SEARCH 区分）、基于图片标签的整理分类、Milvus 检索、LangChain4j 工具调用（搜索/推荐/分析/归档）
- **分表**：`picture` 按 `spaceId` 动态分表（`picture_1`、`picture_2`…），只在非 `local` profile 生效

---

## 十、常见问题

**`UnsupportedClassVersionError: class file version 61.0`**
用了 PATH 里的 JDK 8。换成 `& "$env:JAVA_HOME\bin\java.exe" -jar ...` 或 `.\scripts\run-backend.ps1`。

**`Failed to delete ...jar` / `Unable to rename ...jar.original`**
Windows 上运行中的 jar 会被 java 进程占用。项目已在 Maven 的 `pre-clean` / `prepare-package` 阶段自动停掉本项目后端（`scripts\stop-backend.ps1`）；如仍报错，手动执行 `.\scripts\stop-backend.ps1`，或检查是否有其他 java 进程占用 `target` 下的文件。

**`Communications link failure`**
3307 上没有 MySQL，或账号/库名不符。先用 `mysql -h 127.0.0.1 -P 3307 -u test -p` 验证。

**Redis 没起能不能跑**
`local` profile 下 session 走内存，能启动；缓存、Sa-Token 相关功能会报错。

**8080 被占用**

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen | Select-Object OwningProcess
Stop-Process -Id <进程号>
```

**中文日志乱码**

```powershell
chcp 65001
$OutputEncoding = [System.Text.Encoding]::UTF8
```

---

## 十一、文档索引

- [`DESIGN.md`](DESIGN.md)：视觉设计规范
- [`docs/视觉与图像识别升级方案.md`](docs/视觉与图像识别升级方案.md)
- [`docs/选型决策与亮点功能设计.md`](docs/选型决策与亮点功能设计.md)
- [`yu-picture-frontend/README.md`](yu-picture-frontend/README.md)：页面清单、目录结构、设计系统约定
- 前端截图：`docs/frontend-preview/`