# PITFALLS — 全局踩坑知识库（自演进）

条目格式（新增必须遵守，`scripts/check_skill.py` 按此校验）：

```
### [PF-编号] 标题
- 症状：编译错误/运行时崩溃的具体表现（尽量原文摘录）
- 根因：一句话
- 修复：一句话
- 触发关键词：中英双语标签，逗号分隔（≥2 个，用于全局检索与查重）
- 来源：会话日期 / issue 链接 / commit / URL
- 验证状态：已验证 / 待验证
```

生长规则（同 SKILL.md §生长机制 SOP）：会话结束回顾错误 → 起草条目 → `python scripts/check_skill.py --check-entry <draft>` 校验（格式/字段/查重）→ 通过则追加（编号自增），重复则**合并**既有条目 → 涉及 API 事实须二次核对来源，失败降级"待验证" → 每满 50 条做一次归档评审并记 CHANGELOG。

---

## 环境与启动

### [PF-001] stable_39 与旧 snapshot 映射方法名不同，批量编译报错
- 症状：`error: cannot find symbol: method getFront()`、`setUnlocalizedName(...)`、`getTabIconItem()`、`getResourceDomain()` 等批量报错（geckolib-legacy 迁移 stable_39 时实测 4 类）
- 根因：老教程/上游源码用 snapshot_20171003 名，项目映射是 stable_39；两通道有 69 方法/64 字段重命名差异
- 修复：按映射对照表换名（getFront→byIndex、setUnlocalizedName→setTranslationKey、getTabIconItem→createIcon、getResourceDomain→getNamespace 等，全表见 references/mappings.md §3）
- 触发关键词：stable_39, snapshot_20171003, mappings, cannot find symbol, getFront, byIndex, setTranslationKey, 映射重命名
- 来源：本仓库 geckolib-legacy commit 93b49a5（2026-10-01）；在线 CSV 双版 diff 复核（Forge maven + Legacy-Fabric 归档，2026-10-02）
- 验证状态：已验证

### [PF-002] modid 与资源路径不一致导致材质/模型丢失
- 症状：方块紫黑棋盘格、模型缺失、`@ObjectHolder` 注入 null、mixin json 找不到；或与他 mod 撞 modid 报 duplicate
- 根因：modid 字符串散落硬编码（尤其带连字符的 modid 如 `oritech-legacy`），assets 路径/EventBusSubscriber(modid)/mixin 文件名与 `MOD_ID` 常量不一致
- 修复：所有引用统一走 `MOD_ID` 常量；对照 `assets/<modid>/` 逐目录检查（checklist.md §C）
- 触发关键词：modid, duplicate modid, assets 路径, 连字符, hyphen, MOD_ID, 材质丢失, ObjectHolder null
- 来源：Oritech-Legacy `docs/migration-1.12.2.md` 第 8 行起的专项约定（2026-10）
- 验证状态：已验证

### [PF-003] @SideOnly 客户端类在专用服务端触发 NoClassDefFoundError
- 症状：专用服务端启动/运行时 `java.lang.NoClassDefFoundError`，堆栈指向带 `@SideOnly(Side.CLIENT)` 的类；单人/客户端正常
- 根因：FML 在错误物理端剥离 `@SideOnly` 标注类的引用，common 代码路径（TE 逻辑、网络 handler、事件）触达客户端类即崩
- 修复：客户端类只经 client proxy/客户端专属渲染类引用；common 路径用 `world.isRemote` 分支隔离（审查法见 checklist.md §B）
- 触发关键词：SideOnly, NoClassDefFoundError, dedicated server, 服务端崩溃, physical side, 客户端类泄漏
- 来源：任务背景通识（1.12.2 社区高频坑，机制确凿但具体崩溃原文未在本地留档，留档后升级已验证）；本仓库 6 项目未复现
- 验证状态：待验证

### [PF-004] CC BY-NC 素材未署名即分发
- 症状：无直接崩溃；分发后构成许可证违约（CC BY-NC 4.0 素材用于带商业可能的场合且未署名）
- 根因：移植时只搬了代码 LICENSE，遗漏第三方素材的独立署名义务（素材与代码许可不同：techarium 素材 CC BY-NC 4.0，malcolmriley CC BY 4.0，代码 CC0）
- 修复：README Credits 逐项维护 素材→来源→许可证 清单并随分发保留；引入用 `asset` type + `License-Notice` footer（commit.md）
- 触发关键词：CC BY-NC, 素材署名, license, credits, 许可证合规, trademark, 商标
- 来源：Oritech-Legacy README.md:166-171 Credits 实录（2026-10）
- 验证状态：已验证

