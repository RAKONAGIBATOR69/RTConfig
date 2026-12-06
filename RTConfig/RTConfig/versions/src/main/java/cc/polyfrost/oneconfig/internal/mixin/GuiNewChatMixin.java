package cc.polyfrost.oneconfig.internal.mixin;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.RTConfigTweaks;
import cc.polyfrost.oneconfig.internal.config.RTConfigInterfaceConfig;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.gui.IRtChatAccess;
import cc.polyfrost.oneconfig.internal.gui.RTConfigOverlayRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

@Mixin(GuiNewChat.class)
public abstract class GuiNewChatMixin implements IRtChatAccess {
    @Shadow
    @Final
    private Minecraft mc;

    @Shadow
    @Final
    private List<ChatLine> chatLines;

    @Shadow
    @Final
    private List<ChatLine> drawnChatLines;

    @Shadow
    private int scrollPos;

    @Shadow
    public abstract void refreshChat();

    @Shadow
    public abstract int getChatWidth();

    @Shadow
    public abstract float getChatScale();

    @Shadow
    public abstract int getLineCount();

    @Shadow
    public abstract boolean getChatOpen();

    @Unique
    private static final long HIGHLIGHT_HOLD_MS = 10000L;
    @Unique
    private static final long HIGHLIGHT_FADE_MS = 1800L;

    @Unique
    private boolean rtconfig$lineSlidePushed = false;
    @Unique
    private boolean rtconfig$chatPanelDrawn = false;
    @Unique
    private int rtconfig$cachedUpdateCounter = 0;
    @Unique
    private String rtconfig$lastRawMessage = null;
    @Unique
    private int rtconfig$duplicateCount = 1;
    @Unique
    private String rtconfig$pendingHighlightTerm = null;
    @Unique
    private String rtconfig$pendingCleanFullText = null;

    @Inject(method = "clearChatMessages", at = @At("HEAD"))
    private void rtconfig$onClearChat(CallbackInfo ci) {
        rtconfig$lastRawMessage = null;
        rtconfig$duplicateCount = 1;
        rtconfig$pendingHighlightTerm = null;
        rtconfig$pendingCleanFullText = null;
        RTConfigOverlayRenderer.clearChatLineMetadata();
    }

