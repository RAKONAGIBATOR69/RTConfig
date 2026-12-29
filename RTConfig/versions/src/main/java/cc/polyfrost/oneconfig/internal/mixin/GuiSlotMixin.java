package cc.polyfrost.oneconfig.internal.mixin;

//#if MC<=11202
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.gui.IRtControlsSlot;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMenuSkinRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.ServerListEntryLanScan;
import net.minecraft.client.gui.ServerSelectionList;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.IntBuffer;

@Mixin(GuiSlot.class)
public abstract class GuiSlotMixin implements IRtControlsSlot {
    @Shadow
    protected int left;
    @Shadow
    protected int right;
    @Shadow
    protected int top;
    @Shadow
    protected int bottom;
    @Shadow
    public int width;
    @Shadow
    public int height;
    @Shadow
    protected int slotHeight;
    @Shadow
    protected int mouseX;
    @Shadow
    protected int mouseY;
    @Shadow
    protected float amountScrolled;
    @Shadow
    protected boolean showSelectionBox;

    @Shadow
    protected abstract int getSize();

    @Shadow
    protected abstract int getContentHeight();

    @Shadow
    public abstract int getListWidth();

    @Shadow
    protected abstract int getScrollBarX();

    @Shadow
    protected abstract boolean isSelected(int slotIndex);

    @Shadow
    protected abstract void drawSlot(int entryID, int p_180791_2_, int p_180791_3_, int p_180791_4_, int mouseXIn, int mouseYIn);

    @Unique
    private boolean rtconfig$prevScissorEnabled = false;
    @Unique
    private final IntBuffer rtconfig$prevScissorBox = BufferUtils.createIntBuffer(16);
    @Unique
    private boolean rtconfig$hiddenVanillaChrome = false;
    @Unique
    private boolean rtconfig$suppressedSelectionFlag = false;
    @Unique
    private boolean rtconfig$savedShowSelection = true;

    @Override
    public void rtconfig$setSlotBounds(int top, int bottom) {
        this.top = top;
        this.bottom = bottom;
    }

    @Unique
    private void rtconfig$syncSlotBounds() {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        if (!RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)
                && !RTConfigMenuSkinRenderer.isControlsScreen(mc.currentScreen)) {
            return;
        }
        float[] rect = RTConfigMenuSkinRenderer.computeGlassFrameRect(mc.currentScreen, this.width, this.height);
        this.top = Math.round(rect[4]);
        this.bottom = Math.round(rect[5]);
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$syncBoundsOnMouseInput(CallbackInfo ci) {
        rtconfig$syncSlotBounds();
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) return;
        if (Mouse.getEventButton() != 0 || !Mouse.getEventButtonState()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        if (mc.displayWidth > 0 && mc.displayHeight > 0 && this.width > 0 && this.height > 0) {
            float starMx = Mouse.getEventX() * this.width / (float) mc.displayWidth;
            float starMy = this.height - Mouse.getEventY() * this.height / (float) mc.displayHeight - 1f;
            if (starMy >= this.top && starMy <= this.bottom
                    && (RTConfigMenuSkinRenderer.tryHandleServerMoveClick(mc.currentScreen, starMx, starMy)
                    || RTConfigMenuSkinRenderer.tryHandleFavoriteStarClick(mc.currentScreen, starMx, starMy))) {
                ci.cancel();
                return;
            }
        }
        boolean handleBar = RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)
                || RTConfigMenuSkinRenderer.isControlsScreen(mc.currentScreen);
        if (!handleBar) return;
        if (mc.displayWidth <= 0 || mc.displayHeight <= 0 || this.width <= 0 || this.height <= 0) return;

        float mx = Mouse.getEventX() * this.width / (float) mc.displayWidth;
        float my = this.height - Mouse.getEventY() * this.height / (float) mc.displayHeight - 1f;
        float[] sbGeom = RTConfigMenuSkinRenderer.computeScrollbarGeometry(
                this.top, this.bottom, this.getScrollBarX(), this.amountScrolled, this.getContentHeight());
        if (sbGeom == null) return;

        float trackTop = sbGeom[0];
        float trackH = sbGeom[1];
        float innerTop = sbGeom[2];
        float innerH = sbGeom[3];
        float thumbTop = sbGeom[4];
        float thumbH = sbGeom[5];
        float barX = sbGeom[6];
        boolean hasArrows = sbGeom[7] > 0.5f;

        if (mx < barX - 6f || mx > barX + 10f) return;
        float maxScroll = Math.max(0f, this.getContentHeight() - Math.max(1, this.bottom - this.top));
        if (maxScroll <= 0f) return;

