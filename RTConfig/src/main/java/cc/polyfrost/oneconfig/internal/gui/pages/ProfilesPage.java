package cc.polyfrost.oneconfig.internal.gui.pages;

import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.bridge.RTConfigClientBridge;
import cc.polyfrost.oneconfig.internal.config.profiles.Profiles;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;

import java.util.List;

/**
 * Minimalist NanoVG Profiles management page:
 * - Supports Clean New Profile or Clone Current Profile
 * - Explicit Save Now button + reliable switching, renaming, and deleting
 * - Unified RTConfigTheme button styling & radius
 */
public class ProfilesPage extends Page {
    private final TextInputField nameInput = new TextInputField(280, 34, "Profile name...", false, false, SVGs.USERS_02, 12);
    private final BasicElement cloneToggle = new BasicElement(124, 34, false);
    private final BasicButton createButton = new BasicButton(136, BasicButton.SIZE_32, "Create Profile", BasicButton.ALIGNMENT_CENTER, ColorPalette.PRIMARY);
    private final BasicButton saveButton = new BasicButton(112, BasicButton.SIZE_32, "Save Now", BasicButton.ALIGNMENT_CENTER, ColorPalette.SECONDARY);
    private final BasicElement[] rowElements = new BasicElement[32];

    private boolean cloneCurrentOnCreate = true;
    private String renamingProfile = null;
    private int contentHeight = 520;

    public ProfilesPage() {
        super("Profiles");
        for (int i = 0; i < rowElements.length; i++) {
            rowElements[i] = new BasicElement(1000, 54, false);
        }
        createButton.setClickAction(this::handleCreateOrRename);
        saveButton.setClickAction(() -> {
            Profiles.saveCurrentProfile();
            RTConfigClientBridge bridge = RTConfigClientBridge.get();
            if (bridge != null) {
                bridge.showToast(RTConfigI18n.tr("Profiles"), RTConfigI18n.tr("Profile saved!"));
            }
        });
    }

    private void handleCreateOrRename() {
        String raw = nameInput.getInput() == null ? "" : nameInput.getInput().trim();
        String safe = raw.replaceAll("[\\\\/:*?\"<>|]", "").trim();
        if (safe.isEmpty()) {
            if (renamingProfile != null) {
                renamingProfile = null;
                createButton.setText("Create Profile");
                nameInput.setInput("");
            }
            return;
        }

        RTConfigClientBridge bridge = RTConfigClientBridge.get();
        if (renamingProfile != null) {
            if (!Profiles.doesProfileExist(safe)) {
                Profiles.renameProfile(renamingProfile, safe);
                if (bridge != null) {
                    bridge.showToast(RTConfigI18n.tr("Profiles"), RTConfigI18n.isRussian() ? ("Переименован: " + safe) : ("Renamed to: " + safe));
                }
            }
            renamingProfile = null;
            createButton.setText("Create Profile");
        } else {
            if (!Profiles.doesProfileExist(safe)) {
                Profiles.createProfile(safe, cloneCurrentOnCreate);
                Profiles.loadProfile(safe);
                if (bridge != null) {
                    bridge.showToast(RTConfigI18n.tr("Profiles"), RTConfigI18n.isRussian() ? ("Создан профиль: " + safe) : ("Created profile: " + safe));
                }
            }
        }
        nameInput.setInput("");
    }

    @Override
    public void keyTyped(char key, int keyCode) {
        nameInput.keyTyped(key, keyCode);
        if (key == '\r' || key == '\n') {
            handleCreateOrRename();
        }
    }

    @Override
    public void draw(long vg, int x, int y, InputHandler inputHandler) {
        NanoVGHelper nvg = NanoVGHelper.INSTANCE;
        String activeProfile = Profiles.getCurrentProfile();
        List<String> list = Profiles.getProfiles();

        int padX = x + 28;
        int fullW = 1000;
        int curY = y + 18;

        // Top Header & Creator Card
        nvg.drawRoundedRect(vg, padX, curY, fullW, 82, RTConfigTheme.bgCard(), 12f);
        nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, 81f, RTConfigTheme.controlBorder(), 12f, 1f);

        nvg.drawText(vg, RTConfigI18n.tr("Configuration Profiles"), padX + 18, curY + 26, RTConfigTheme.text100(), 16f, Fonts.SEMIBOLD);
        nvg.drawText(vg, RTConfigI18n.tr("Active") + ": " + (activeProfile == null ? "Default Profile" : activeProfile),
                padX + 18, curY + 49, RTConfigTheme.text60(), 12f, Fonts.REGULAR);

        createButton.setText(renamingProfile != null ? "Save Rename" : "Create Profile");

        nameInput.draw(vg, padX + 312, curY + 24, inputHandler);

        // Clone Current Toggle pill
        cloneToggle.update(padX + 602, curY + 24, inputHandler);
        boolean cloneHov = cloneToggle.isHovered();
        int cloneFill = cloneCurrentOnCreate
                ? RTConfigTheme.withAlpha(RTConfigTheme.accent(), 42)
                : (cloneHov ? RTConfigTheme.controlHover() : RTConfigTheme.bgInput());
        int cloneBorder = cloneCurrentOnCreate ? RTConfigTheme.accent() : RTConfigTheme.controlBorder();
        nvg.drawRoundedRect(vg, padX + 602, curY + 24, 124, 34, cloneFill, 7f);
        nvg.drawHollowRoundRect(vg, padX + 602.5f, curY + 24.5f, 123f, 33f, cloneBorder, 7f, 1f);
        nvg.drawCircle(vg, padX + 616, curY + 41, 4f, cloneCurrentOnCreate ? RTConfigTheme.accent() : RTConfigTheme.text40());
        nvg.drawText(vg, RTConfigI18n.tr("Clone Current"), padX + 626, curY + 41.5f,
                cloneCurrentOnCreate ? RTConfigTheme.text100() : RTConfigTheme.text75(), 11f, Fonts.MEDIUM);
        if (cloneToggle.isClicked()) {
            cloneCurrentOnCreate = !cloneCurrentOnCreate;
        }

