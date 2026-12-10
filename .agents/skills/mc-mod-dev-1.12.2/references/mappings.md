# MCP 映射体系（1.12.2）+ 编译报错速查

验证日期 2026-10-02；差异结论来自**实际下载两版映射 CSV 逐行 diff**（非二手资料）。

## 1. 体系与版本事实

- 1.12 通道（覆盖 1.12/1.12.1/1.12.2，工件后缀 `-1.12`）**唯一 stable = stable_39**；snapshot 共 423 个（20170613 → 20180814）。权威索引：https://maven.minecraftforge.net/de/oceanlabs/mcp/versions.json
- **stable_39 内容 == snapshot_20180814**（三 CSV 按 searge 键排序 diff 完全一致，仅打包日差一天）——即"最新 snapshot"与"stable"在本版本无实质差异。
- **旧 snapshot 已从 Forge maven 下架**（20171003/20170629 均实测 404）；可靠归档是 [Legacy-Fabric/MCPMappingsArchive](https://github.com/Legacy-Fabric/MCPMappingsArchive)（README 自述 versions.json "directly copied from Forge's Maven"，可被 ForgeGradle 直接消费）——见 PF-019。
- AE2 rv6、GeckoLib 原版等大量 1.12.2 老项目用 **snapshot_20171003**——读它们源码时按 §3 表换名。

## 2. SRG ↔ MCP 机制

- 映射 CSV 列头（实测）：`searge,name,side,desc`。SRG 名（`func_xxxxx_x` / `field_xxxxx_x`，Searge 混淆名）是**稳定键**；MCP 名（人类可读）是映射目标；stable 与 snapshot 通道共享同一套 SRG 键，差异只在 MCP 名列。
- 构建时 ForgeGradle/RFG/unimined 自动把源码中的 MCP 名 **reobf 回 SRG** 后打包——所以生产环境反射/方法名以 SRG 为准，开发期 NoClassDef/cannot find 之类问题先想映射层。
- 来源：上述两个 zip 实测 + https://docs.spongepowered.org/stable/en/plugin/internals/mcp-setup.html （验证 2026-10-02）。

## 3. snapshot_20171003 → stable_39 重命名对照（diff 实测，69 方法/64 字段中的代表）

| SRG | snapshot_20171003 名 | stable_39 名 |
|---|---|---|
| `func_82600_a` | `getFront` | `byIndex`（EnumFacing） |
| `func_149663_c`（Block）/`func_77655_b`（Item） | `setUnlocalizedName` | `setTranslationKey` |
| `func_78016_d` | `getTabIconItem` | `createIcon` |
| `func_110624_b` | `getResourceDomain` | `getNamespace` |
| `func_110623_a` | `getResourcePath` | `getPath` |
| `field_110626_a` / `field_110625_b` | `resourceDomain` / `resourcePath` | `namespace` / `path` |
| `func_149708_J` | `getCreativeTabToDisplayOn` | `getCreativeTab` |
| `func_175687_A` | `isBlockIndirectlyGettingPowered` | `getRedstonePowerFromNeighbors` |
| `func_175726_f` / `func_72964_e` | `getChunkFromBlockCoords` / `getChunkFromChunkCoords` | `getChunk`（两个重载同名） |
| `func_72441_c` / `func_72433_c` | `addVector` / `lengthVector` | `add` / `length`（Vec3） |
| `func_176731_b` | `getHorizontal` | `byHorizontalIndex` |
| `func_110121_a` | `isNullOrEmpty` | `isNotEmpty` ⚠ **语义反转** |
| `func_82582_d` | `hasNoTags` | `isEmpty` |
| `field_147299_f` / `field_147367_d` | `gameController` / `serverController` | `client` / `server`（Minecraft 字段） |
| `field_111115_a` | `unlocalizedName` | `translationKey` |

snapshot_20170629 → stable_39 差异更大：117 方法/102 字段（上表为其超集方向）。

## 4. 编译报错速查（cannot find symbol / 方法不存在）

| 报错关键词 | 根因 | 处置 |
|---|---|---|
| `cannot find symbol: method getFront()` 等左列名 | 项目是 stable_39，代码抄自 snapshot_20171003 教程/上游 | 换 §3 表右列名；或全项目 grep 批量替换 |
| 反向：stable 代码放进 snapshot 项目编译失败 | 同上反向 | 同上反向换名，或迁移项目到 stable_39（推荐，见下） |
| `cannot find symbol: method setUnlocalizedName(...)` | 1.13+ 用 `getName`/`descriptionId`，1.12.2 stable_39 是 `setTranslationKey` | 用 `setTranslationKey`；snapshot 教程的 `setUnlocalizedName` 是旧名 |
| 引用 `gameController` 编译失败 | 字段已更名 `client` | 改 `Minecraft.getMinecraft()` 链式获取更稳 |
| 方法名对但仍报错，错误列表巨长 | mappings channel/version 与依赖 jar 的映射代次不一致（如 geckolib-core 用旧 snapshot 编） | 统一全线 stable_39；第三方 lib 用旧映射时，以其发布 jar（SRG 形态）对接而非源码依赖 |
| 下载 mappings 404（snapshot_2017xxxx） | Forge maven 已下架旧 snapshot | 加 Legacy-Fabric 归档仓库，或升级到 stable_39（PF-019） |
| `isNullOrEmpty` 语义反转后逻辑错（编译却通过） | stable_39 改名为 `isNotEmpty` 且**语义相反** | 逐个 review 调用点，禁止盲目重命名 |

## 5. 构建工具的 mappings 写法对照（已核实来源）

| 工具 | 写法 | 出处 |
|---|---|---|
| ForgeGradle 2/3（老项目） | `mappings channel: 'snapshot', version: '20171003-1.12'` | geckolib-legacy 原始构建（本仓库 93b49a5 前） |
| RetroFuturaGradle 2.0.3 | `mappings stable/39` | Oritech-Legacy / geckolib-legacy build.gradle |
| unimined 1.4.43-kappa | `mappings { mcp("stable", "39-1.12") }` | CleanroomModTemplate + Flywheel/Ponder |

**纪律**：新项目一律 stable_39；只有"读上游老源码"时才需要 §3 的换算视角。改 mappings 后 `clean` + 重新 setup（decompile 缓存按映射代次缓存）。

来源：https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp_stable/39-1.12/mcp_stable-39-1.12.zip ；https://raw.githubusercontent.com/Legacy-Fabric/MCPMappingsArchive/master/mcp_snapshot/20171003-1.12/mcp_snapshot-20171003-1.12.zip ；`.../mcp_snapshot/20170629-1.12/mcp_snapshot-20170629-1.12.zip` ；本仓库 geckolib-legacy 93b49a5（验证 2026-10-02）。