        float step = Math.max(22f, this.slotHeight);
        float page = Math.max(40f, (this.bottom - this.top) * 0.7f);
        if (hasArrows && my >= trackTop - 2f && my <= innerTop) {
            this.amountScrolled = Math.max(0f, this.amountScrolled - step);
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.10f);
            ci.cancel();
        } else if (hasArrows && my >= innerTop + innerH && my <= trackTop + trackH + 2f) {
            this.amountScrolled = Math.min(maxScroll, this.amountScrolled + step);
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.94f);
            ci.cancel();
        } else if (my >= innerTop && my < thumbTop) {
            this.amountScrolled = Math.max(0f, this.amountScrolled - page);
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(1.04f);
            ci.cancel();
        } else if (my > thumbTop + thumbH && my <= innerTop + innerH) {
            this.amountScrolled = Math.min(maxScroll, this.amountScrolled + page);
            RTConfigAssetBridgeImpl.INSTANCE.playUiSound(0.98f);
            ci.cancel();
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), require = 0)
    private void rtconfig$onDrawScreenHead(int mouseXIn, int mouseYIn, float partialTicks, CallbackInfo ci) {
        rtconfig$hiddenVanillaChrome = false;
        rtconfig$suppressedSelectionFlag = false;
        rtconfig$prevScissorEnabled = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (rtconfig$prevScissorEnabled) {
            rtconfig$prevScissorBox.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, rtconfig$prevScissorBox);
        }
        rtconfig$syncSlotBounds();
        RTConfigMenuSkinRenderer.beginSlotFrame();
        if (RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            this.rtconfig$savedShowSelection = this.showSelectionBox;
            this.showSelectionBox = false;
            this.rtconfig$suppressedSelectionFlag = true;
        }
    }

    @Redirect(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiSlot;func_148135_f()I"
            ),
            require = 0
    )
    private int rtconfig$suppressVanillaScrollbarTrack(GuiSlot instance) {
        if (RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && (RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)
                    || RTConfigMenuSkinRenderer.isControlsScreen(mc.currentScreen))) {
                return 0;
            }
        }
        return ((GuiSlotMixin) (Object) instance).rtconfig$callGetMaxScroll();
    }

    @org.spongepowered.asm.mixin.Shadow
    public abstract int func_148135_f();

    @Unique
    private int rtconfig$callGetMaxScroll() {
        return this.func_148135_f();
    }

    @Inject(
            method = "drawScreen",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiSlot;overlayBackground(IIII)V",
                    ordinal = 1,
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private void rtconfig$hideVanillaFadeAndScrollbar(int mouseXIn, int mouseYIn, float partialTicks, CallbackInfo ci) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && (RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)
                || RTConfigMenuSkinRenderer.isControlsScreen(mc.currentScreen))) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, 0, 0, 0);
            rtconfig$hiddenVanillaChrome = true;
        }
    }

    @Inject(method = "drawScreen", at = @At("RETURN"), require = 0)
    private void rtconfig$onDrawScreenReturn(int mouseXIn, int mouseYIn, float partialTicks, CallbackInfo ci) {
        if (rtconfig$suppressedSelectionFlag) {
            this.showSelectionBox = this.rtconfig$savedShowSelection;
            rtconfig$suppressedSelectionFlag = false;
        }
        if (rtconfig$hiddenVanillaChrome) {
            if (rtconfig$prevScissorEnabled) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
                GL11.glScissor(
                        rtconfig$prevScissorBox.get(0),
                        rtconfig$prevScissorBox.get(1),
                        rtconfig$prevScissorBox.get(2),
                        rtconfig$prevScissorBox.get(3)
                );
            } else {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            }
            rtconfig$hiddenVanillaChrome = false;
        }
        if (RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            RTConfigMenuSkinRenderer.renderSlotPostOverlay(
                    this.width, this.height,
                    this.top, this.bottom,
                    this.getScrollBarX(),
                    this.amountScrolled,
                    this.getContentHeight(),
                    this.getSize(),
                    mouseXIn, mouseYIn
            );
        }
    }

    @Inject(method = "getListWidth", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$adjustListWidth(CallbackInfoReturnable<Integer> cir) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        if (RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)) {
            cir.setReturnValue(RTConfigMenuSkinRenderer.computeSlotListWidth(this.width, this.height));
        } else if (RTConfigMenuSkinRenderer.isControlsScreen(mc.currentScreen)) {
            // Preserve vanilla 220 width so KeyEntry's [x-45 .. x+240] span stays visually centered inside the glass frame
            cir.setReturnValue(220);
        }
    }

    @Inject(method = "getScrollBarX", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$adjustScrollBarX(CallbackInfoReturnable<Integer> cir) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        if (RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)
                || RTConfigMenuSkinRenderer.isControlsScreen(mc.currentScreen)) {
            cir.setReturnValue(RTConfigMenuSkinRenderer.computeSlotScrollBarX(this.width, this.height));
        }
    }

    @Redirect(
            method = "drawSelectionBox",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/GuiSlot;showSelectionBox:Z",
                    opcode = Opcodes.GETFIELD
            ),
            require = 0
    )
    private boolean rtconfig$hideVanillaSelectionBox(GuiSlot instance) {
        if (RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            return false;
        }
        return this.showSelectionBox;
    }

    @Redirect(
            method = "drawSelectionBox",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiSlot;isSelected(I)Z"
            ),
            require = 0
    )
    private boolean rtconfig$hideVanillaSelectedRowQuad(GuiSlot instance, int slotIndex) {
        if (RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            return false;
        }
        return this.isSelected(slotIndex);
    }

    @Redirect(
            method = "drawSelectionBox",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiSlot;drawSlot(IIIIII)V"
            ),
            require = 0
    )
    private void rtconfig$drawGlassSlotEntry(GuiSlot instance, int entryID, int xPos, int yPos,
                                           int slotHeightIn, int mouseXIn, int mouseYIn) {
        if (!RTConfigMenuSkinRenderer.shouldSkinCurrentScreen()) {
            this.drawSlot(entryID, xPos, yPos, slotHeightIn, mouseXIn, mouseYIn);
            return;
        }
        if (((Object) this) instanceof GuiListExtended) {
            GuiListExtended.IGuiListEntry entry = ((GuiListExtended) (Object) this).getListEntry(entryID);
            if (entry instanceof ServerListEntryLanScan) {
                return;
            }
        }
        if (yPos + slotHeightIn < this.top - 2 || yPos > this.bottom + 2) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) {
            this.drawSlot(entryID, xPos, yPos, slotHeightIn, mouseXIn, mouseYIn);
            return;
        }

        boolean prevSc = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        IntBuffer prevBox = prevSc ? BufferUtils.createIntBuffer(16) : null;
        if (prevSc) {
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, prevBox);
        }

        ScaledResolution sr = new ScaledResolution(mc);
        int sf = Math.max(1, sr.getScaleFactor());
        float[] rect = RTConfigMenuSkinRenderer.computeGlassFrameRect(
                mc.currentScreen, sr.getScaledWidth(), sr.getScaledHeight());
        boolean monoServerOrWorld = RTConfigMenuSkinRenderer.isServerOrWorldScreen(mc.currentScreen)
                && cc.polyfrost.oneconfig.internal.theme.RTConfigTheme.isDarkMonoTheme();
        int clipX = Math.max(0, Math.round((rect[0] - (monoServerOrWorld ? 5f : -4f)) * sf));
        int clipW = Math.max(1, Math.min(mc.displayWidth - clipX,
                Math.round((rect[2] + (monoServerOrWorld ? 10f : -16f)) * sf)));
        int clipTop = this.top + 1;
        int clipBottom = this.bottom - 1;
        int clipH = Math.max(1, (clipBottom - clipTop) * sf);
        int clipY = Math.max(0, mc.displayHeight - clipBottom * sf);

        int drawX = monoServerOrWorld ? Math.round(rect[0] + 10f) : xPos;
        int drawW = monoServerOrWorld ? Math.max(180, Math.round(rect[2] - 20f)) : this.getListWidth();

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(clipX, clipY, clipW, clipH);
        try {
            RTConfigMenuSkinRenderer.renderSlotRowCard(
                    (Object) this, entryID, drawX, yPos, drawW, slotHeightIn,
                    mouseXIn, mouseYIn, this.isSelected(entryID)
            );
            this.drawSlot(entryID, drawX, yPos, slotHeightIn, mouseXIn, mouseYIn);
            RTConfigMenuSkinRenderer.renderSlotRowOverlay(
                    (Object) this, entryID, drawX, yPos, drawW, slotHeightIn,
                    mouseXIn, mouseYIn
            );
        } finally {
            if (prevSc) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
                GL11.glScissor(prevBox.get(0), prevBox.get(1), prevBox.get(2), prevBox.get(3));
            } else {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            }
        }
    }

    @Inject(method = "drawContainerBackground", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void rtconfig$replaceSlotContainerBackground(Tessellator tessellator, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.renderSlotContainerBackground(this.left, this.top, this.right, this.bottom)) {
            ci.cancel();
        }
    }

    @Inject(method = "overlayBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void rtconfig$replaceSlotOverlayBackground(int startY, int endY, int startAlpha, int endAlpha, CallbackInfo ci) {
        if (RTConfigMenuSkinRenderer.renderSlotOverlayBar(this.width, startY, endY)) {
            ci.cancel();
        }
    }
}
//#endif
