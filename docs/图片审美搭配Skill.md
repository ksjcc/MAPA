# 图片审美搭配 Skill

本项目的配图方案不再只用关键词命中来判断图片，而是引入“主题 Brief + 审美策展 Agent”：

1. **主题理解**：文本大模型先把用户需求翻译成 Theme Brief（主题、氛围、视觉风格、正向线索、负向跑题示例、使用场景）。
2. **多路召回**：沿用标签、关键词、向量/全文语义召回，保留宽泛主题的自由发挥空间。
3. **审美策展**：对每组候选图片做主题契合度、审美质量、组内协调度评审，剔除明显跑题/低质量图片，并给出排序与理由。
4. **方案输出**：每组默认最多 4 张，规划与召回阶段都以“每组尽量凑满 4 张”为目标；当某个方向只有 1~3 张支撑素材时，优先把相近方向合并成更宽的分组（或减少分组数），而不是保留一堆每组的 1~2 张的碎片方向。只有整个图库的相关素材本身不足 4 张时，才返回少于 4 张的结果；不用跑题图片凑数。

## 借鉴的公开 Skill / 工具

- [Omni-Art-Skills / image-art-direction](https://github.com/waterblower/Omni-Art-Skills/blob/main/image-art-direction/SKILL.md)
- [color-theory-palette-harmony-expert](https://github.com/curiositech/some_claude_skills/blob/main/.claude/skills/color-theory-palette-harmony-expert/SKILL.md)
- [image-triage](https://pypi.org/project/image-triage/)
- [pixcull](https://pypi.org/project/pixcull/3.95.0/)

以上规则经过转译，合并为本项目内的 `ImageCurationSkill` 提示词规则和 `CurationJudgeAgent` 评审逻辑。

## Theme Brief 字段

- `theme`：本次配图的主题
- `intent`：用户需求复述
- `mood`：氛围
- `visualStyles`：视觉风格
- `positiveCues`：符合主题的视觉线索
- `negativeCues`：容易跑题的负向示例
- `usage`：海报 / 封面 / 通用配图等

## 评审维度

| 维度 | 含义 |
|---|---|
| themeFit（0~5） | 整体主题契合度；主题宽泛时允许自由发挥，主题明确时排除明显跑题元素 |
| aesthetic（0~5） | 构图、光线、清晰度、主体完整度、色彩舒适度 |
| groupFit（0~5） | 与当前分组方向、组内其他图片的色调、光线、氛围、风格协调度 |
| keep | 只有主题契合度为 0~1 或明显跑题的图片才淘汰；不因为“不是最优”而过度淘汰 |

## 运行链路

```text
用户需求
  → TagPlanAgent 生成 Theme Brief + 多个分组方向
  → PlanValidator 校验并兜底 Theme Brief
  → PlanExecutor 多路召回候选图片
  → CurationJudgeAgent 评审候选图片（文本大模型 + 图片已有 AI 字段）
  → 每组按得分选最多 4 张；方向素材不足 4 张时合并相近方向，保证每组尽量满 4 张
  → PlanNarrativeAgent 为每组已选图片生成作品标题与艺术作品简介式叙述
```

模型调用失败或返回非法 JSON 时，`CurationJudgeAgent` 返回空结果，系统自动回退原有的规则排序，不会阻断配图主链路。

## 作品化文案（标题 + 作品简介）

每组选图完成后，`PlanNarrativeAgent` 会基于该组真实选图信息（AI 描述、标签、场景、主题、色彩）生成：

- `title`：作品标题，展示时前端自动加书名号《》。
- `narrative`：一段艺术作品简介式的中文叙述，从主题、具体画面细节、光线色彩与组内关系展开，不复述检索词。

模型不可用时回退为分组名 + 选图理由，不阻断方案返回。直接找图（FIND）任务不生成作品文案。
