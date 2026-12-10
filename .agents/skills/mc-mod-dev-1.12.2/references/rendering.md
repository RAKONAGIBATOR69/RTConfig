# 渲染：TESR / 资源布局 / LWJGL3 守则 / GeckoLib legacy

验证日期 2026-10-02。1.12.2 渲染 = 固定函数管线 + `Tessellator` 立即模式；在 Cleanroom（LWJGL3）上有一批语义断裂，见 §3。

## 1. TESR（TileEntitySpecialRenderer）

**概念**：TE 动态渲染器；1.12.2 经 `TileEntityRendererDispatcher` 调度。javadoc 镜像（Forge 1.12.2-14.23.5.2854，第三方镜像、证据等级：镜像）核实的签名：

```java
public abstract class TileEntitySpecialRenderer<T extends TileEntity> {
    public void render(T te, double x, double y, double z, float partialTicks, int destroyStage, float alpha)
    public void renderTileEntityFast(T te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, BufferBuilder buffer)   // FastTESR 路径
    protected void setLightmapDisabled(boolean disabled)   // 注意拼写：小写 m
    public boolean isGlobalRenderer(T te)
    protected void bindTexture(ResourceLocation location)
    protected World getWorld();  public FontRenderer getFontRenderer();
}
```
已知子类（javadoc "Known Subclasses" 列表亲见）：`FastTESR`、`TileEntityChestRenderer`、`TileEntityBannerRenderer` 等——即批渲染走 `FastTESR`（覆写 `renderTileEntityFast`）。TESR 与 TE 的绑定方式（`TileEntityRendererDispatcher.instance` 注册）本轮未核实——**待验证**。

来源：https://nekoyue.github.io/ForgeJavaDocs-NG/javadoc/1.12.2/net/minecraft/client/renderer/tileentity/TileEntitySpecialRenderer.html （验证 2026-10-02）。

## 2. 资源布局（vanilla 实测佐证）

1.12.2 的 assets 目录结构（从本地 RFG 解包的 vanilla 资源实测，`assets/minecraft/` 下）：
```
advancements/  blockstates/  font/  lang/  loot_tables/  models/  recipes/
shaders/  structures/  texts/  textures/
```
- 语言文件是 `.lang` 键值格式：`assets/<modid>/lang/en_us.lang`（**小写+下划线**；注意 forge 自带的是 `en_US.lang` 大写，vanilla 是小写——1.12.2 加载两种大小写，移植时统一用小写）。从 1.21 json lang 生成需转换（Ponder 582fbcb 实测）。
- `loot_tables/`、`recipes/` 是**复数**目录（1.21 datapack 为单数 `loot_table/`、`recipe/`，迁移时注意）——复数结论来自上表实测；单数新名来自 1.21 常识**待验证**。
- blockstate JSON 的 `variants`/`normal` 写法与模型 bake 流程：Forge 1.12.x 官方文档未覆盖该细节（states.md 只讲 Java 侧 IProperty/BlockStateContainer），**待验证**——写之前对照 vanilla blockstates JSON 实例（本地解包目录即有全量样例）。

来源：本仓库 Oritech-Legacy `build/resources/patchedMc/assets/`（vanilla/forge 资源，实测 2026-10-02）。

## 3. LWJGL3 / Cleanroom 渲染守则（本仓库 Flywheel/Ponder 移植实测，全部有修复提交）

1. **Buffer 喂 GL 前必须 `rewind()`**：`glMultMatrixf` 崩 `IllegalArgumentException: Number of remaining elements is 0, must be at least 16`——`FloatBuffer.get(buffer)` 后 position 在末尾（Flywheel 4d8d47bc，PF-006）。
2. **禁用固定函数 GL_LIGHT 来模拟现代光照语义**：1.21 的 `setupLevelDiffuseLighting` 只设 shader 灯光方向；1.12.2 shim 若启用 GL_LIGHT 会把未受光 quad 全部涂黑（Flywheel 86d6912f，PF-007）。
3. **Cleanroom 上裸客户端顶点数组不可靠**：最稳路径是逐顶点喂 vanilla immediate-mode `Tessellator`（Flywheel cc6012d8 源码注释原文："the most reliable path on Cleanroom (raw client vertex arrays are unreliable there)"，PF-008）。
4. **`glVertexPointer` 系必须传 positioned direct buffer，不能传 int offset**：int offset 在 LWJGL2 语义里是 VBO 相对偏移；且设指针前先 `glEnableClientState` 各 array（Flywheel d59dcb58 / baff9356，PF-009）。
5. **PoseStack（JOML）必须手动 push 到真实 GL 矩阵栈**，否则 vanilla Tessellator 绘制不受 GUI 变换（Ponder c54d746/e7a791a，`PonderUI.java:654-657` 注释）。
6. **GUI 正交 z 范围 0..~2000**：1.21 的 z-translate 投影技巧在 1.12.2 会裁剪场景（`PonderUI.java:652` 注释）。
7. 顶点格式缺元素时 `slot()` 返回 -1 需跳过，否则 `buffer.putFloat(offset,...)` 越界（Flywheel bf741320）。
8. 绕过 `BlockModelRenderer`（需要真实世界上下文，schematic 假世界会失败）→ 直接写 `BakedQuad` 光栅化（Ponder 2398d48，`BakedModelBuffererImpl.java`）。
9. 1.12 无可靠 shader pack 钩子（无 Iris/OptiFine 集成点；Flywheel `FlwLibLinkImpl.java:65` 注释）。