    @ModifyVariable(method = "printChatMessageWithOptionalDeletion", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private IChatComponent rtconfig$modifyIncomingChat(IChatComponent chatComponent) {
        rtconfig$pendingHighlightTerm = null;
        rtconfig$pendingCleanFullText = null;
        if (chatComponent == null) return null;

        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        String cleanOriginal = EnumChatFormatting.getTextWithoutFormattingCodes(chatComponent.getUnformattedText());
        rtconfig$pendingCleanFullText = cleanOriginal;

        RTConfigTweaksConfig tweaksCfg = RTConfigTweaksConfig.getInstance();
        if (tweaksCfg.enabled && RTConfigTweaksConfig.mentionHighlightEnabled && cleanOriginal != null) {
            rtconfig$pendingHighlightTerm = RTConfigTweaks.findMentionTerm(cleanOriginal);
        }

        if (!cfg.enabled) return chatComponent;

        String raw = chatComponent.getUnformattedText();
        boolean isDuplicate = false;

        if (RTConfigInterfaceConfig.compactChatDuplicates
                && raw != null
                && !raw.trim().isEmpty()
                && rtconfig$lastRawMessage != null
                && raw.equals(rtconfig$lastRawMessage)
                && this.chatLines != null
                && !this.chatLines.isEmpty()) {
            ChatLine prevLine = this.chatLines.get(0);
            String prevText = (prevLine != null && prevLine.getChatComponent() != null)
                    ? prevLine.getChatComponent().getUnformattedText()
                    : null;
            if (prevText != null && prevText.contains(raw)) {
                this.chatLines.remove(0);
                this.refreshChat();
                rtconfig$duplicateCount++;
                isDuplicate = true;
            } else {
                rtconfig$lastRawMessage = raw;
                rtconfig$duplicateCount = 1;
            }
        } else {
            rtconfig$lastRawMessage = raw;
            rtconfig$duplicateCount = 1;
        }

        IChatComponent out = chatComponent;
        if (RTConfigInterfaceConfig.chatTimestamps) {
            String ts = "\u00A78[" + new SimpleDateFormat("HH:mm").format(new Date()) + "] \u00A7r";
            out = new ChatComponentText(ts).appendSibling(out.createCopy());
        }
        if (isDuplicate) {
            if (out == chatComponent) {
                out = chatComponent.createCopy();
            }
            out.appendSibling(new ChatComponentText(" \u00A78[x" + rtconfig$duplicateCount + "]"));
        }
        if (out != chatComponent) {
            rtconfig$pendingCleanFullText = EnumChatFormatting.getTextWithoutFormattingCodes(out.getUnformattedText());
        }
        return out;
    }

    @ModifyConstant(method = "setChatLine", constant = @Constant(intValue = 100), require = 0)
    private int rtconfig$modifyHistoryLimit(int original) {
        return RTConfigInterfaceConfig.getEffectiveChatHistoryLimit();
    }

    @Inject(method = "printChatMessageWithOptionalDeletion", at = @At("TAIL"))
    private void rtconfig$onPrintChatTail(IChatComponent chatComponent, int chatLineId, CallbackInfo ci) {
        RTConfigOverlayRenderer.onNewChatLine();

        if ((rtconfig$pendingCleanFullText != null || rtconfig$pendingHighlightTerm != null)) {
            int updateTick = (mc != null && mc.ingameGUI != null) ? mc.ingameGUI.getUpdateCounter() : -1;
            long now = System.currentTimeMillis();

            if (this.chatLines != null && !this.chatLines.isEmpty()) {
                ChatLine parent = this.chatLines.get(0);
                if (parent != null && (updateTick < 0 || parent.getUpdatedCounter() == updateTick)) {
                    if (rtconfig$pendingCleanFullText != null) {
                        RTConfigOverlayRenderer.trackFullChatMessage(parent, rtconfig$pendingCleanFullText);
                    }
                    if (rtconfig$pendingHighlightTerm != null) {
                        RTConfigOverlayRenderer.trackChatHighlight(parent, rtconfig$pendingHighlightTerm, now);
                    }
                }
            }

            if (this.drawnChatLines != null && !this.drawnChatLines.isEmpty()) {
                int maxScan = Math.min(10, this.drawnChatLines.size());
                for (int i = 0; i < maxScan; i++) {
                    ChatLine line = this.drawnChatLines.get(i);
                    if (line == null) continue;
                    if (updateTick >= 0 && line.getUpdatedCounter() != updateTick) {
                        break;
                    }
                    if (rtconfig$pendingCleanFullText != null) {
                        RTConfigOverlayRenderer.trackFullChatMessage(line, rtconfig$pendingCleanFullText);
                    }
                    if (rtconfig$pendingHighlightTerm != null) {
                        RTConfigOverlayRenderer.trackChatHighlight(line, rtconfig$pendingHighlightTerm, now);
                    }
                }
            }
        }
        rtconfig$pendingCleanFullText = null;
        rtconfig$pendingHighlightTerm = null;
    }

    @Inject(method = "refreshChat", at = @At("TAIL"))
    private void rtconfig$onRefreshChatTail(CallbackInfo ci) {
        if (this.chatLines == null || this.chatLines.isEmpty() || this.drawnChatLines == null || this.drawnChatLines.isEmpty()) {
            return;
        }
        int drawnIdx = 0;
        int drawnSize = this.drawnChatLines.size();
        for (int i = 0; i < this.chatLines.size() && drawnIdx < drawnSize; i++) {
            ChatLine parent = this.chatLines.get(i);
            if (parent == null || parent.getChatComponent() == null) continue;

            String parentClean = EnumChatFormatting.getTextWithoutFormattingCodes(parent.getChatComponent().getUnformattedText());
            String fullText = RTConfigOverlayRenderer.getFullChatMessage(parent);
            if (fullText == null) fullText = parentClean;
            RTConfigOverlayRenderer.ChatHighlightMeta hl = RTConfigOverlayRenderer.getChatHighlight(parent);

            int targetTick = parent.getUpdatedCounter();
            String parentCompact = parentClean != null ? parentClean.replace(" ", "") : "";
            boolean matchedAny = false;

            while (drawnIdx < drawnSize) {
                ChatLine child = this.drawnChatLines.get(drawnIdx);
                if (child == null) {
                    drawnIdx++;
                    continue;
                }
                if (child.getUpdatedCounter() != targetTick) {
                    break;
                }
                String childClean = child.getChatComponent() != null
                        ? EnumChatFormatting.getTextWithoutFormattingCodes(child.getChatComponent().getUnformattedText())
                        : "";
                String childCompact = childClean != null ? childClean.replace(" ", "") : "";
                if (!childCompact.isEmpty() && !parentCompact.contains(childCompact)) {
                    break;
                }
                if (matchedAny && childCompact.isEmpty() && !parentCompact.isEmpty()) {
                    break;
                }
                if (fullText != null) {
                    RTConfigOverlayRenderer.trackFullChatMessage(child, fullText);
                }
                if (hl != null) {
                    RTConfigOverlayRenderer.trackChatHighlight(child, hl.term, hl.createdMs);
                }
                matchedAny = true;
                drawnIdx++;
            }
        }
    }

    @Inject(method = "drawChat", at = @At("HEAD"), cancellable = true)
    private void rtconfig$onDrawChatHead(int updateCounter, CallbackInfo ci) {
        rtconfig$lineSlidePushed = false;
        rtconfig$chatPanelDrawn = false;
        rtconfig$cachedUpdateCounter = updateCounter;

        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        if (cfg.enabled && RTConfigInterfaceConfig.hideChat) {
            ci.cancel();
            return;
        }
        float totalScale = (cfg.enabled ? RTConfigInterfaceConfig.chatScale : 1.0f) * this.getChatScale();
        RTConfigOverlayRenderer.beginScaledFontContext(totalScale);

        if (cfg.enabled && RTConfigInterfaceConfig.animatedChat && RTConfigInterfaceConfig.chatLineSlideMs > 0) {
            float progress = RTConfigOverlayRenderer.getIncomingLineSlideProgress();
            if (progress < 0.999f) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(0.0F, (1.0F - progress) * 9.0F, 0.0F);
                rtconfig$lineSlidePushed = true;
            }
        }
    }

