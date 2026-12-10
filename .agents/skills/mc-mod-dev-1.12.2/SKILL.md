---
name: mc-mod-dev-1.12.2
description: Minecraft 1.12.2 mod 开发与移植知识库（Forge / Cleanroom 双环境）。触发短语（中英双语）：1.12.2 mod开发、Minecraft 1.12.2 modding、Forge 1.12.2、Forge移植、port mod to 1.12.2、从 1.21/NeoForge 降级移植、downgrade port、Cleanroom、Cleanroom Loader、CleanMix、MixinBooter、Mixin报错、mixin refmap、JEI集成、JEI 4.x integration、AE2 rv6、Applied Energistics 集成、GeckoLib 1.12.2、动画移植、legacy animation、MCP mappings、stable_39、snapshot_20171003、SRG、reobf、RegistryEvent 注册、TileEntity、方块实体、IEnergyStorage、能量系统、SimpleNetworkWrapper、网络包、@SidedProxy、SideOnly 崩溃、NoClassDefFoundError、modid 冲突、CC BY-NC 素材署名、编译报错 cannot find symbol、映射名找不到。本 skill 面向把现代版本（1.16~1.21+/NeoForge/Fabric）mod 移植回 1.12.2，或在 1.12.2 Forge 与 Cleanroom 上原生开发；包含可自演进的全局踩坑库 knowledge/PITFALLS.md。
---

# mc-mod-dev-1.12.2 — 路由层（薄主文件）

本文件只做路由与全局纪律，不堆 API 细节。所有细节在 `references/`、`conventions/`、`knowledge/`。

## 版本基准（1.12.2 泛用）

- 内容面向 **Minecraft 1.12.2 全系**，不绑定单一构建号；文中 API 自 1.12.2 系列通用。
- 参考构建号：Forge 1.12.2 **latest = 14.23.5.2864，recommended = 14.23.5.2859**（验证于 2026-10-02，files.minecraftforge.net promotions_slim.json）。
- 工具链版本（RFG/unimined/Cleanroom/JEI 等）均注明"截至 YYYY-MM 的有效版本"，过期先查 `_meta.json` 再上网复核。

## Use Case Matrix（场景 → 路径）

| 你正在做的事 | 先读 | 补充 |
|---|---|---|
| 注册方块/物品/世界内容 | `references/forge-api.md` §注册 | `references/mappings.md`（名字对不上时） |
| 写 TileEntity / 机器逻辑 | `references/forge-api.md` §TileEntity | 同文件 §Capabilities |
| 做能量/流体系统 | `references/forge-api.md` §Capabilities·IEnergyStorage | — |
| 写网络包同步 | `references/forge-api.md` §网络 | 线程纪律见同节 |
| 客户端类崩溃（NoClassDefFound 等） | `references/forge-api.md` §@SidedProxy | `knowledge/PITFALLS.md` 按关键词检索 |
| 接 JEI（配方查看器） | `references/integration-jei.md` | — |
| 接 AE2 / 其他生态库 | `references/integration-ae2.md` | — |
| 做动画 / 特殊渲染 / 模型 | `references/rendering.md` | — |
| 写 Mixin 或 Mixin 报错 | `references/cleanroom.md` §Mixin生态 | `knowledge/PITFALLS.md` 搜 refmap |
| Cleanroom 构建打包 | `references/cleanroom.md` §构建 | — |
| 同一 jar 跑 Forge + Cleanroom | `references/cleanroom.md` §双兼容发布 | `conventions/validate.md` |
| 编译报 cannot find symbol（方法名不存在） | `references/mappings.md` §报错速查 | — |
| 从 1.21/现代版降级移植（总流程） | `references/forge-api.md` 三列对照 + `references/mappings.md` | `conventions/checklist.md` |
| 构建验证 / 启动验证 | `conventions/validate.md` | — |
| 写提交信息 | `conventions/commit.md` | — |
| 提交前自检 | `conventions/checklist.md` | 逐项勾选后才能提交 |
| 踩到新坑（任何非平凡错误） | 本文 §生长机制 SOP | 必须执行 |

## 加载指引（按需读取，勿一次全读）

- `references/forge-api.md` — Forge 核心：注册/事件/Capabilities/网络/Proxy/TileEntity/IRecipe，每条 API 含"概念→最小签名→1.21 等价物→来源"。
- `references/cleanroom.md` — Cleanroom 定位、构建模板、CleanMix/MixinBooter/Fugue/ModularUI、双兼容发布。
- `references/integration-jei.md` / `references/integration-ae2.md` — JEI 4.22.0 / AE2 rv6-stable-7 及常用 1.12.2 库速查。
- `references/rendering.md` — TESR、LWJGL3/Cleanroom 渲染守则、模型资源布局、GeckoLib 3.0.31 legacy。
- `references/mappings.md` — MCP 映射体系、stable_39 对照表、编译报错速查。
- `knowledge/PITFALLS.md` — 全局踩坑库（结构化条目，按"触发关键词"全文检索）。

## 硬约束（写任何代码/文档前自查）

1. **反幻觉**：写入任何类名/方法名/签名之前，必须已在一手来源（官方源码、官方文档、Javadoc）中见过；条目末尾标注来源 URL + 验证日期。查不到就写"待验证"，禁止编造。
2. **版本锁定**：API 条目标注适配版本；工具链注"截至 YYYY-MM 有效"。
3. **无 TODO 纪律**：现代 API 在 1.12.2 无对应物时，选最接近的等价实现并在类注释说明取舍；不留 TODO/空实现（源自本仓库移植会话的成熟纪律）。

## 生长机制 SOP（会话结束时必须执行）

1. 回顾本会话出现的**所有非平凡错误**（编译失败、崩溃、资源丢失、合规问题）。
2. 按 `knowledge/PITFALLS.md` 顶部格式起草新条目（症状须摘录原文）。
3. 运行校验：`python scripts/check_skill.py --check-entry <草稿文件>`——检查格式合法性、必备字段、与既有条目的关键词重复率。
   - 校验失败（格式错/严重重复）→ 修格式或与既有条目**合并**（更新症状/修复，不新增编号）。
4. 涉及 API 事实的条目：二次核对来源（抓官方源码/文档）；核对失败 → `验证状态: 待验证`。
5. 通过后追加到 `knowledge/PITFALLS.md`，编号自增（`[PF-###]`）。
6. **每满 50 条**触发一次归档评审：合并相似坑、淘汰已被版本更新解决的条目，评审过程记入 `CHANGELOG.md`。
7. skill 自身结构变更（新增 reference 章节、机制调整）按 SemVer 记入 `CHANGELOG.md`。

## 快速分诊（症状关键词 → PITFALLS）

- `NoClassDefFoundError` / `org/lwjgl/system/Platform` / `SideOnly` → PF-003、PF-005
- `cannot find symbol`（方法名）→ PF-001 + `references/mappings.md` 速查表
- `could not be read ... refmap` → PF-018
- `Number of remaining elements` / `GL ERROR 1282` / 画面涂黑 → PF-006、PF-007
- 方块材质丢失 / assets 路径对不上 → PF-002
- 素材授权 / CC BY-NC → PF-004
