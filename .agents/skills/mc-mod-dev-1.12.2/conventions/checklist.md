# 提交前 Checklist（逐项勾选，全部通过才能 commit）

复制本节到 PR/commit 描述或直接对照打勾。

## A. 编译与产物
- [ ] `gradlew build` 通过，无 warning 级以上的映射/弃用爆炸（新增部分）
- [ ] 生产产物为 reobf（SRG）jar；双兼容目标下字节码 = Java 8（major 52）
- [ ] mappings 全线 stable_39（无 snapshot 混入；若引用旧映射第三方源码已按 mappings.md §3 换名）

## B. SideOnly / 物理端审查（PF-003 预防）
- [ ] `grep -rn "@SideOnly" src/main/java` 逐个确认：被标注类**只**从客户端专属类（proxy/渲染/TESR/GUI）引用
- [ ] common 路径（TileEntity 逻辑、网络包 handler、Capability、事件订阅）**零**客户端类引用（`Minecraft`、`Render*`、`GuiScreen`、TESR 类等）
- [ ] 网络包 handler 里访问客户端内容一律 `DistExecutor` 不可用 → 1.12.2 用 `FMLCommonHandler.instance().getSide()`/`world.isRemote` 分支 + 仅客户端类放 proxy（对应 forge-api.md §4）
- [ ] 服务端启动冒烟：`runServer` 至 `Done`（SideOnly 错误最常在专用服务端暴露）

## C. modid 与资源一致性（PF-002 预防）
- [ ] modid 唯一：与依赖清单/同环境其他 mod 无冲突（启动日志 `identified N mods` 数量符合预期，无 duplicate modid 警告）
- [ ] 所有引用走 `MOD_ID` 常量（含连字符 modid 如 `oritech-legacy`：assets 路径、mixins 文件名、`@Mod.EventBusSubscriber(modid=...)`、capability/网络通道名一致）
- [ ] 资源路径 = `assets/<modid>/...`：blockstates/models/lang/textures/recipes 逐一对上（vanilla 布局参照 rendering.md §2）
- [ ] 语言文件为 `.lang` 小写（`en_us.lang`）；新增所有 key 都有 en_us 条目（`grep` 对照）

## D. 许可证与署名完整性（PF-004 预防）
- [ ] 上游 LICENSE 原文保留在仓库（MIT/CC0/LGPL3 各按原样；双许可并存时两份都留，参照 geckolib-legacy）
- [ ] 第三方素材清单完整：README Credits 逐项列出 素材→来源→许可证（CC BY-NC 4.0 素材须显式标注 **非商业**限制与作者）
- [ ] 商标/项目名处理：若上游 README 有商标声明，移植 README 同步声明归属；改名分发的，注明 fork 关系
- [ ] 新引入第三方代码/库：commit 用 `asset` type + `License-Notice` footer（见 commit.md）

## E. 行为防御（1.12.2 特有）
- [ ] `createTileEntity`/`getTileEntity` 调用点 null 防御（PF-012）
- [ ] registry 反查前 `containsKey`（PF-027 同类）
- [ ] tooltip 修改写回**原** `List<String>`（PF-014）
- [ ] GUI 期间的按键状态用 `Keyboard.isKeyDown` 轮询而非 KeyBinding 快照（PF-013）
- [ ] 网络包 `onMessage` 用 `addScheduledTask` 切主线程后再碰世界
- [ ] 1.21 flattened 方块名已逆映射为 1.12 metadata 方块+property（PF-015，对照 Ponder remapPalette 范式）

## F. Mixin（如适用）
- [ ] mixins.json 的 `package`/`refmap` 字段正确；生产 jar 内 refmap 真实存在（PF-018）
- [ ] 引导方式为 MixinConfigs/MixinConnector（MixinBooter ≥11），未使用已弃用 IEarly/ILateMixinLoader 新增代码
- [ ] dev 环境 refmap 警告已确认可忽略（mixins 列表非空时不可忽略）

## G. 知识库回写
- [ ] 本会话非平凡错误已起草 PITFALLS 条目并跑 `python scripts/check_skill.py --check-entry <draft>` 通过（或与既有条目合并）
- [ ] 提交信息符合 commit.md（port/art/asset 类型、footer 完整）
- [ ] `python scripts/check_skill.py` 全库校验通过

---
**勾选原则**：任何一项无法确认时，回到 `conventions/validate.md` 对应阶段补验证；不允许"应该没问题"式勾选。