    @Inject(method = "drawChat", at = @At("RETURN"))
    private void rtconfig$onDrawChatReturn(int updateCounter, CallbackInfo ci) {
        if (rtconfig$lineSlidePushed) {
            GlStateManager.popMatrix();
            rtconfig$lineSlidePushed = false;
        }
        RTConfigOverlayRenderer.endScaledFontContext();
    }

    @Unique
    private boolean rtconfig$isPeekingChat() {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        return cfg.enabled
                && RTConfigInterfaceConfig.chatPeekEnabled
                && this.mc != null
                && this.mc.currentScreen == null
                && RTConfigTweaks.isBindPressed(RTConfigInterfaceConfig.chatPeekKeyBind);
    }

    @Redirect(
            method = "drawChat",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiNewChat;getChatOpen()Z"),
            require = 0
    )
    private boolean rtconfig$redirectChatOpenForPeek(GuiNewChat self) {
        return this.getChatOpen() || rtconfig$isPeekingChat();
    }

    @Redirect(
            method = "drawChat",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiNewChat;getLineCount()I"),
            require = 0
    )
    private int rtconfig$redirectLineCountForPeek(GuiNewChat self) {
        if (rtconfig$isPeekingChat() && !this.getChatOpen()) {
            return Math.max(8, RTConfigInterfaceConfig.chatPeekLines);
        }
        return this.getLineCount();
    }