        createButton.draw(vg, padX + 736, curY + 25, inputHandler);
        saveButton.draw(vg, padX + 878, curY + 25, inputHandler);

        curY += 98;

        // Profile cards list
        for (int i = 0; i < list.size(); i++) {
            String profile = list.get(i);
            boolean isActive = profile.equals(activeProfile);
            BasicElement rowEl = i < rowElements.length ? rowElements[i] : null;
            if (rowEl != null) {
                rowEl.update(padX, curY, inputHandler);
            }

            boolean rowHover = rowEl != null && rowEl.isHovered();
            int bg = isActive
                    ? RTConfigTheme.blend(RTConfigTheme.bgCard(), RTConfigTheme.accent(), 0.14f)
                    : (rowHover ? RTConfigTheme.controlHover() : RTConfigTheme.bgCard());
            int border = isActive ? RTConfigTheme.accent() : (rowHover ? RTConfigTheme.controlBorder() : RTConfigTheme.divider());

            nvg.drawRoundedRect(vg, padX, curY, fullW, 54, bg, 10f);
            nvg.drawHollowRoundRect(vg, padX + 0.5f, curY + 0.5f, fullW - 1f, 53f, border, 10f, isActive ? 1.5f : 1f);

            nvg.drawSvg(vg, SVGs.USERS_02, padX + 16, curY + 16, 22, 22, isActive ? RTConfigTheme.accent() : RTConfigTheme.text75());
            if (isActive) {
                nvg.drawCircle(vg, padX + 44, curY + 27, 3.5f, RTConfigTheme.accent());
                nvg.drawText(vg, profile, padX + 54, curY + 27, RTConfigTheme.text100(), 14f, Fonts.SEMIBOLD);
                nvg.drawText(vg, RTConfigI18n.tr("Active & auto-saved"), padX + 54, curY + 43, RTConfigTheme.accentLight(), 10.5f, Fonts.MEDIUM);
            } else {
                nvg.drawText(vg, profile, padX + 50, curY + 27, RTConfigTheme.text100(), 14f, Fonts.SEMIBOLD);
            }

            // Compact themed action buttons
            float btnH = Math.max(22f, 28f * RTConfigTheme.buttonHeightScale());
            float btnY = curY + (54f - btnH) * 0.5f;
            float btnR = RTConfigTheme.buttonCornerRadiusPx(btnH);
            float fontScale = RTConfigTheme.buttonFontScale();

            float useX = padX + 676;
            float renX = padX + 780;
            float delX = padX + 890;

            boolean canSwitch = !isActive;
            boolean useHover = canSwitch && inputHandler.isAreaHovered(useX, btnY, 96, btnH);
            drawRowButton(nvg, vg, useX, btnY, 96, btnH, btnR,
                    RTConfigI18n.tr(isActive ? "Active" : "Activate"),
                    11.5f * fontScale, false, useHover, !canSwitch, false);

            boolean renHover = inputHandler.isAreaHovered(renX, btnY, 102, btnH);
            drawRowButton(nvg, vg, renX, btnY, 102, btnH, btnR,
                    RTConfigI18n.tr("Rename"),
                    11.5f * fontScale, false, renHover, false, false);

            boolean canDelete = list.size() > 1;
            boolean delHover = canDelete && inputHandler.isAreaHovered(delX, btnY, 94, btnH);
            drawRowButton(nvg, vg, delX, btnY, 94, btnH, btnR,
                    RTConfigI18n.tr("Delete"),
                    11.5f * fontScale, false, delHover, !canDelete, true);

            if (inputHandler.isClicked()) {
                if (useHover) {
                    Profiles.loadProfile(profile);
                    RTConfigClientBridge bridge = RTConfigClientBridge.get();
                    if (bridge != null) {
                        bridge.showToast(RTConfigI18n.tr("Profiles"), profile);
                    }
                    return;
                } else if (renHover) {
                    renamingProfile = profile;
                    nameInput.setInput(profile);
                    return;
                } else if (delHover) {
                    if (profile.equals(renamingProfile)) {
                        renamingProfile = null;
                        nameInput.setInput("");
                        createButton.setText("Create Profile");
                    }
                    Profiles.deleteProfile(profile);
                    return;
                }
            }

            curY += 64;
        }

        contentHeight = (curY - y) + 24;
    }

    private static void drawRowButton(NanoVGHelper nvg, long vg, float x, float y, float w, float h, float r,
                                      String label, float fontSize, boolean active, boolean hovered, boolean disabled, boolean destructive) {
        int fill = RTConfigTheme.buttonFill(active, hovered, false, disabled, destructive, 0);
        int border = RTConfigTheme.buttonBorder(active, hovered, disabled, destructive);
        int textCol = RTConfigTheme.buttonTextColor(active, hovered, disabled, destructive);
        nvg.drawRoundedRect(vg, x, y, w, h, fill, r);
        nvg.drawHollowRoundRect(vg, x + 0.5f, y + 0.5f, w - 1f, h - 1f, border, r, 1f);
        nvg.drawCenteredText(vg, label, x + w * 0.5f, y + h * 0.5f + 0.5f, textCol, fontSize, Fonts.MEDIUM);
    }

    @Override
    public int getMaxScrollHeight() {
        return contentHeight;
    }

    @Override
    public boolean isBase() {
        return true;
    }
}