### [PF-005] Cleanroom 启动 NoClassDefFoundError: org/lwjgl/system/Platform
- 症状：FATAL `NoClassDefFoundError: org/lwjgl/system/Platform`（org.lwjgl.Sys.<clinit> 处），启动即死
- 根因：手维护的 classpath.txt 缺 LWJGL3 核心 jar（`lwjgl-3.4.1-unsafe.jar`），只有 glfw/jemalloc/openal 等外围
- 修复：弃用手写 classpath，用 Cleanroom 安装器生成的完整 args 与 `versions/1.12.2-Cleanroom/1.12.2-Cleanroom.jar` 启动
- 触发关键词：org.lwjgl.system.Platform, LWJGL, classpath.txt, Cleanroom 启动失败, lwjgl unsafe jar, Foundation launcher
- 来源：Oritech-Legacy `run-cleanroom/cleanroom-run.log:29-36`（2026-10-01）
- 验证状态：已验证

## 渲染（LWJGL2→3 / 固定管线）

### [PF-006] glMultMatrixf 崩 "Number of remaining elements is 0, must be at least 16"
- 症状：`IllegalArgumentException: Number of remaining elements is 0, must be at least 16`（glMultMatrixf ← PoseStack.applyAsModelView，crash-2026-10-02_04.13.14-client.txt 原文）
- 根因：`FloatBuffer.get(buffer)` 复制后 position 在末尾，未回卷即传入 LWJGL3（Checks.checkBuffer 要求 remaining≥16）
- 修复：传入前 `buffer.rewind()`（Flywheel 4d8d47bc，PoseStack.java:80-84）
- 触发关键词：glMultMatrixf, remaining elements, FloatBuffer, rewind, buffer position, LWJGL3 检查
- 来源：cleanroom-test crash-reports + Flywheel 修复提交（2026-10-02）
- 验证状态：已验证

### [PF-007] 移植现代光照语义后画面未受光区域全黑
- 症状：渲染全黑/大片黑面，无崩溃（GL ERROR 1282 伴随出现）
- 根因：1.21 `setupLevelDiffuseLighting` 只设 shader 灯光方向；1.12.2 shim 照抄并启用固定函数 GL_LIGHT，未受光 quad 全黑
- 修复：1.12.2 shim 必须**禁用**固定函数 GL 灯（Flywheel 86d6912f，RenderSystem.java:162-163 注释）
- 触发关键词：GL_LIGHT, 画面涂黑, fixed function lighting, setupLevelDiffuseLighting, diffuse lighting 移植
- 来源：Flywheel 修复提交 86d6912f（2026-10-02）
- 验证状态：已验证

### [PF-008] Cleanroom 上裸客户端顶点数组渲染不可靠
- 症状：MeshData.drawArrays 画不出/画错，Cleanroom 上尤其不稳
- 根因：Cleanroom（LWJGL3 运行时）下 raw client vertex arrays 路径不可靠（源码注释原文 "the most reliable path on Cleanroom (raw client vertex arrays are unreliable there)"）
- 修复：逐顶点喂 vanilla immediate-mode `Tessellator`（Flywheel cc6012d8，MeshData.java:30-32）
- 触发关键词：vertex array, Tessellator, immediate mode, Cleanroom 渲染, drawArrays, MeshData
- 来源：Flywheel 修复提交 cc6012d8（2026-10-02）
- 验证状态：已验证

### [PF-009] glVertexPointer 传 int offset 无效
- 症状：指针设置后渲染乱/崩，或无声失败
- 根因：int offset 在 LWJGL2 语义里是 VBO 相对偏移；client-side vertex arrays 必须传 positioned direct buffer；且须先 `glEnableClientState` 各 array
- 修复：改传 positioned direct buffer + 先 enable client state（Flywheel d59dcb58 + baff9356，VertexFormat.java 注释）
- 触发关键词：glVertexPointer, direct buffer, int offset, VBO 偏移, glEnableClientState, LWJGL2 语义
- 来源：Flywheel 修复提交（2026-10-02）
- 验证状态：已验证