    @Redirect(
            method = "drawChat",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;drawRect(IIIII)V"),
            require = 0
    )
    private void rtconfig$redirectChatRectBase(int left, int top, int right, int bottom, int color) {
        rtconfig$redirectChatRect(left, top, right, bottom, color);
    }

    @Redirect(
            method = "drawChat",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V"),
            require = 0
    )
    private void rtconfig$redirectChatRectSub(int left, int top, int right, int bottom, int color) {
        rtconfig$redirectChatRect(left, top, right, bottom, color);
    }

    @Unique
    private void rtconfig$redirectChatRect(int left, int top, int right, int bottom, int color) {
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();
        int style = cfg.enabled ? RTConfigInterfaceConfig.chatBackgroundStyle : 0;
        if (style == 0) {
            Gui.drawRect(left, top, right, bottom, color);
            return;
        }

        // Scrollbar track/thumb has width <= 2px
        if (Math.abs(right - left) <= 2) {
            if (style != 1) {
                Gui.drawRect(left, top, right, bottom, color);
            }
            return;
        }

        if (style == 1) {
            // None (Clear) -> suppress gray background completely
            return;
        }

        if (!rtconfig$chatPanelDrawn) {
            rtconfig$chatPanelDrawn = true;
            int visibleCount = rtconfig$countVisibleLines(rtconfig$cachedUpdateCounter);
            if (visibleCount > 0) {
                float panelLeft = left - 3f;
                float panelRight = right + 2f;
                float panelBottom = 2f;
                float panelTop = -(visibleCount * 9f) - 3f;
                int rawAlpha = (color >>> 24) & 0xFF;
                float alphaMult = Math.max(0.12f, Math.min(1.0f, (rawAlpha * 2.0f) / 255.0f));
                RTConfigOverlayRenderer.drawStyledBackdrop(
                        panelLeft,
                        panelTop,
                        panelRight,
                        panelBottom,
                        style,
                        RTConfigInterfaceConfig.chatBgOpacity,
                        alphaMult
                );
            }
        }
    }

    @Redirect(
            method = "drawChat",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"),
            require = 0
    )
    private int rtconfig$redirectChatDrawString(FontRenderer fr, String text, float x, float y, int color) {
        if (fr == null || text == null) return 0;

        ChatLine line = rtconfig$resolveDrawnLineAtY(y);
        if (line != null && RTConfigOverlayRenderer.hasChatHighlights()) {
            RTConfigOverlayRenderer.ChatHighlightMeta meta = RTConfigOverlayRenderer.getChatHighlight(line);
            if (meta != null) {
                long age = System.currentTimeMillis() - meta.createdMs;
                if (age >= HIGHLIGHT_HOLD_MS + HIGHLIGHT_FADE_MS) {
                    RTConfigOverlayRenderer.removeChatHighlight(line);
                } else {
                    float fade = age <= HIGHLIGHT_HOLD_MS
                            ? 1.0f
                            : Math.max(0.0f, 1.0f - (float) (age - HIGHLIGHT_HOLD_MS) / (float) HIGHLIGHT_FADE_MS);
                    fade = fade * fade * (3.0f - 2.0f * fade);

                    int lineAlpha = (color >>> 24) & 0xFF;
                    float alphaMult = fade * (lineAlpha / 255.0f);
                    OneColor hlColor = RTConfigTweaksConfig.mentionHighlightColor;
                    int hlRgb = hlColor != null ? (hlColor.getRGB() & 0x00FFFFFF) : 0xFFC438;
                    int hr = (hlRgb >> 16) & 0xFF;
                    int hg = (hlRgb >> 8) & 0xFF;
                    int hb = hlRgb & 0xFF;

                    int rowWidth = MathHelper.ceiling_float_int(this.getChatWidth() / Math.max(0.1f, this.getChatScale())) + 4;
                    rtconfig$drawChatSolidRect(
                            x - 2f, y - 1f, x + rowWidth, y + 8f,
                            RTConfigOverlayRenderer.rgba(hr, hg, hb, (int) (34 * alphaMult))
                    );
                    rtconfig$drawChatSolidRect(
                            x - 2f, y - 1f, x, y + 8f,
                            RTConfigOverlayRenderer.rgba(hr, hg, hb, (int) (220 * alphaMult))
                    );

                    return rtconfig$drawHighlightedLineSegmented(fr, text, x, y, color, meta.term, hr, hg, hb, fade, lineAlpha);
                }
            }
        }

        return fr.drawStringWithShadow(text, x, y, color);
    }

