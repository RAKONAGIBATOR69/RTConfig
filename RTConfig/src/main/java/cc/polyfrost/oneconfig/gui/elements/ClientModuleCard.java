package cc.polyfrost.oneconfig.gui.elements;

import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.RawMouseEvent;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.gui.pages.ModsPage;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;

/**
 * Badlion-style module card for HUD, Visual, and Misc sections:
 * - Clean SVG/custom icon, title, and concise 1-line subtitle
 * - Direct On/Off toggle switch in bottom-left
 * - Interactive Keybind recorder pill in bottom-right (LMB record, ESC/RMB clear)
 * - Optional Studio shortcut button + click-through to a single scrollable ModConfigPage
 */
public class ClientModuleCard extends BasicElement {
    private RTConfigClientBridge.ClientModuleEntry entry;
    private final ModsPage parentPage;
    private boolean active;
    private int bindCode;
    private boolean recordingBind = false;
    private Animation toggleAnim;
    private boolean isBindHovered = false;
    private boolean registered = false;
    private boolean favorited = false;
    private String bindConflict = null;
    private boolean searchSubMatch = false;

    public ClientModuleCard(RTConfigClientBridge.ClientModuleEntry entry, ModsPage parentPage) {
        super(320, 148, ColorPalette.SECONDARY, false);
        this.entry = entry;
        this.parentPage = parentPage;
        this.active = entry.enabled;
        this.bindCode = entry.bindCode;
        this.toggleAnim = new DummyAnimation(active ? 1f : 0f);
        EventManager.INSTANCE.register(this);
        registered = true;
    }

    public void dispose() {
        if (recordingBind) {
            recordingBind = false;
            if (OneConfigGui.INSTANCE != null) {
                OneConfigGui.INSTANCE.allowClose = true;
            }
        }
        if (registered) {
            EventManager.INSTANCE.unregister(this);
            registered = false;
        }
    }

    public RTConfigClientBridge.ClientModuleEntry getEntry() {
        return entry;
    }

    public boolean isRecordingBind() {
        return recordingBind;
    }

    public boolean isActiveNow() {
        return active;
    }

    public int getBindCode() {
        return bindCode;
    }

    public void setFavorited(boolean favorited) {
        this.favorited = favorited;
    }

    public void setBindConflict(String bindConflict) {
        this.bindConflict = bindConflict;
    }

    public void setSearchSubMatch(boolean searchSubMatch) {
        this.searchSubMatch = searchSubMatch;
    }

    @Subscribe
    private void onRawMouse(RawMouseEvent event) {
        if (event == null || event.state != 1) return;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge == null) return;

        if (recordingBind) {
            if (event.button == 0 && isBindHovered) {
                return;
            }
            int code = -100 + event.button;
            applyNewBind(bridge, code);
            return;
        }