### [PF-010] GuiGraphics.blit int 重载自递归 StackOverflow
- 症状：调用 blit 后栈溢出/行为异常（无限递归）
- 根因：9 个 int 参数的重载被 Java 重载解析再次解析到自身
- 修复：显式 `(float) uOffset` 强转调 float 重载（Flywheel 8c787e39）
- 触发关键词：blit, overload resolution, 无限递归, GuiGraphics, int float 重载, StackOverflowError
- 来源：Flywheel 修复提交 8c787e39（2026-10-02）
- 验证状态：已验证

### [PF-011] shim 类字段初始化时机捕获 stale 引用
- 症状：`Screen.minecraft` 等桥接字段为 null/过期实例，NPE 散发
- 根因：字段初始化器在注入时机捕获的引用是 stale 的
- 修复：改在 `setWorldAndResolution` 等生命周期回调里刷新（Flywheel 65cb6c7e）
- 触发关键词：shim, field initialization, stale reference, Screen.minecraft, setWorldAndResolution, 桥接层
- 来源：Flywheel 修复提交 65cb6c7e（2026-10-02）
- 验证状态：已验证

### [PF-012] 1.12.2 createTileEntity 可返回 null（1.21 BlockEntity 不会）
- 症状：备份/恢复 schematic world 时 `v.writeToNBT` NPE（PonderUI 打开即崩）
- 根因：1.21 代码假设 BlockEntity 非 null；1.12.2 `createTileEntity` 可返回 null
- 修复：所有 `getTileEntity/createTileEntity` 结果 null 防御（Ponder 2d93cf7，SchematicLevel.java:146-155 / PonderLevel.java:80-86）
- 触发关键词：TileEntity null, createTileEntity, NPE, BlockEntity 迁移, 空指针防御
- 来源：Ponder 修复提交 2d93cf7（2026-10-02）
- 验证状态：已验证

### [PF-013] KeyBinding 状态在 GUI 打开期间 stale
- 症状：GUI 打开时按键状态读不到（isDown 恒 false/不更新），快捷键失灵
- 根因：`KeyMapping.isDown()`/`Minecraft#hasControlDown` 在 GUI 打开期间不更新
- 修复：`org.lwjgl.input.Keyboard.isKeyDown(mapping.getKeyCode())` 原始轮询（Ponder 582fbcb / Oritech MachineAddonBlock.java:357-360 同解法）
- 触发关键词：KeyBinding stale, isKeyDown, Keyboard 轮询, hasControlDown, GUI 输入
- 来源：Ponder/Oritech 修复提交（2026-10-02）
- 验证状态：已验证

### [PF-014] tooltip 追加行被丢弃（List<String> 写回）
- 症状：tooltip 附加行不显示
- 根因：1.12.2 tooltip 是 `List<String>`；Ponder 内部把转换出的 ITextComponent 追加到副本上，未写回真实 list
- 修复：String→ITextComponent→append→`getFormattedText()` 写回**传入的原 list**（Ponder 3d38e25，PonderMod.java:63-73）
- 触发关键词：tooltip, List of String, ITextComponent, getFormattedText, addInformation 写回
- 来源：Ponder 修复提交 3d38e25（2026-10-02）
- 验证状态：已验证

### [PF-015] 1.21 flattened 方块名在 1.12.2 不存在（palette 逆映射）
- 症状：加载 1.21 导出的 schematic/结构时方块丢失或报未知方块
- 根因：1.13 flattening 把 metadata 方块拆成独立 id，1.12.2 没有这些 id
- 修复：逆映射表：`xxx_concrete`→`minecraft:concrete`+`color` 属性；`xxx_stained_glass`→`stained_glass`+color；`polished_andesite`→`stone`+`variant=smooth_andesite`；未知 create:*→`iron_block` 兜底（Ponder da25e76 remapPalette，PonderSceneRegistry.java:159-193）
- 触发关键词：flattening, concrete, stained_glass, metadata 方块, palette remap, 1.21 方块名
- 来源：Ponder 修复提交 da25e76（2026-10-02）
- 验证状态：已验证