    @Unique
    private static void rtconfig$drawChatSolidRect(float left, float top, float right, float bottom, int argb) {
        if (((argb >>> 24) & 0xFF) <= 0) return;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableAlpha();
        GlStateManager.disableTexture2D();
        RTConfigOverlayRenderer.drawSolidRect(left, top, right, bottom, argb);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
    }

    @Unique
    private static int rtconfig$drawHighlightedLineSegmented(
            FontRenderer fr,
            String formattedText,
            float baseX,
            float y,
            int baseColor,
            String term,
            int hr,
            int hg,
            int hb,
            float fade,
            int lineAlpha
    ) {
        if (term == null || term.isEmpty()) {
            return fr.drawStringWithShadow(formattedText, baseX, y, baseColor);
        }

        StringBuilder cleanBuf = new StringBuilder(formattedText.length());
        int[] rawIndices = new int[formattedText.length()];
        int cleanLen = 0;

        for (int i = 0; i < formattedText.length(); i++) {
            char c = formattedText.charAt(i);
            if (c == '\u00A7' && i + 1 < formattedText.length()) {
                i++;
                continue;
            }
            if (cleanLen < rawIndices.length) {
                rawIndices[cleanLen] = i;
            }
            cleanBuf.append(c);
            cleanLen++;
        }

        String clean = cleanBuf.toString();
        String lowerClean = clean.toLowerCase(Locale.ENGLISH);
        String lowerTerm = term.toLowerCase(Locale.ENGLISH);

        // Skip leading "[HH:mm] " timestamp prefix if present so timestamp digits never match or skew search
        int searchFrom = 0;
        if (RTConfigInterfaceConfig.chatTimestamps
                && clean.length() >= 8
                && clean.charAt(0) == '['
                && clean.charAt(3) == ':'
                && clean.charAt(6) == ']'
                && clean.charAt(7) == ' ') {
            searchFrom = 8;
        }

        int matchIdx = lowerClean.indexOf(lowerTerm, searchFrom);
        if (matchIdx < 0) {
            return fr.drawStringWithShadow(formattedText, baseX, y, baseColor);
        }

        int hlColorArgb = RTConfigOverlayRenderer.rgba(hr, hg, hb, Math.max(4, lineAlpha));
        int bgPillArgb = RTConfigOverlayRenderer.rgba(hr, hg, hb, (int) (68 * fade * (lineAlpha / 255.0f)));
        int drawCol = fade > 0.08f
                ? rtconfig$blendArgb((baseColor & 0x00FFFFFF) | (lineAlpha << 24), hlColorArgb, fade)
                : baseColor;

        float curX = baseX;
        int prevRaw = 0;
        int lastRet = (int) baseX;

        while (matchIdx >= 0) {
            int rawStart = rawIndices[matchIdx];
            int rawEnd = (matchIdx + lowerTerm.length() < cleanLen)
                    ? rawIndices[matchIdx + lowerTerm.length()]
                    : formattedText.length();

            if (rawStart > prevRaw) {
                String prefixStyle = prevRaw > 0 ? rtconfig$extractStyleAt(formattedText, prevRaw) : "";
                String beforeSeg = prefixStyle + formattedText.substring(prevRaw, rawStart);
                lastRet = fr.drawStringWithShadow(beforeSeg, curX, y, baseColor);
                curX = (fr instanceof cc.polyfrost.oneconfig.internal.gui.IRtFontAccess)
                        ? ((cc.polyfrost.oneconfig.internal.gui.IRtFontAccess) fr).rtconfig$getPosX()
                        : lastRet;
            }

            String activeFormat = rtconfig$extractFormattingOnlyAt(formattedText, rawStart);
            String matchedSlice = clean.substring(matchIdx, matchIdx + lowerTerm.length());
            String styledSlice = activeFormat.isEmpty() ? matchedSlice : (activeFormat + matchedSlice);
            float approxW = fr.getStringWidth(styledSlice);

            rtconfig$drawChatSolidRect(curX - 1f, y - 1f, curX + approxW + 1f, y + 8f, bgPillArgb);

            lastRet = fr.drawStringWithShadow(styledSlice, curX, y, drawCol);
            curX = (fr instanceof cc.polyfrost.oneconfig.internal.gui.IRtFontAccess)
                    ? ((cc.polyfrost.oneconfig.internal.gui.IRtFontAccess) fr).rtconfig$getPosX()
                    : lastRet;

            prevRaw = rawEnd;
            matchIdx = lowerClean.indexOf(lowerTerm, matchIdx + lowerTerm.length());
        }

        if (prevRaw < formattedText.length()) {
            String resumeStyle = rtconfig$extractStyleAt(formattedText, prevRaw);
            String tailSeg = resumeStyle + formattedText.substring(prevRaw);
            lastRet = fr.drawStringWithShadow(tailSeg, curX, y, baseColor);
        }

        return lastRet;
    }

