# 云图库 · 前端（yu-picture-frontend）

> 配套后端：`yunpicture-backend`（Spring Boot，默认 <http://localhost:8080>）
> 技术栈：Vue 3 + TypeScript + Vite 6 + Ant Design Vue 4 + ECharts 5 + Pinia
>
> **环境配置与前后端启动说明已统一到根目录 [`README.md`](../README.md)**，本文只保留前端页面清单、目录结构与设计约定。

界面风格：**Pinterest-inspired 图片优先设计**，采用暖白底色、中性文字、克制的朱红强调色和自然比例的瀑布流图片卡片。设计规范见仓库根目录 [`DESIGN.md`](../DESIGN.md)；前端色彩与间距令牌集中在 `src/styles/tokens.css` 和 `src/styles/design-tokens.css`。

![首页](../docs/frontend-preview/01-home.jpg)

---

## 一、快速开始

完整的环境要求、依赖服务、端口与配置项见根目录 [`README.md`](../README.md)。前端日常只用两条命令：

```powershell
cd D:\java-project\yunpicture-backend\yu-picture-frontend
npm install
npm run dev
```

`build` / `build-only` / `preview` / `openapi` / `lint` / `format` 等脚本的用法同样见根 README 第四章。

开发服务器已配置代理（见 `vite.config.ts`）：

- `/api` → `http://localhost:8080`，转发时去掉 `/api` 前缀
- `/ws` → `ws://localhost:8080`，图片协同编辑的 WebSocket 通道

> 因此前端所有请求都写成 `/api/xxx`（`src/api/*Controller.ts` 已生成好），
> 生产部署时把 `/api` 反代到后端即可，无需改动代码。

---

## 二、页面清单

| 路由                   | 页面                     | 说明                                                                  |
| ---------------------- | ------------------------ | --------------------------------------------------------------------- |
| `/`                    | 公共图库                 | 图片优先 Hero + 分类/标签筛选 + 瀑布流图库 + 分页                      |
| `/picture/:id`         | 图片详情                 | 沉浸式大图、元信息、AI OCR 文本、同类推荐、下载/分享/编辑/删除          |
| `/search_picture`      | 以图搜图                 | 原图 + 识图结果瀑布（调用图片搜索 API）                                |
| `/add_picture`         | 创建图片                 | 拖拽上传 / URL 上传、裁剪旋转、AI 扩图、标签分类表单                    |
| `/add_picture/batch`   | 批量抓取                 | 关键词抓取 N 张入库，带执行流程说明                                     |
| `/add_space`           | 创建空间                 | 空间等级卡片选择；编辑态只允许改名（对应 `/space/edit`）                |
| `/my_space`            | 我的空间                 | 自动定位个人空间，没有则引导创建                                        |
| `/space/:id`           | 空间详情                 | 容量环、成员/分析/批量编辑入口、按颜色检索、瀑布流；语句查找走后端方案引擎 |
| `/space_analyze`       | 空间分析                 | 用量 / 分类 / 标签 / 体积 / 上传趋势 / 容量排行六张图                    |
| `/plan`                | **AI 配图方案**          | 已重定向到 `/assistant`（助手页展示配图方案）                           |
| `/assistant`           | **配图灵感助手**          | 调 `POST /api/assistant/chat`：规则/词典骨架 + 文本标签方案 + 标签初筛 + 向量兜底 → 配图方案；整理方案确认后执行；回复支持「保存方案」 |
| `/design-plan`         | **设计方案库**            | 展示已保存的多组配图方案，支持关键词搜索、查看详情与删除（`/api/design-plan/*`） |
| `/admin/userManage`    | 用户管理（管理员）       | 账号检索、角色标签、删除                                                |
| `/admin/pictureManage` | 图片管理（管理员）       | 审核通过/拒绝、编辑、删除；宽表横向滚动 + 操作列固定                     |
| `/admin/spaceManage`   | 空间管理（管理员）       | 等级/类别、用量进度、分析入口                                           |
| `/spaceUserManage/:id` | 空间成员管理（管理员）   | 添加成员、修改角色、移除成员                                            |
| `/user/login` `/user/register` | 登录 / 注册      | 整屏双栏布局（`meta.layout = 'auth'`，隐藏顶栏/侧栏）                    |