## 4. GeckoLib 1.12.2 legacy（3.0.31）

仓库：[bernie-g/geckolib 分支 `1.12`](https://github.com/bernie-g/geckolib/tree/1.12)（`geckos3/GeckoLib` 已 404）；版本 **3.0.31**（gradle.properties + changelog.txt；仓库无 tag；README 自称 "legacy-stable, no longer supported"）；包名 `software.bernie.geckolib3`（core 子模块 `software.bernie.geckolib3.core`，pin 于 geckolib-core@7ec837f）。

**核心签名**（源码逐字）：
```java
public interface IAnimatable {
    void registerControllers(AnimationData data);
    AnimationFactory getFactory();
}
public interface IAnimationTickable {   // 实体用
    void tick(); int tickTimer();
}
public enum PlayState { CONTINUE, STOP }
// AnimationFactory: new AnimationFactory(IAnimatable) / getOrCreateAnimationData(Integer uniqueID)
// AnimationData: addAnimationController(AnimationController)
public class AnimationController<T extends IAnimatable> {
    public AnimationController(T animatable, String name, float transitionLengthTicks,
                               IAnimationPredicate<T> animationPredicate)   // 另有 EasingType/自定义 easing 两构造器
    public void setAnimation(AnimationBuilder builder);
    public void setAnimationSpeed(double animationSpeed);
}
// AnimationBuilder: addAnimation(String name) / addAnimation(String name, boolean shouldLoop) / addAnimation(String name, ILoopType)

// 模型：三个 Location 方法（AnimatedGeoModel / AnimatedTickingGeoModel）
ResourceLocation getAnimationFileLocation(T animatable);
ResourceLocation getModelLocation(T object);
ResourceLocation getTextureLocation(T object);
// 渲染器构造器
new GeoEntityRenderer(RenderManager, AnimatedGeoModel<T>)
new GeoBlockRenderer(AnimatedGeoModel<T>)
new GeoItemRenderer(AnimatedGeoModel<T>)   // 另有 GeoArmorRenderer / GeoReplacedEntityRenderer / GeoLayerRenderer
```

**官方 example（仓库自带，逐字节选）**——实体：
```java
public class GeoExampleEntity extends EntityCreature implements IAnimatable, IAnimationTickable {
    private AnimationFactory factory = new AnimationFactory(this);
    private <E extends IAnimatable> PlayState predicate(AnimationEvent<E> event) {
        event.getController().setAnimation(new AnimationBuilder().addAnimation("animation.bat.fly", true));
        return PlayState.CONTINUE;
    }
    @Override public void registerControllers(AnimationData data) {
        data.addAnimationController(new AnimationController<GeoExampleEntity>(this, "controller", 50, this::predicate));
    }
    @Override public AnimationFactory getFactory() { return this.factory; }
}
```
模型与渲染器（三 Location + `new GeoEntityRenderer(renderManager, new ExampleEntityModel())`）同目录 `software.bernie.example.*`。

**本仓库现代化构建**（geckolib-legacy fork，供 Oritech 依赖）：RFG 2.0.3 + stable_39 + Java 8 字节码（toolchain 21 编译）；shadow relocate `com.eliotlash→software.bernie.shadowed.eliotlash`、`com.fasterxml→...fasterxml`；产物 `software.bernie.geckolib:geckolib-forge-1.12.2:3.1.0-legacy.1`（mavenLocal）；已验证 Cleanroom 0.6.13-alpha server 加载。上游 maven 坐标（repsy）本轮 404——**待验证**，建议直接用本仓库 fork。

来源：https://github.com/bernie-g/geckolib （分支 1.12 tarball 全量核对）；本仓库 geckolib-legacy（验证 2026-10-02）。