    @Unique
    private static String rtconfig$extractFormattingOnlyAt(String formattedText, int rawLimit) {
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strike = false;
        int limit = Math.min(rawLimit, formattedText.length());
        for (int i = 0; i + 1 < limit; i++) {
            if (formattedText.charAt(i) == '\u00A7') {
                char code = Character.toLowerCase(formattedText.charAt(i + 1));
                if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f') || code == 'r') {
                    bold = false;
                    italic = false;
                    underline = false;
                    strike = false;
                } else if (code == 'l') {
                    bold = true;
                } else if (code == 'o') {
                    italic = true;
                } else if (code == 'n') {
                    underline = true;
                } else if (code == 'm') {
                    strike = true;
                }
                i++;
            }
        }
        if (!bold && !italic && !underline && !strike) return "";
        StringBuilder sb = new StringBuilder(8);
        if (bold) sb.append("\u00A7l");
        if (italic) sb.append("\u00A7o");
        if (underline) sb.append("\u00A7n");
        if (strike) sb.append("\u00A7m");
        return sb.toString();
    }

    @Unique
    private static String rtconfig$extractStyleAt(String formattedText, int rawLimit) {
        char lastColor = 0;
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strike = false;
        int limit = Math.min(rawLimit, formattedText.length());
        for (int i = 0; i + 1 < limit; i++) {
            if (formattedText.charAt(i) == '\u00A7') {
                char code = Character.toLowerCase(formattedText.charAt(i + 1));
                if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                    lastColor = code;
                    bold = false;
                    italic = false;
                    underline = false;
                    strike = false;
                } else if (code == 'r') {
                    lastColor = 0;
                    bold = false;
                    italic = false;
                    underline = false;
                    strike = false;
                } else if (code == 'l') {
                    bold = true;
                } else if (code == 'o') {
                    italic = true;
                } else if (code == 'n') {
                    underline = true;
                } else if (code == 'm') {
                    strike = true;
                }
                i++;
            }
        }
        StringBuilder sb = new StringBuilder(10);
        if (lastColor != 0) {
            sb.append('\u00A7').append(lastColor);
        }
        if (bold) sb.append("\u00A7l");
        if (italic) sb.append("\u00A7o");
        if (underline) sb.append("\u00A7n");
        if (strike) sb.append("\u00A7m");
        return sb.toString();
    }

    @Unique
    private static int rtconfig$blendArgb(int a, int b, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;

        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;

        int rr = Math.round(ar + (br - ar) * k);
        int rg = Math.round(ag + (bg - ag) * k);
        int rb = Math.round(ab + (bb - ab) * k);
        return (aa << 24) | (rr << 16) | (rg << 8) | rb;
    }

    @Unique
    private ChatLine rtconfig$resolveDrawnLineAtY(float y) {
        if (this.drawnChatLines == null || this.drawnChatLines.isEmpty()) return null;
        int rowOffset = Math.round((-y - 8.0F) / 9.0F);
        if (rowOffset < 0) return null;
        int idx = this.scrollPos + rowOffset;
        if (idx < 0 || idx >= this.drawnChatLines.size()) return null;
        return this.drawnChatLines.get(idx);
    }

    @Unique
    private int rtconfig$countVisibleLines(int updateCounter) {
        if (this.drawnChatLines == null || this.drawnChatLines.isEmpty()) return 0;
        boolean peeking = rtconfig$isPeekingChat() && !this.getChatOpen();
        int maxLines = peeking ? Math.max(8, RTConfigInterfaceConfig.chatPeekLines) : this.getLineCount();
        int total = this.drawnChatLines.size();
        boolean open = this.getChatOpen() || peeking;
        int visible = 0;

        for (int i = 0; i + this.scrollPos < total && i < maxLines; i++) {
            ChatLine line = this.drawnChatLines.get(i + this.scrollPos);
            if (line == null) continue;
            int age = updateCounter - line.getUpdatedCounter();
            if (age < 200 || open) {
                double d0 = 1.0D - (double) age / 200.0D;
                d0 = d0 * 10.0D;
                d0 = MathHelper.clamp_double(d0, 0.0D, 1.0D);
                d0 = d0 * d0;
                int alpha = open ? 255 : (int) (255.0D * d0);
                if (alpha > 3) {
                    visible++;
                }
            }
        }
        return visible;
    }

    /**
     * Resolves clicked ChatLine in GuiChat (accounting for Edit-HUD offset/scale and MC chatScale)
     * and returns its clean unformatted text for double-click copying.
     */
    @Unique
    @Override
    public String rtconfig$getCleanMessageAtGuiPos(int mouseX, int mouseY) {
        if (this.drawnChatLines == null || this.drawnChatLines.isEmpty() || mc == null) return null;
        ScaledResolution res = new ScaledResolution(mc);
        RTConfigInterfaceConfig cfg = RTConfigInterfaceConfig.getInstance();

        float customScale = cfg.enabled ? RTConfigInterfaceConfig.chatScale : 1.0f;
        float ox = cfg.enabled ? RTConfigInterfaceConfig.chatOffsetX : 0.0f;
        float oy = cfg.enabled ? RTConfigInterfaceConfig.chatOffsetY : 0.0f;
        float anchorX = 2.0f;
        float anchorY = res.getScaledHeight() - 48.0f;

        float localX = (mouseX - (ox + anchorX)) / Math.max(0.1f, customScale) + anchorX;
        float localY = (mouseY - (oy + anchorY)) / Math.max(0.1f, customScale) + anchorY;

        float mcScale = Math.max(0.1f, this.getChatScale());
        float relX = (localX - 2.0f) / mcScale;
        float relY = (localY - (res.getScaledHeight() - 28.0f)) / mcScale;

        float maxW = MathHelper.ceiling_float_int(this.getChatWidth() / mcScale) + 6.0f;
        if (relX < -4.0f || relX > maxW) return null;

        int rowFromBottom = (int) Math.floor(-relY / 9.0f);
        if (rowFromBottom < 0 || rowFromBottom >= this.getLineCount()) return null;

        int idx = this.scrollPos + rowFromBottom;
        if (idx < 0 || idx >= this.drawnChatLines.size()) return null;

        ChatLine clicked = this.drawnChatLines.get(idx);
        if (clicked == null) return null;

        String full = RTConfigOverlayRenderer.getFullChatMessage(clicked);
        if (full != null && !full.trim().isEmpty()) {
            return full.trim();
        }
        if (clicked.getChatComponent() == null) return null;
        String clean = EnumChatFormatting.getTextWithoutFormattingCodes(clicked.getChatComponent().getUnformattedText());
        return clean != null ? clean.trim() : null;
    }
}