### [PF-016] Gradle 9 增量编译在 JDK 8 编译器上 NPE
- 症状：构建 NPE（`org.gradle.internal.compiler.java.IncrementalCompileTask`）
- 根因：Gradle 9 的 javac 增量钩子与 JDK 8 工具链不兼容
- 修复：`options.incremental = false` + 用 toolchain 21 编 Java 8 字节码（geckolib-legacy build.gradle:20-21,134-137）
- 触发关键词：Gradle 9, JDK 8, incremental compile, IncrementalCompileTask, NPE 构建
- 来源：geckolib-legacy 93b49a5（2026-10-01）
- 验证状态：已验证

### [PF-017] shadow fat jar 未 reobf，生产环境 NoClassDef/崩溃
- 症状：开发环境正常，打出的 fat jar 放进生产 mods 崩溃（方法找不到类）
- 根因：开发跑 deobf（MCP 名），生产按 SRG 对齐；shadow 只打包不重混淆
- 修复：fat jar 后接 MCP→SRG reobf（geckolib-legacy 手工 reobfShadowJar；Oritech 用 reobfJar 产物入 mods，build.gradle:124-138）
- 触发关键词：shadow, reobf, SRG, fat jar, 生产环境崩溃, dev 与产物不一致
- 来源：geckolib-legacy build.gradle:90-109 + Oritech build.gradle（2026-10）
- 验证状态：已验证

### [PF-018] mixin refmap "could not be read" 警告
- 症状：`Reference map 'mixins.<modid>.refmap.json' for mixins.<modid>.json could not be read. If this is a development environment you can ignore this message`
- 根因：dev 环境无 refmap 属正常（SRG=MCP 同名）；但 mixin 列表非空时，生产 jar 缺 refmap 会导致映射失效
- 修复：dev 忽略；生产构建必须生成并打包真实 refmap（`modUtils.enableMixins(mixin, 'refmap名')`）
- 触发关键词：refmap, could not be read, mixin 警告, mixinbooter, 生产 mixin 失效
- 来源：Oritech run-cleanroom 日志 + MixinBooter README（2026-10-02）
- 验证状态：已验证

### [PF-019] 旧 snapshot 映射从 Forge maven 下载 404
- 症状：构建期 mappings 依赖 404（snapshot_20171003/20170629 等）
- 根因：Forge maven 已下架旧 snapshot（stable/20180814 仍在）；原 mcpbot 导出站也 502
- 修复：加 Legacy-Fabric/MCPMappingsArchive 归档仓库，或（推荐）迁移 stable_39（内容 == snapshot_20180814）
- 触发关键词：snapshot 404, mappings 下载失败, Legacy-Fabric, MCPMappingsArchive, mcpbot 下线
- 来源：Forge maven 实测 404 + 归档仓库 README（2026-10-02）
- 验证状态：已验证

## 生态 API 事实

### [PF-020] JEI 1.12.2 的 IModPlugin 没有 getPluginUid()
- 症状：从新版本 JEI 插件移植时 `@Override` 报 method does not override / 无法编译
- 根因：`getPluginUid()` 是 1.13+ API；1.12.2（最终版 4.22.0）的 IModPlugin 全是 default 方法（register/onRuntimeAvailable 等）
- 修复：删除该方法，插件类只留 `@JEIPlugin` + 无参构造 + 按需覆写 default 方法（references/integration-jei.md）
- 触发关键词：JEI, getPluginUid, IModPlugin, method does not override, JEI 降级移植
- 来源：mezz/JustEnoughItems 分支 1.12 源码逐字核实（2026-10-02）
- 验证状态：已验证

### [PF-021] MixinBooter 11.0 起 ILateMixinLoader 已弃用
- 症状：按旧教程实现 IEarly/ILateMixinLoader 后被标记弃用/在 11.x 下行为异常
- 根因：MixinBooter 11.0 移除 early/late 划分，官方改用 manifest `MixinConfigs` + `MixinConnector`（IMixinConnector.connect）
- 修复：改 manifest 引导（cleanroom.md §3 有逐字示例）；wiki 旧页已过期，以 GitHub README 为准
- 触发关键词：ILateMixinLoader, MixinBooter 11, deprecated, MixinConfigs, MixinConnector, mixin 引导
- 来源：MixinBooter README（11.17）逐字（2026-10-02）
- 验证状态：已验证