> 说明：原模板里的「用户兑换会员」页已移除 —— 当前后端 `UserController`
> 并没有 `/user/exchange/vip` 接口，保留该页面只会返回错误。

---

## 三、目录结构

```
src/
├─ api/                 # openapi 生成的请求函数 + typings.d.ts（含 /plan、/agent）
├─ components/
│  ├─ analyze/          # 六张分析图表（ECharts / 自绘）
│  ├─ auth/AuthShell.vue# 登录注册的双栏外壳
│  ├─ ui/               # AuroraBackground / PageHeader / EmptyState / BrandLogo
│  ├─ GlobalHeader.vue  # 图片优先顶栏（导航 + 搜索 + 用户菜单）
│  ├─ GlobalSider.vue   # 空间工作台侧栏（我的空间 / 团队空间 / AI 推广卡）
│  ├─ PictureList.vue   # 瀑布流图片墙（骨架屏、悬浮操作、空状态）
│  └─ ...               # 上传、裁剪、扩图、分享、批量编辑弹窗
├─ layouts/BasicLayout.vue  # 顶栏 + 侧栏 + 页脚 + 路由转场 + 回到顶部
├─ pages/               # 路由页面
├─ router/index.ts      # 路由表（全部懒加载，meta.layout / meta.title）
├─ styles/
│  ├─ tokens.css        # 品牌别名：颜色 / 表面 / 圆角 / 间距 / 动效曲线
│  ├─ design-tokens.css # 从仓库根目录 DESIGN.md 导出的 Pinterest 令牌
│  ├─ global.css        # 基础排版、通用类、Ant Design 覆盖、动效、响应式
│  └─ antd-theme.ts     # Ant Design Vue 主题（与 tokens 同色系）
├─ types/               # 第三方库类型补丁（vue-cropper）
├─ utils/               # 文件大小格式化、下载、颜色转换
└─ stores / constants / request.ts / access.ts
```

---

## 四、设计系统约定

| 需求           | 用法                                                                 |
| -------------- | -------------------------------------------------------------------- |
| 页面容器       | `<div class="page">`（`page--narrow` / `page--tight` 控制宽度）        |
| 内容面板       | `class="panel"`（`panel--flush` 去内边距）或 `class="glass"`           |
| 页面标题       | `<PageHeader eyebrow="…" title="…" subtitle="…">` + `#actions` 插槽    |
| 品牌强调文字   | `class="grad-text"`（朱红强调）/ `dark-text`                           |
| 药丸标签       | `chip` / `chip--grad` / `chip--ghost` / `chip--violet` / `chip--danger` |
| 进度环         | `<div class="ring ring--lg" :style="{ '--ring-percent': 25 }">`        |
| 入场动画       | `class="fade-up"`（配合 `animation-delay` 做错落效果）                  |
| 空状态         | `<EmptyState title description>` + `#icon` / `#action` 插槽            |
| 全局背景       | 暖白画布由 `src/styles/tokens.css` 提供                                  |

新增样式请优先使用 `tokens.css` 中的变量，避免硬编码颜色，保证换肤一致。

---

## 五、与后端的接口对应

- `src/api/*Controller.ts` 由 OpenAPI 生成，统一走 `request.ts` 的 axios 实例；
- 未登录（`code === 40100`）时自动跳转登录页并带上 `redirect` 参数；
- 新增的两个 AI 接口手写在 `src/api/planController.ts`、`src/api/agentController.ts`，
  其中 `/agent/chat` 内部会串行调用大模型与向量检索，超时放宽到 120s；
- 权限：`src/access.ts` 里对 `/admin/**` 做管理员校验；空间内的按钮权限读取
  `permissionList`（`picture:edit`、`spaceUser:manage` 等）。

---

## 六、已知事项与可优化点

1. **ant-design-vue 目前是全量引入**（`app.use(Antd)`），构建后 vendor 约 1.4MB gzip 443KB。
   若要进一步瘦身，可引入 `unplugin-vue-components` 做按需加载。
2. ECharts 只在「空间分析」页使用，已通过路由懒加载隔离（`vendor-charts`）。
3. 图片协同编辑依赖后端 `/ws` WebSocket 通道，团队空间下才会启用。
4. `vue-tsc` 类型检查已通过；若后续重新执行 `openapi.config.js` 生成接口文件，
   需要同步检查 `src/api/typings.d.ts` 中新增的类型（尤其 `id` 允许 `number | string`）。