        if (event.button == 1 && isBindHovered) {
            applyNewBind(bridge, 0);
        }
    }

    public void handleKeyTyped(int keyCode) {
        if (!recordingBind) return;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge == null) {
            stopRecording();
            return;
        }
        if (keyCode == UKeyboard.KEY_ESCAPE) {
            applyNewBind(bridge, 0);
        } else if (keyCode != UKeyboard.KEY_NONE) {
            applyNewBind(bridge, keyCode);
        }
    }

    private void applyNewBind(RTConfigClientBridge bridge, int code) {
        bridge.setClientModuleBindCode(entry.id, code);
        bridge.playUiSound(code != 0 ? 1.16f : 0.85f);
        this.bindCode = code;
        stopRecording();
    }

    private void stopRecording() {
        recordingBind = false;
        if (OneConfigGui.INSTANCE != null) {
            OneConfigGui.INSTANCE.allowClose = true;
        }
    }

    @Override
    public void draw(long vg, float x, float y, InputHandler inputHandler) {
        super.update(x, y, inputHandler);
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        ScissorHelper scissor = ScissorHelper.INSTANCE;
        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (bridge != null) {
            this.bindCode = bridge.getClientModuleBindCode(entry.id);
            if (entry.canToggle) {
                boolean live = bridge.isClientModuleEnabled(entry.id);
                if (live != this.active) {
                    setActiveState(live);
                }
            }
            this.favorited = bridge.isClientModuleFavorite(entry.id);
        }

        boolean hasStudio = entry.studioActionId != null && !entry.studioActionId.isEmpty();
        boolean favHovered = inputHandler.isAreaHovered(x + width - 66, y + 14, 24, 22);
        boolean studioHovered = hasStudio && inputHandler.isAreaHovered(x + width - 94, y + 14, 24, 22);
        boolean iconEditHovered = inputHandler.isAreaHovered(x + width - 38, y + 14, 24, 22);
        boolean toggleHovered = entry.canToggle && inputHandler.isAreaHovered(x + 12, y + height - 36, 98, 26);
        isBindHovered = inputHandler.isAreaHovered(x + width - 114, y + height - 36, 102, 26);
        boolean cardBodyHovered = inputHandler.isAreaHovered(x, y, width, height)
                && !favHovered && !studioHovered && !iconEditHovered && !toggleHovered && !isBindHovered;

        final boolean isGlass = Preferences.isGlassMenu() && !RTConfigTheme.isMinecraftTheme();
        // Card container with subtle Liquid Glass top rim & V3 Glass accent wash
        int cardBg = isGlass && active
                ? RTConfigTheme.blend(cardBodyHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard(), RTConfigTheme.accent(), cardBodyHovered ? 0.14f : 0.08f)
                : (cardBodyHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
        int borderCol = active
                ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), cardBodyHovered ? 235 : (isGlass ? 190 : 165))
                : (cardBodyHovered ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());

        Scissor cardScissor = scissor.scissor(vg, x, y, width, height);
        nvg.drawRoundedRect(vg, x, y, width, height, cardBg, 14f);
        if (isGlass) {
            nvg.drawGradientRoundedRect(vg, x + 1f, y + 1f, width - 2f, 44f,
                    RTConfigTheme.withAlpha(active ? RTConfigTheme.accentLight() : 0xFFFFFFFF, active ? (cardBodyHovered ? 38 : 24) : (cardBodyHovered ? 22 : 12)),
                    0x00FFFFFF, 13f, NanoVGHelper.GradientDirection.DOWN);
            if (active) {
                nvg.drawRoundedRect(vg, x + 1.5f, y + 18f, 3.0f, height - 68f,
                        RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 210), 1.5f);
            }
        }
        nvg.drawLine(vg, x + 14f, y + 1.0f, x + width - 14f, y + 1.0f, 1.0f,
                RTConfigTheme.withAlpha(active ? RTConfigTheme.accentLight() : RTConfigTheme.text100(), cardBodyHovered ? 64 : (isGlass ? 38 : 26)));
        nvg.drawHollowRoundRect(vg, x, y, width, height, borderCol, 14f, active ? 1.45f : 1f);

        // Top-left icon tile (42x42 at y+14..56)
        int iconBoxBg = active
                ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 42)
                : RTConfigTheme.bgInput();
        nvg.drawRoundedRect(vg, x + 14, y + 14, 42, 42, iconBoxBg, 10f);
        nvg.drawHollowRoundRect(vg, x + 14, y + 14, 42, 42,
                active ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 145) : RTConfigTheme.controlBorder(), 10f, 1f);

        boolean drewCustom = false;
        if (bridge != null && entry.modIconGroup != null && !entry.modIconGroup.isEmpty()) {
            String customPath = bridge.getCustomModIconPath(entry.modIconGroup);
            if (customPath != null && !customPath.isEmpty()) {
                drewCustom = nvg.drawFileImage(vg, "mod_icon_" + entry.modIconGroup, customPath, x + 20, y + 20, 30, 30, 6f, 1f, 256);
            }
        }
        if (!drewCustom && entry.svgPath != null && !entry.svgPath.isEmpty()) {
            int svgCol = active ? RTConfigTheme.accent() : RTConfigTheme.text80();
            nvg.drawSvg(vg, entry.svgPath, x + 23, y + 23, 24, 24, svgCol);
        }

        // Top-right action badges: optional Studio [S] + Favorite Star + Icon Editor "..."
        if (hasStudio) {
            int stBg = studioHovered ? RTConfigTheme.accent() : RTConfigTheme.bgInput();
            int stCol = studioHovered ? RTConfigTheme.onAccent(255) : RTConfigTheme.text80();
            nvg.drawRoundedRect(vg, x + width - 94, y + 14, 24, 22, stBg, 6f);
            nvg.drawHollowRoundRect(vg, x + width - 94, y + 14, 24, 22,
                    studioHovered ? RTConfigTheme.accentLight() : RTConfigTheme.controlBorder(), 6f, 1f);
            nvg.drawCenteredText(vg, "S", x + width - 82, y + 25.5f, stCol, 11f, Fonts.BOLD);
        }

        int favBg = favorited
                ? RTConfigTheme.withAlpha(0xFFF59E0B, favHovered ? 64 : 38)
                : (favHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput());
        int favBorder = favorited ? RTConfigTheme.withAlpha(0xFFFBBF24, 210) : RTConfigTheme.controlBorder();
        int favCol = favorited ? 0xFFFBBF24 : (favHovered ? RTConfigTheme.text100() : RTConfigTheme.text60());
        nvg.drawRoundedRect(vg, x + width - 66, y + 14, 24, 22, favBg, 6f);
        nvg.drawHollowRoundRect(vg, x + width - 66, y + 14, 24, 22, favBorder, 6f, 1f);
        nvg.drawStar(vg, x + width - 54f, y + 25f, 5.8f, 2.55f, favCol, true);

        int moreBg = iconEditHovered ? RTConfigTheme.accent() : RTConfigTheme.bgInput();
        int moreCol = iconEditHovered ? RTConfigTheme.onAccent(255) : RTConfigTheme.text80();
        nvg.drawRoundedRect(vg, x + width - 38, y + 14, 24, 22, moreBg, 6f);
        nvg.drawHollowRoundRect(vg, x + width - 38, y + 14, 24, 22,
                iconEditHovered ? RTConfigTheme.accentLight() : RTConfigTheme.controlBorder(), 6f, 1f);
        nvg.drawCircle(vg, x + width - 30.5f, y + 25f, 1.45f, moreCol);
        nvg.drawCircle(vg, x + width - 26f, y + 25f, 1.45f, moreCol);
        nvg.drawCircle(vg, x + width - 21.5f, y + 25f, 1.45f, moreCol);

        // Header Band (strictly bounded left of [S] / [Star] / [...] buttons)
        String cleanTitle = RTConfigI18n.tr(entry.name);
        float titleMaxW = hasStudio ? (width - 166f) : (width - 138f);
        float titleFontSize = 14.0f;
        while (titleFontSize > 10.2f && nvg.getTextWidth(vg, cleanTitle, titleFontSize, Fonts.SEMIBOLD) > titleMaxW) {
            titleFontSize -= 0.5f;
        }
        String fittedTitle = fitTextWidth(nvg, vg, cleanTitle, titleMaxW, titleFontSize, Fonts.SEMIBOLD);
        Scissor titleScissor = scissor.scissor(vg, x + 64f, y + 12f, titleMaxW + 4f, 44f);
        nvg.drawText(vg, fittedTitle, x + 66f, y + 24.5f, RTConfigTheme.text100(), titleFontSize, Fonts.SEMIBOLD);

        if (searchSubMatch) {
            String subLbl = fitTextWidth(nvg, vg, RTConfigI18n.tr("Match in settings"), titleMaxW - 12f, 9.0f, Fonts.SEMIBOLD);
            float subW = Math.min(titleMaxW, nvg.getTextWidth(vg, subLbl, 9.0f, Fonts.SEMIBOLD) + 12f);
            nvg.drawRoundedRect(vg, x + 66f, y + 36f, subW, 16f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 36), 5f);
            nvg.drawHollowRoundRect(vg, x + 66f, y + 36f, subW, 16f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), 145), 5f, 0.9f);
            nvg.drawText(vg, subLbl, x + 72f, y + 44.5f, RTConfigTheme.accentLight(), 9.0f, Fonts.SEMIBOLD);
        } else {
            String sectionLbl = entry.section != null && !entry.section.isEmpty()
                    ? RTConfigI18n.tr(formatSectionLabel(entry.section))
                    : RTConfigI18n.tr("Module");
            float lblX = x + 66f;
            if (isGlass && active) {
                nvg.drawCircle(vg, lblX + 3f, y + 43.5f, 2.5f, RTConfigTheme.accentLight());
                lblX += 9f;
            }
            nvg.drawText(vg, fitTextWidth(nvg, vg, sectionLbl, isGlass && active ? (titleMaxW - 9f) : titleMaxW, 10.2f, Fonts.MEDIUM),
                    lblX, y + 43.5f,
                    active ? RTConfigTheme.withAlpha(RTConfigTheme.accentLight(), 220) : RTConfigTheme.text55(),
                    10.2f, Fonts.MEDIUM);
        }
        scissor.resetScissor(vg, titleScissor);

        // Description Band (full width below icon & action buttons — physically isolated from [S]/[Star]/[...])
        String desc = RTConfigI18n.tr(entry.description);
        float descMaxW = width - 28f;
        Scissor descScissor = scissor.scissor(vg, x + 13f, y + 60f, descMaxW + 2f, height - 106f);
        drawWrappedDescLines(nvg, vg, desc, x + 14f, y + 71f, descMaxW, 11.2f, 15.0f, 2, RTConfigTheme.text65());
        scissor.resetScissor(vg, descScissor);

        // Keybind conflict floating pill inside card body when bind pill is hovered
        boolean hasConflict = bindConflict != null && !bindConflict.isEmpty() && !recordingBind && bindCode != 0;
        if (hasConflict && isBindHovered) {
            String warnMsg = RTConfigI18n.tr("Conflict:") + " " + bindConflict;
            float warnW = Math.min(width - 28f, nvg.getTextWidth(vg, warnMsg, 9.5f, Fonts.SEMIBOLD) + 16f);
            float warnX = x + width - 14f - warnW;
            float warnY = y + height - 67f;
            nvg.drawRoundedRect(vg, warnX, warnY, warnW, 18f, 0xF21E1408, 6f);
            nvg.drawHollowRoundRect(vg, warnX, warnY, warnW, 18f, 0xFFF59E0B, 6f, 1.0f);
            Scissor wScissor = scissor.scissor(vg, warnX + 4, warnY, warnW - 8, 18f);
            nvg.drawText(vg, warnMsg, warnX + 8f, warnY + 9.5f, 0xFFFCD34D, 9.5f, Fonts.SEMIBOLD);
            scissor.resetScissor(vg, wScissor);
        }

        // Divider above footer controls
        nvg.drawLine(vg, x + 12, y + height - 44, x + width - 12, y + height - 44, 1f, RTConfigTheme.divider());

        // Bottom-left On/Off Toggle Switch
        float prog = toggleAnim.get();
        float trackX = x + 14;
        float trackY = y + height - 32;
        int trackCol = active
                ? RTConfigTheme.accent()
                : (toggleHovered ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal());
        if (isGlass && active) {
            nvg.drawRoundedRect(vg, trackX - 2f, trackY - 2f, 44f, 24f, RTConfigTheme.withAlpha(RTConfigTheme.accent(), toggleHovered ? 72 : 44), 12f);
        }
        nvg.drawRoundedRect(vg, trackX, trackY, 40, 20, trackCol, 10f);
        if (!active) {
            nvg.drawHollowRoundRect(vg, trackX, trackY, 40, 20, RTConfigTheme.controlBorder(), 10f, 1f);
        }
        float knobX = trackX + 3 + prog * 20f;
        nvg.drawRoundedRect(vg, knobX, trackY + 3, 14, 14, active ? RTConfigTheme.onAccent(255) : RTConfigTheme.text90(), 7f);

        String stateLabel = !entry.canToggle
                ? RTConfigI18n.tr("ACTIVE")
                : RTConfigI18n.tr(active ? "ON" : "OFF");
        nvg.drawText(vg, stateLabel, trackX + 48, trackY + 11,
                active ? RTConfigTheme.text100() : RTConfigTheme.text60(), 12f, Fonts.SEMIBOLD);

        // Bottom-right Keybind recorder pill (with amber conflict warning when overlapping)
        float bindX = x + width - 114;
        float bindY = y + height - 34;
        int bindBg = recordingBind
                ? RTConfigTheme.accent()
                : (hasConflict
                        ? RTConfigTheme.withAlpha(0xFFF59E0B, isBindHovered ? 56 : 30)
                        : (isBindHovered ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput()));
        int bindBorder = recordingBind
                ? RTConfigTheme.accent()
                : (hasConflict
                        ? 0xFFF59E0B
                        : (bindCode != 0 ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 145) : RTConfigTheme.controlBorder()));
        nvg.drawRoundedRect(vg, bindX, bindY, 100, 24, bindBg, 8f);
        nvg.drawHollowRoundRect(vg, bindX, bindY, 100, 24, bindBorder, 8f, hasConflict ? 1.35f : 1f);

        String bindText;
        if (recordingBind) {
            bindText = RTConfigI18n.tr("PRESS KEY...");
        } else if (bindCode == 0) {
            bindText = RTConfigI18n.tr("BIND");
        } else {
            String rawKey = bridge != null ? bridge.formatKeyCode(bindCode) : ("KEY " + bindCode);
            bindText = hasConflict ? ("! " + rawKey) : rawKey;
        }
        int bindTextCol = recordingBind
                ? RTConfigTheme.onAccent(255)
                : (hasConflict ? 0xFFFBBF24 : (bindCode != 0 ? RTConfigTheme.text100() : RTConfigTheme.text60()));
        nvg.drawCenteredText(vg, bindText, bindX + 50, bindY + 13, bindTextCol, 11f, Fonts.SEMIBOLD);

        // Handle clicks
        if (inputHandler.isClicked()) {
            if (recordingBind && !isBindHovered) {
                stopRecording();
            } else if (toggleHovered && bridge != null && entry.canToggle) {
                boolean next = bridge.toggleClientModule(entry.id);
                setActiveState(next);
                bridge.playUiSound(next ? 1.15f : 0.88f);
            } else if (isBindHovered) {
                if (parentPage != null) {
                    parentPage.stopAllBindRecordings(this);
                }
                recordingBind = !recordingBind;
                if (OneConfigGui.INSTANCE != null) {
                    OneConfigGui.INSTANCE.allowClose = !recordingBind;
                }
                if (bridge != null) {
                    bridge.playUiSound(recordingBind ? 1.08f : 0.92f);
                }
            } else if (favHovered && bridge != null) {
                this.favorited = bridge.toggleClientModuleFavorite(entry.id);
                bridge.playUiSound(this.favorited ? 1.22f : 0.90f);
            } else if (studioHovered && bridge != null) {
                bridge.playUiSound(1.06f);
                bridge.runClientModuleStudio(entry.studioActionId);
            } else if (iconEditHovered && bridge != null) {
                bridge.playUiSound(1.04f);
                bridge.openModIconEditor(entry.modIconGroup != null ? entry.modIconGroup : entry.name);
            } else if (cardBodyHovered && bridge != null) {
                OptionPage optPage = bridge.openClientModulePage(entry.id);
                if (optPage != null && OneConfigGui.INSTANCE != null) {
                    bridge.playUiSound(1.02f);
                    OneConfigGui.INSTANCE.openPage(new ModConfigPage(optPage, false, entry.id));
                }
            }
        }

        scissor.resetScissor(vg, cardScissor);
        Platform.getMousePlatform();
    }

    private void setActiveState(boolean next) {
        if (this.active == next) return;
        this.active = next;
        this.toggleAnim = new EaseOutExpo(180, next ? 0f : 1f, next ? 1f : 0f, false);
    }

    private static String fitTextWidth(NanoVGHelper nvg, long vg, String text, float maxW, float size, cc.polyfrost.oneconfig.renderer.font.Font font) {
        if (text == null || text.isEmpty()) return "";
        if (nvg.getTextWidth(vg, text, size, font) <= maxW) return text;
        String trimmed = text;
        while (trimmed.length() > 3 && nvg.getTextWidth(vg, trimmed + "...", size, font) > maxW) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed + "...";
    }

    private static void drawWrappedDescLines(NanoVGHelper nvg, long vg, String text, float x, float y,
                                             float maxW, float fontSize, float lineStep, int maxLines, int color) {
        if (text == null || text.isEmpty()) return;
        String[] words = text.trim().split("\\s+");
        StringBuilder cur = new StringBuilder();
        int lineIdx = 0;
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.isEmpty()) continue;
            if (cur.length() == 0) {
                cur.append(w);
            } else {
                String candidate = cur + " " + w;
                if (nvg.getTextWidth(vg, candidate, fontSize, Fonts.REGULAR) <= maxW) {
                    cur.append(' ').append(w);
                } else {
                    if (lineIdx >= maxLines - 1) {
                        for (int j = i; j < words.length; j++) {
                            cur.append(' ').append(words[j]);
                        }
                        break;
                    }
                    nvg.drawText(vg, cur.toString(), x, y + lineIdx * lineStep, color, fontSize, Fonts.REGULAR);
                    lineIdx++;
                    cur.setLength(0);
                    cur.append(w);
                }
            }
        }
        if (cur.length() > 0 && lineIdx < maxLines) {
            String finalLine = fitTextWidth(nvg, vg, cur.toString(), maxW, fontSize, Fonts.REGULAR);
            nvg.drawText(vg, finalLine, x, y + lineIdx * lineStep, color, fontSize, Fonts.REGULAR);
        }
    }

    private static String formatSectionLabel(String rawSection) {
        if ("HUD".equalsIgnoreCase(rawSection)) return "HUD";
        if ("VISUAL".equalsIgnoreCase(rawSection)) return "Visual";
        if ("MISC".equalsIgnoreCase(rawSection)) return "Misc";
        return rawSection;
    }
}