### [PF-022] DefaultSuperByteBuffer formatSize 未初始化除零
- 症状：`ArithmeticException: / by zero`（stride 相关）
- 根因：构造器未初始化 formatSize（stride 为 0）
- 修复：`formatSize = TemplateMesh.BYTE_STRIDE`（Ponder 25bed30）
- 触发关键词：formatSize, stride, 除零, ArithmeticException, DefaultSuperByteBuffer, TemplateMesh
- 来源：Ponder 修复提交 25bed30（2026-10-02）
- 验证状态：已验证

### [PF-023] vanilla BlockModelRenderer 需要真实世界上下文
- 症状：schematic/假世界里渲染方块失败或输出错乱
- 根因：`BlockModelRenderer` 需要真实 world 上下文取光照/状态
- 修复：绕过 renderer，直接写 `BakedQuad` 光栅化（Ponder 2398d48，BakedModelBuffererImpl.java）
- 触发关键词：BlockModelRenderer, BakedQuad, 假世界, schematic 渲染, 光栅化
- 来源：Ponder 修复提交（2026-10-02）
- 验证状态：已验证

### [PF-024] PoseStack 须 push 到真实 GL 矩阵栈；GUI z 范围不同
- 症状：GUI 内场景方块按未变换坐标绘制（错位）；或场景被裁剪
- 根因：JOML PoseStack 不自动进 GL 栈，vanilla Tessellator 绘制不受其变换；且 1.12.2 GUI 正交 z 映射 0..~2000，1.21 的 z-translate 技巧会裁剪场景
- 修复：绘制前把 pose push 到真实 GL 矩阵栈（PonderUI.java:654-657 注释）；z 位移按 1.12 范围重算
- 触发关键词：PoseStack, GL matrix stack, GUI z 范围, ortho 裁剪, 场景变换, PonderUI
- 来源：Ponder c54d746/e7a791a（2026-10-02）
- 验证状态：已验证

### [PF-025] Cleanroom 移植边界：jakarta/ASM9/final 反射/Guava33
- 症状：各类 `ClassNotFoundException: javax.*`、反射设 final 字段失效、Guava/fastutil 行为异常（仅 Cleanroom 触发）
- 根因：Cleanroom 运行时现代化（javax→jakarta、ASM9、Guava 33、fastutil load factor 1 崩、sun.reflect.Reflection 移除、final 字段不可反射写）
- 修复：按官方 porting 页替换（jakarta 坐标、getStackTrace、AT、Opcodes.ASM9）；逐项清单见 references/cleanroom.md §1
- 触发关键词：jakarta, javax 迁移, ASM9, final field 反射, Guava 33, fastutil, Cleanroom 兼容边界
- 来源：cleanroommc.com/wiki/cleanroom-mod-development/porting（2026-10-02）
- 验证状态：已验证

### [PF-026] vanilla 容器不是桥接 Screen（instanceof 检测漏判）
- 症状：tooltip hover 检测等在原版 GuiContainer 上失效
- 根因：`instanceof Screen`（桥接类）判断漏掉未走桥接的 vanilla GuiContainer
- 修复：放宽为任意 `GuiScreen`（Ponder 4afb0ec）
- 触发关键词：GuiContainer, instanceof, GuiScreen, tooltip hover, 桥接 Screen
- 来源：Ponder 修复提交 4afb0ec（2026-10-02）
- 验证状态：已验证

### [PF-027] registry 反查前未 containsKey 防御
- 症状：scene id 反查 `Item.REGISTRY` 抛异常/返回 null
- 根因：移植后 id 语义变化（如 scene id 由标题派生而非物品 id），反查必失败
- 修复：反查前 `containsKey` 防御；语义变化处直接传对象而非 id（Ponder 773eede）
- 触发关键词：containsKey, registry 反查, scene id, Item.REGISTRY, 语义变化
- 来源：Ponder 修复提交 773eede（2026-10-02）
- 验证状态：已验证

### [PF-028] Git Bash 下 grep 输出带 CRLF 污染管道
- 症状：grep 结果经管道传给 xargs/循环后路径解析失败（行尾多 `\r`）
- 根因：Windows Git Bash 的 grep 输出保留 CRLF
- 修复：管道中加 `tr -d '\r'`
- 触发关键词：CRLF, Git Bash, grep, tr -d, 管道污染
- 来源：Oritech-Legacy docs/migration-1.12.2.md 流程记录（2026-10）
- 验证状态：已验证
