package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.gui.IRtGuiContainerAccess;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-side container-only utilities for 1.8.9 Forge:
 * 1. Bedwars Fast Buy (shop-only, configurable key/mouse bind, ping-safe exact block cap)
 * 2. MouseTweaks inside GuiContainer only (Shift+LMB drag, Scroll Wheel quick-move, Shift+RMB mass transfer/drag)
 */
public final class RTConfigInventoryTweaks {

    private static final Pattern SHOP_COST_AFTER_NUM = Pattern.compile(
            "(?:^|\\s|:)\\d{1,4}\\s*(?:x\\s*)?(?:iron|gold|diamond|diamonds|emerald|emeralds|bronze|brick|bricks|coin|coins|token|tokens|\u0436\u0435\u043b(?:\u0435\u0437[\u0430\u043e]?|\\.)|\u0437\u043e\u043b\u043e\u0442[\u0430\u043e]?|\u0430\u043b\u043c\u0430\u0437(?:\u0430|\u043e\u0432)?|\u0438\u0437\u0443\u043c\u0440\u0443\u0434(?:\u0430|\u043e\u0432)?|\u0431\u0440\u043e\u043d\u0437[\u044b\u0430]?|\u043c\u043e\u043d\u0435\u0442(?:\u044b|\u0430)?|\u043a\u0438\u0440\u043f\u0438\u0447(?:\u0430|\u0435\u0439)?)");
    private static final Pattern SHOP_COST_AFTER_CUR = Pattern.compile(
            "(?:iron|gold|diamond|emerald|bronze|\u0436\u0435\u043b\u0435\u0437\u043e|\u0437\u043e\u043b\u043e\u0442\u043e|\u0430\u043b\u043c\u0430\u0437|\u0438\u0437\u0443\u043c\u0440\u0443\u0434|\u0431\u0440\u043e\u043d\u0437\u0430)\\s*[:\\-]\\s*\\d{1,4}");

    private static final Pattern BUNDLE_COUNT_AFTER_X = Pattern.compile("(?:^|\\s|\\()[x\u0445]\\s*(\\d{1,2})(?:$|\\s|\\)|[^\\da-zA-Z])");
    private static final Pattern BUNDLE_COUNT_BEFORE_X = Pattern.compile("(?:^|\\s|\\()(\\d{1,2})\\s*[x\u0445](?:$|\\s|\\)|[^\\da-zA-Z])");
    private static final Pattern BUNDLE_COUNT_PARENS = Pattern.compile("\\((\\d{1,2})\\)");
    private static final Pattern BUNDLE_COUNT_LABEL = Pattern.compile("(?:amount|quantity|count|\u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e|\u043a\u043e\u043b-\u0432\u043e)\\s*[:=]?\\s*(\\d{1,2})");

    private static final class PendingPurchase {
        final String familyKey;
        int remainingPending;
        final long createdAtMs;
        final long expiresAtMs;

        PendingPurchase(String familyKey, int yield, long createdAtMs, long expiresAtMs) {
            this.familyKey = familyKey;
            this.remainingPending = Math.max(1, yield);
            this.createdAtMs = createdAtMs;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private static final long HOLD_CHARGE_THRESHOLD_MS = 160L;
    private static final int[] SINGLE_ITEM_TIERS = {1, 2, 3, 4, 5, 6, 8, 10, 12, 16, 20, 24, 32, 48, 64};

    private static int activeWindowId = -1;
    private static final List<PendingPurchase> pendingPurchases = new ArrayList<>();
    private static final Map<String, Integer> lastObservedFamilyActual = new HashMap<>();
    private static long lastFastBuyAttemptMs = 0L;
    private static int lastFastBuySlot = -1;
    private static boolean fastBuyCapReachedFeedback = false;
    private static String lastOverlayLabel = "";
    private static boolean lastOverlayCapped = false;
    private static long lastOverlayTimeMs = 0L;

    // Continuous Hold state
    private static boolean continuousHoldActive = false;
    private static boolean continuousSingleClickOnly = false;
    private static boolean keyboardBindWasDown = false;

    // Charge Batch State (fastBuyMode == 1)
    private static boolean chargingLmb = false;
    private static boolean chargeCancelled = false;
    private static int chargeSlotNumber = -1;
    private static long chargeStartMs = 0L;
    private static int chargeTargetClicks = 1;
    private static int chargeTargetItems = 1;
    private static int chargeMaxClicks = 16;
    private static int chargeYieldPerClick = 1;
    private static boolean chargeIsBlock = false;
    private static String chargeFamilyKey = "";
    private static int chargeCap = 0;
    private static boolean chargeHasShopPrice = false;
    private static float chargeProgressFrac = 0f;

    // Queued Fixed Batch Dispatcher State
    private static int batchWindowId = -1;
    private static int batchSlotNumber = -1;
    private static int batchRemainingClicks = 0;
    private static int batchTotalClicks = 0;
    private static int batchCompletedClicks = 0;
    private static int batchYieldPerClick = 1;
    private static boolean batchIsBlock = false;
    private static String batchFamilyKey = "";
    private static int batchCap = 0;
    private static long nextBatchDispatchMs = 0L;
    private static boolean batchForceNormalClick = false;

    // MouseTweaks per-container drag state (never touches non-GUI PvP input)
    private static boolean lmbDragging = false;
    private static boolean rmbDragging = false;
    private static int lastDragMouseX = -1;
    private static int lastDragMouseY = -1;
    private static final Set<Integer> visitedDragSlots = new HashSet<>();

    private RTConfigInventoryTweaks() {
    }

    // ==================== Container Hooks ====================

    public static void onContainerDraw(GuiContainer gui, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || gui == null || gui.inventorySlots == null) {
            resetAllState();
            return;
        }
        Container container = gui.inventorySlots;
        if (container.windowId != activeWindowId) {
            resetWindowState(container.windowId);
        }

        Slot hoveredSlot = getSlotAtPosition(gui, mouseX, mouseY);
        long now = System.currentTimeMillis();
        prunePendingPurchases(mc, now);

        // 1. Fast Buy: Continuous Hold (mode 0) + Charge Fixed Batch (mode 1), shop-only
        if (RTConfigTweaksConfig.isFastBuyActive()) {
            processQueuedBatch(mc, gui, now);
            boolean bindHeld = isFastBuyBindDown(-1);
            boolean keyboardEdgeTrigger = !bindHasAnyMouseButton() && bindHeld && !keyboardBindWasDown;
            keyboardBindWasDown = bindHeld;

            if (RTConfigTweaksConfig.fastBuyMode == 0) {
                if (chargingLmb) {
                    clearChargeState();
                }
                if (keyboardEdgeTrigger && hoveredSlot != null && isFastBuyTargetSlot(mc, gui, hoveredSlot)) {
                    startContinuousHold(mc, gui, hoveredSlot, now);
                } else if (continuousHoldActive) {
                    if (!bindHeld) {
                        continuousHoldActive = false;
                        continuousSingleClickOnly = false;
                        fastBuyCapReachedFeedback = false;
                    } else if (!continuousSingleClickOnly && hoveredSlot != null && isFastBuyTargetSlot(mc, gui, hoveredSlot)) {
                        tryFastBuySlot(mc, gui, hoveredSlot, now, false);
                    }
                } else {
                    fastBuyCapReachedFeedback = false;
                    if (hoveredSlot != null && isFastBuyTargetSlot(mc, gui, hoveredSlot)) {
                        updateOverlayForSlot(mc, hoveredSlot.getStack(), now);
                    }
                }
            } else {
                continuousHoldActive = false;
                continuousSingleClickOnly = false;
                if (keyboardEdgeTrigger
                        && !chargingLmb
                        && hoveredSlot != null
                        && isFastBuyTargetSlot(mc, gui, hoveredSlot)) {
                    beginLmbCharge(mc, gui, hoveredSlot, now);
                } else if (chargingLmb) {
                    if (!bindHeld) {
                        commitLmbCharge(mc, gui, now);
                    } else if (!bindHasMouseButton(1) && Mouse.isCreated() && Mouse.isButtonDown(1)) {
                        cancelLmbCharge(now);
                    } else {
                        updateLmbChargeState(mc, gui, now);
                    }
                } else if (batchRemainingClicks <= 0) {
                    fastBuyCapReachedFeedback = false;
                    if (hoveredSlot != null && isFastBuyTargetSlot(mc, gui, hoveredSlot)) {
                        updateOverlayForSlot(mc, hoveredSlot.getStack(), now);
                    }
                }
            }

            if (RTConfigTweaksConfig.fastBuyShowOverlay && gui instanceof GuiChest
                    && (chargingLmb || batchRemainingClicks > 0 || isShopContainer(mc, gui, hoveredSlot))) {
                renderFastBuyOverlay(gui, hoveredSlot, now);
            }
        } else {
            continuousHoldActive = false;
            continuousSingleClickOnly = false;
            keyboardBindWasDown = false;
            clearChargeState();
            clearBatchState();
        }

        // 2. MouseTweaks continuous drag sweep in frames where cursor jumped rapidly
        if (RTConfigTweaksConfig.isMouseTweaksActive() && canRunMouseTweaksInGui(gui) && !chargingLmb && !continuousHoldActive) {
            boolean shift = GuiScreen.isShiftKeyDown();
            if (lmbDragging) {
                if (!shift || !Mouse.isCreated() || !Mouse.isButtonDown(0)) {
                    clearDragState();
                } else {
                    processDragSweep(mc, gui, mouseX, mouseY, false);
                }
            } else if (rmbDragging) {
                if (!shift || !Mouse.isCreated() || !Mouse.isButtonDown(1)) {
                    clearDragState();
                } else {
                    processDragSweep(mc, gui, mouseX, mouseY, true);
                }
            }
        } else {
            clearDragState();
        }
    }

    public static boolean onMouseClicked(GuiContainer gui, int mouseX, int mouseY, int mouseButton) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || gui == null || gui.inventorySlots == null) {
            return false;
        }
        Container container = gui.inventorySlots;
        if (container.windowId != activeWindowId) {
            resetWindowState(container.windowId);
        }

        Slot hoveredSlot = getSlotAtPosition(gui, mouseX, mouseY);
        long now = System.currentTimeMillis();
        prunePendingPurchases(mc, now);

        // Priority 1: Fast Buy inside shop containers when configured bind matches
        if (RTConfigTweaksConfig.isFastBuyActive()) {
            if (RTConfigTweaksConfig.fastBuyMode == 1 && chargingLmb && mouseButton == 1 && !bindHasMouseButton(1)) {
                cancelLmbCharge(now);
                return true;
            }
            if (hoveredSlot != null
                    && mc.thePlayer.inventory.getItemStack() == null
                    && bindHasMouseButton(mouseButton)
                    && isFastBuyBindDown(mouseButton)
                    && isFastBuyTargetSlot(mc, gui, hoveredSlot)) {
                if (RTConfigTweaksConfig.fastBuyMode == 1) {
                    beginLmbCharge(mc, gui, hoveredSlot, now);
                } else {
                    startContinuousHold(mc, gui, hoveredSlot, now);
                }
                return true;
            }
        }

        // Priority 2: MouseTweaks inside GuiContainer only
        if (!RTConfigTweaksConfig.isMouseTweaksActive() || !canRunMouseTweaksInGui(gui)) {
            return false;
        }

        if (!GuiScreen.isShiftKeyDown()) {
            return false;
        }
        // Only operate when cursor is empty so vanilla stack placement/splitting stays intact
        if (mc.thePlayer.inventory.getItemStack() != null) {
            return false;
        }

        if (mouseButton == 0 && RTConfigTweaksConfig.mouseTweaksLmbDrag) {
            clearDragState();
            lmbDragging = true;
            lastDragMouseX = mouseX;
            lastDragMouseY = mouseY;
            if (hoveredSlot != null && isValidMouseTweaksSlot(mc, gui, hoveredSlot) && hoveredSlot.getHasStack()) {
                visitedDragSlots.add(hoveredSlot.slotNumber);
                quickMoveSlot(mc, container, hoveredSlot);
                return true;
            }
            return hoveredSlot != null && isValidMouseTweaksSlot(mc, gui, hoveredSlot);
        }

        if (mouseButton == 1 && (RTConfigTweaksConfig.mouseTweaksShiftRmb || RTConfigTweaksConfig.mouseTweaksRmbDrag)) {
            clearDragState();
            if (RTConfigTweaksConfig.mouseTweaksRmbDrag) {
                rmbDragging = true;
                lastDragMouseX = mouseX;
                lastDragMouseY = mouseY;
            }
            if (hoveredSlot != null
                    && isValidMouseTweaksSlot(mc, gui, hoveredSlot)
                    && hoveredSlot.getHasStack()
                    && !isShopSlotProtected(mc, gui, hoveredSlot)) {
                visitedDragSlots.add(hoveredSlot.slotNumber);
                if (RTConfigTweaksConfig.mouseTweaksShiftRmb) {
                    massTransferMatching(mc, gui, container, hoveredSlot);
                } else {
                    quickMoveSlot(mc, container, hoveredSlot);
                }
                return true;
            }
        }

        return false;
    }

    public static boolean onMouseClickMove(GuiContainer gui, int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (chargingLmb || continuousHoldActive) {
            return true;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || gui == null || gui.inventorySlots == null) {
            return false;
        }
        if (!RTConfigTweaksConfig.isMouseTweaksActive() || !canRunMouseTweaksInGui(gui)) {
            return false;
        }
        if (!GuiScreen.isShiftKeyDown() || mc.thePlayer.inventory.getItemStack() != null) {
            return false;
        }

        if (clickedMouseButton == 0 && lmbDragging && RTConfigTweaksConfig.mouseTweaksLmbDrag) {
            processDragSweep(mc, gui, mouseX, mouseY, false);
            return true;
        }
        if (clickedMouseButton == 1 && rmbDragging && RTConfigTweaksConfig.mouseTweaksRmbDrag) {
            processDragSweep(mc, gui, mouseX, mouseY, true);
            return true;
        }
        return false;
    }

    public static void onMouseReleased(GuiContainer gui, int mouseX, int mouseY, int state) {
        if (bindHasMouseButton(state) && state >= 0) {
            continuousHoldActive = false;
            continuousSingleClickOnly = false;
            if (chargingLmb) {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.thePlayer != null && gui != null && gui.inventorySlots != null) {
                    commitLmbCharge(mc, gui, System.currentTimeMillis());
                } else {
                    clearChargeState();
                }
            }
        }
        if (state == 0 || state == 1 || state == -1) {
            clearDragState();
        }
    }

    public static boolean onHandleMouseInput(GuiContainer gui) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || gui == null || gui.inventorySlots == null) {
            return false;
        }
        if (!RTConfigTweaksConfig.isMouseTweaksActive()
                || !RTConfigTweaksConfig.mouseTweaksWheel
                || !canRunMouseTweaksInGui(gui)) {
            return false;
        }
        // Preserve native creative catalog & search wheel scrolling
        if (gui instanceof GuiContainerCreative) {
            return false;
        }

        int dWheel = Mouse.getEventDWheel();
        if (dWheel == 0) {
            return false;
        }
        if (mc.thePlayer.inventory.getItemStack() != null) {
            return false;
        }

        int mouseX = gui.width > 0 && mc.displayWidth > 0
                ? (Mouse.getEventX() * gui.width / mc.displayWidth)
                : 0;
        int mouseY = gui.height > 0 && mc.displayHeight > 0
                ? (gui.height - Mouse.getEventY() * gui.height / mc.displayHeight - 1)
                : 0;

        Slot hoveredSlot = getSlotAtPosition(gui, mouseX, mouseY);
        if (hoveredSlot == null || !isValidMouseTweaksSlot(mc, gui, hoveredSlot)) {
            return false;
        }
        if (isShopSlotProtected(mc, gui, hoveredSlot)) {
            return false;
        }

        boolean scrollUp = RTConfigTweaksConfig.mouseTweaksWheelInvert ? (dWheel < 0) : (dWheel > 0);
        return handleWheelTransfer(mc, gui, gui.inventorySlots, hoveredSlot, scrollUp);
    }

    // ==================== Fast Buy Logic ====================

    private static boolean bindHasMouseButton(int mouseButton) {
        if (mouseButton < 0) return false;
        OneKeyBind bind = RTConfigTweaksConfig.fastBuyHoldBind;
        if (bind == null) return false;
        List<Integer> keys = bind.getKeyBinds();
        if (keys == null || keys.isEmpty()) return false;
        int targetCode = mouseButton - 100;
        for (int i = 0; i < keys.size(); i++) {
            Integer code = keys.get(i);
            if (code != null && code == targetCode) {
                return true;
            }
        }
        return false;
    }

    private static boolean bindHasAnyMouseButton() {
        OneKeyBind bind = RTConfigTweaksConfig.fastBuyHoldBind;
        if (bind == null) return false;
        List<Integer> keys = bind.getKeyBinds();
        if (keys == null || keys.isEmpty()) return false;
        for (int i = 0; i < keys.size(); i++) {
            Integer code = keys.get(i);
            if (code != null && code < 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFastBuyBindDown(int justPressedMouseButton) {
        OneKeyBind bind = RTConfigTweaksConfig.fastBuyHoldBind;
        if (bind == null) return false;
        List<Integer> keys = bind.getKeyBinds();
        if (keys == null || keys.isEmpty()) return false;

        for (int i = 0; i < keys.size(); i++) {
            Integer codeObj = keys.get(i);
            if (codeObj == null || codeObj == 0) return false;
            int code = codeObj;
            if (code < 0) {
                int mouseBtn = code + 100;
                boolean matchJustPressed = (justPressedMouseButton >= 0 && mouseBtn == justPressedMouseButton);
                boolean matchHeld = Mouse.isCreated()
                        && mouseBtn >= 0
                        && mouseBtn < Mouse.getButtonCount()
                        && Mouse.isButtonDown(mouseBtn);
                if (!matchJustPressed && !matchHeld) {
                    return false;
                }
            } else if (code == Keyboard.KEY_LSHIFT || code == Keyboard.KEY_RSHIFT) {
                if (!Keyboard.isCreated()
                        || (!Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) && !Keyboard.isKeyDown(Keyboard.KEY_RSHIFT))) {
                    return false;
                }
            } else if (code == Keyboard.KEY_LMENU || code == Keyboard.KEY_RMENU) {
                if (!Keyboard.isCreated()
                        || (!Keyboard.isKeyDown(Keyboard.KEY_LMENU) && !Keyboard.isKeyDown(Keyboard.KEY_RMENU))) {
                    return false;
                }
            } else if (code == Keyboard.KEY_LCONTROL || code == Keyboard.KEY_RCONTROL) {
                if (!Keyboard.isCreated()
                        || (!Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) && !Keyboard.isKeyDown(Keyboard.KEY_RCONTROL))) {
                    return false;
                }
            } else {
                if (!Keyboard.isCreated() || code < 0 || code >= Keyboard.KEYBOARD_SIZE || !Keyboard.isKeyDown(code)) {
                    return false;
                }
            }
        }

        if (RTConfigTweaksConfig.fastBuyRequireShift && !GuiScreen.isShiftKeyDown()) {
            return false;
        }
        return true;
    }

    private static boolean isBlockedNonShopContainer(IInventory lower) {
        if (lower == null) return false;
        String rawName = lower.getName() != null
                ? stripFormatting(lower.getName()).toLowerCase(Locale.ENGLISH)
                : "";
        if (containsAnyKeyword(rawName, "enderchest", "container.enderchest", "shulker")) {
            return true;
        }
        String rawTitle = lower.getDisplayName() != null
                ? stripFormatting(lower.getDisplayName().getUnformattedText()).toLowerCase(Locale.ENGLISH)
                : "";
        return containsAnyKeyword(rawTitle,
                "ender chest", "enderchest", "e-chest", "echest",
                "\u044d\u043d\u0434\u0435\u0440", "\u0441\u0443\u043d\u0434\u0443\u043a \u043a\u0440\u0430\u044f",
                "personal chest", "personal vault", "vault",
                "\u043b\u0438\u0447\u043d\u044b\u0439 \u0441\u0443\u043d\u0434\u0443\u043a", "\u0445\u0440\u0430\u043d\u0438\u043b\u0438\u0449",
                "backpack", "\u0440\u044e\u043a\u0437\u0430\u043a",
                "shulker", "\u0448\u0430\u043b\u043a\u0435\u0440",
                "trash", "\u043c\u0443\u0441\u043e\u0440\u043a");
    }

    private static boolean isShopContainer(Minecraft mc, GuiContainer gui, Slot hoveredSlot) {
        if (mc == null || mc.thePlayer == null || !(gui instanceof GuiChest) || !(gui.inventorySlots instanceof ContainerChest)) {
            return false;
        }

        ContainerChest chest = (ContainerChest) gui.inventorySlots;
        IInventory lower = chest.getLowerChestInventory();
        if (isBlockedNonShopContainer(lower)) {
            return false;
        }
        if (RTConfigTweaksConfig.fastBuyShopDetection == 1) {
            return true;
        }

        String rawTitle = lower != null && lower.getDisplayName() != null
                ? stripFormatting(lower.getDisplayName().getUnformattedText()).toLowerCase(Locale.ENGLISH)
                : "";

        if (containsAnyKeyword(rawTitle,
                "team chest", "storage",
                "\u043a\u043e\u043c\u0430\u043d\u0434\u043d\u044b\u0439 \u0441\u0443\u043d\u0434\u0443\u043a",
                "\u0441\u0443\u043d\u0434\u0443\u043a \u043a\u043e\u043c\u0430\u043d\u0434\u044b",
                "\u0442\u0430\u0439\u043d\u0438\u043a")) {
            return false;
        }

        if (hoveredSlot != null && hoveredSlot.inventory != mc.thePlayer.inventory && hoveredSlot.getHasStack()
                && hasStrictShopTooltip(mc, hoveredSlot.getStack())) {
            return true;
        }

        if (containsAnyKeyword(rawTitle,
                "shop", "quick buy", "bedwars", "bed wars", "item shop", "team upgrades",
                "\u043c\u0430\u0433\u0430\u0437\u0438\u043d",
                "\u0431\u044b\u0441\u0442\u0440\u0430\u044f \u043f\u043e\u043a\u0443\u043f\u043a\u0430",
                "\u0437\u0430\u043a\u0443\u043f", "\u0442\u043e\u0440\u0433\u043e\u0432",
                "\u043b\u0430\u0432\u043e\u0447", "\u043b\u0430\u0432\u043a\u0430",
                "\u0443\u043b\u0443\u0447\u0448\u0435\u043d")) {
            return true;
        }

        // Check if any item in the chest half carries an explicit shop price/purchase lore line
        List<Slot> slots = gui.inventorySlots.inventorySlots;
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            if (s != null && s.inventory != mc.thePlayer.inventory && s.getHasStack()) {
                if (hasStrictShopTooltip(mc, s.getStack())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasStrictShopTooltip(Minecraft mc, ItemStack stack) {
        if (stack == null || mc == null || mc.thePlayer == null) return false;
        try {
            List<String> lines = stack.getTooltip(mc.thePlayer, false);
            if (lines == null || lines.size() <= 1) return false;
            // Start at i = 1 to ignore item display name (e.g. "Iron Ingot" or "Diamond Sword" inside a chest)
            for (int i = 1; i < lines.size(); i++) {
                String clean = stripFormatting(lines.get(i)).toLowerCase(Locale.ENGLISH);
                if (clean.isEmpty()) continue;
                if (containsAnyKeyword(clean,
                        "cost:", "price:", "click to purchase", "click to buy", "click to equip",
                        "quick buy", "already unlocked", "cannot afford", "don't have enough",
                        "\u0446\u0435\u043d\u0430", "\u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c",
                        "\u043d\u0430\u0436\u043c\u0438\u0442\u0435, \u0447\u0442\u043e\u0431\u044b \u043a\u0443\u043f\u0438\u0442\u044c",
                        "\u043d\u0430\u0436\u043c\u0438\u0442\u0435 \u0434\u043b\u044f \u043f\u043e\u043a\u0443\u043f\u043a\u0438",
                        "\u043a\u0443\u043f\u0438\u0442\u044c \u0437\u0430",
                        "\u043d\u0435 \u0445\u0432\u0430\u0442\u0430\u0435\u0442",
                        "\u043d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e",
                        "\u043b\u043a\u043c -", "\u043b\u043a\u043c \u2014",
                        "\u043f\u043a\u043c -", "\u043f\u043a\u043c \u2014")) {
                    return true;
                }
                if (SHOP_COST_AFTER_NUM.matcher(clean).find() || SHOP_COST_AFTER_CUR.matcher(clean).find()) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isFastBuyTargetSlot(Minecraft mc, GuiContainer gui, Slot slot) {
        if (mc == null || mc.thePlayer == null || gui == null || slot == null) return false;
        if (slot.inventory == mc.thePlayer.inventory) return false;
        if (!slot.getHasStack()) return false;
        if (!isShopContainer(mc, gui, slot)) return false;

        ItemStack stack = slot.getStack();
        if (stack == null || stack.getItem() == null) return false;

        // Ignore decorative glass panes/barriers in shop borders unless they actually have a price tooltip
        if (stack.getItem() instanceof ItemBlock) {
            Block b = ((ItemBlock) stack.getItem()).getBlock();
            if ((b == Blocks.stained_glass_pane || b == Blocks.glass_pane || b == Blocks.barrier)
                    && !hasStrictShopTooltip(mc, stack)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isShopSlotProtected(Minecraft mc, GuiContainer gui, Slot slot) {
        return RTConfigTweaksConfig.isFastBuyActive()
                && slot != null
                && mc != null
                && mc.thePlayer != null
                && slot.inventory != mc.thePlayer.inventory
                && isShopContainer(mc, gui, slot);
    }

    private static void startContinuousHold(Minecraft mc, GuiContainer gui, Slot slot, long now) {
        ItemStack shopStack = slot.getStack();
        if (shopStack == null) return;
        boolean isBuildingBlock = isBuildingBlock(shopStack);
        int yield = resolvePurchaseYield(mc, shopStack, isBuildingBlock);
        boolean hasPrice = hasStrictShopTooltip(mc, shopStack);
        continuousHoldActive = true;
        continuousSingleClickOnly = (RTConfigTweaksConfig.fastBuyShopDetection == 0 && !hasPrice && yield == 1);
        tryFastBuySlot(mc, gui, slot, now, true);
    }

    private static void tryFastBuySlot(Minecraft mc, GuiContainer gui, Slot slot, long now, boolean initialPress) {
        ItemStack shopStack = slot.getStack();
        if (shopStack == null) return;

        if (lastFastBuySlot != slot.slotNumber) {
            lastFastBuySlot = slot.slotNumber;
            fastBuyCapReachedFeedback = false;
        }

        boolean isBuildingBlock = isBuildingBlock(shopStack);
        String familyKey = resolveFamilyKey(shopStack, isBuildingBlock);
        int yieldPerClick = resolvePurchaseYield(mc, shopStack, isBuildingBlock);
        int actualCount = countMatchingInventoryItems(mc, shopStack, isBuildingBlock);
        if (initialPress) {
            expireStaleFailedPending(familyKey, now);
        }
        int pendingCount = getPendingCountForFamily(familyKey);
        int effectiveCount = actualCount + pendingCount;

        int cap = isBuildingBlock
                ? (RTConfigTweaksConfig.fastBuyBlockLimitEnabled ? Math.max(1, RTConfigTweaksConfig.fastBuyMaxBlocks) : 0)
                : Math.max(0, RTConfigTweaksConfig.fastBuyNonBlockLimit);

        if (cap > 0) {
            boolean preventOvercap = isBuildingBlock && RTConfigTweaksConfig.fastBuyPreventOvercap;
            boolean atOrOverCap = effectiveCount >= cap
                    || (preventOvercap && effectiveCount + yieldPerClick > cap);
            updateOverlayText(effectiveCount, cap, true, atOrOverCap, now);
            if (atOrOverCap) {
                fastBuyCapReachedFeedback = true;
                return;
            }
        } else {
            updateOverlayText(effectiveCount, 0, isBuildingBlock, false, now);
        }

        long minDelay = Math.max(25L, RTConfigTweaksConfig.fastBuyDelayMs);
        if (!initialPress && now - lastFastBuyAttemptMs < minDelay) {
            return;
        }

        boolean hasPrice = hasStrictShopTooltip(mc, shopStack);
        if (!initialPress && RTConfigTweaksConfig.fastBuyShopDetection == 0 && !hasPrice && yieldPerClick == 1) {
            return;
        }
        int mode = (continuousSingleClickOnly || (!hasPrice && RTConfigTweaksConfig.fastBuyShopDetection == 0 && yieldPerClick == 1))
                ? 0
                : (RTConfigTweaksConfig.fastBuyClickMode == 1 ? 1 : 0);

        if (!sendShopClickPacket(mc, gui, slot, mode)) {
            return;
        }
        lastFastBuyAttemptMs = now;
        fastBuyCapReachedFeedback = false;

        long ttl = getDynamicPendingTtlMs(mc);
        lastObservedFamilyActual.put(familyKey, actualCount);
        pendingPurchases.add(new PendingPurchase(familyKey, yieldPerClick, now, now + ttl));
        updateOverlayText(effectiveCount + yieldPerClick, cap, isBuildingBlock,
                cap > 0 && ((effectiveCount + yieldPerClick) >= cap
                        || (isBuildingBlock && RTConfigTweaksConfig.fastBuyPreventOvercap
                        && (effectiveCount + yieldPerClick * 2) > cap)),
                now);
    }

    private static boolean sendShopClickPacket(Minecraft mc, GuiContainer gui, Slot slot, int mode) {
        if (mc == null || mc.thePlayer == null || gui == null || gui.inventorySlots == null || slot == null) {
            return false;
        }
        ItemStack stack = slot.getStack();
        if (stack == null) {
            return false;
        }
        if (mc.getNetHandler() != null) {
            short actionNumber = gui.inventorySlots.getNextTransactionID(mc.thePlayer.inventory);
            mc.getNetHandler().addToSendQueue(new C0EPacketClickWindow(
                    gui.inventorySlots.windowId,
                    slot.slotNumber,
                    0,
                    mode,
                    stack.copy(),
                    actionNumber
            ));
            return true;
        }
        mc.playerController.windowClick(gui.inventorySlots.windowId, slot.slotNumber, 0, mode, mc.thePlayer);
        return true;
    }

    private static long getDynamicPendingTtlMs(Minecraft mc) {
        int pingMs = 90;
        try {
            if (mc != null && mc.getNetHandler() != null && mc.thePlayer != null) {
                NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
                if (info != null && info.getResponseTime() > 0) {
                    pingMs = info.getResponseTime();
                }
            }
        } catch (Throwable ignored) {
        }
        return Math.max(240L, Math.min(750L, pingMs * 2L + 140L));
    }

    private static void expireStaleFailedPending(String familyKey, long now) {
        Iterator<PendingPurchase> it = pendingPurchases.iterator();
        while (it.hasNext()) {
            PendingPurchase p = it.next();
            if (p != null && p.familyKey.equals(familyKey) && now - p.createdAtMs >= 140L) {
                it.remove();
            }
        }
    }

    private static void beginLmbCharge(Minecraft mc, GuiContainer gui, Slot slot, long now) {
        ItemStack shopStack = slot.getStack();
        if (shopStack == null) return;
        clearBatchState();

        chargeCancelled = false;
        chargingLmb = true;
        chargeSlotNumber = slot.slotNumber;
        chargeStartMs = now;
        chargeIsBlock = isBuildingBlock(shopStack);
        chargeFamilyKey = resolveFamilyKey(shopStack, chargeIsBlock);
        chargeYieldPerClick = resolvePurchaseYield(mc, shopStack, chargeIsBlock);
        chargeHasShopPrice = hasStrictShopTooltip(mc, shopStack);
        chargeCap = chargeIsBlock
                ? (RTConfigTweaksConfig.fastBuyBlockLimitEnabled ? Math.max(1, RTConfigTweaksConfig.fastBuyMaxBlocks) : 0)
                : Math.max(0, RTConfigTweaksConfig.fastBuyNonBlockLimit);
        updateLmbChargeState(mc, gui, now);
    }

    private static void updateLmbChargeState(Minecraft mc, GuiContainer gui, long now) {
        if (!chargingLmb || chargeCancelled) return;
        Slot slot = getSlotByNumber(gui.inventorySlots, chargeSlotNumber);
        if (slot == null || !slot.getHasStack()) {
            cancelLmbCharge(now);
            return;
        }

        ItemStack stack = slot.getStack();
        int actualCount = countByFamilyKey(mc, chargeFamilyKey);
        int pendingCount = getPendingCountForFamily(chargeFamilyKey);
        int effectiveCount = actualCount + pendingCount;

        int maxAllowedClicks;
        boolean alreadyAtCap = false;
        if (chargeCap > 0) {
            int remaining = Math.max(0, chargeCap - effectiveCount);
            if (remaining <= 0) {
                maxAllowedClicks = 0;
                alreadyAtCap = true;
            } else {
                boolean preventOvercap = chargeIsBlock && RTConfigTweaksConfig.fastBuyPreventOvercap;
                maxAllowedClicks = preventOvercap
                        ? (remaining / Math.max(1, chargeYieldPerClick))
                        : ((remaining + chargeYieldPerClick - 1) / Math.max(1, chargeYieldPerClick));
                if (maxAllowedClicks <= 0) {
                    alreadyAtCap = true;
                }
            }
        } else {
            maxAllowedClicks = (chargeYieldPerClick > 1) ? 16 : 64;
        }
        // Shop navigation tabs without a price tooltip should stay crisp single clicks
        if (RTConfigTweaksConfig.fastBuyShopDetection == 0 && !chargeHasShopPrice && chargeYieldPerClick == 1) {
            maxAllowedClicks = Math.min(maxAllowedClicks, 1);
        }

        chargeMaxClicks = Math.max(1, maxAllowedClicks);
        if (alreadyAtCap) {
            chargeTargetClicks = 0;
            chargeTargetItems = 0;
            chargeProgressFrac = 1.0f;
            fastBuyCapReachedFeedback = true;
            updateOverlayText(effectiveCount, chargeCap, chargeIsBlock, true, now);
            return;
        }

        long elapsed = Math.max(0L, now - chargeStartMs);
        int desiredClicks;
        if (elapsed < HOLD_CHARGE_THRESHOLD_MS) {
            desiredClicks = 1;
        } else {
            long stepMs = Math.max(60L, RTConfigTweaksConfig.fastBuyChargeStepMs);
            int stepIdx = 1 + (int) ((elapsed - HOLD_CHARGE_THRESHOLD_MS) / stepMs);
            if (chargeYieldPerClick > 1) {
                desiredClicks = 1 + stepIdx;
            } else {
                int idx = Math.min(SINGLE_ITEM_TIERS.length - 1, stepIdx);
                desiredClicks = SINGLE_ITEM_TIERS[idx];
            }
        }

        chargeTargetClicks = Math.max(1, Math.min(maxAllowedClicks, desiredClicks));
        chargeTargetItems = chargeTargetClicks * chargeYieldPerClick;
        chargeProgressFrac = maxAllowedClicks > 1
                ? Math.min(1.0f, (chargeTargetClicks - 1f) / (float) (maxAllowedClicks - 1f))
                : 1.0f;

        boolean cappedAtTarget = (chargeCap > 0 && chargeTargetClicks >= maxAllowedClicks && desiredClicks >= maxAllowedClicks);
        fastBuyCapReachedFeedback = cappedAtTarget;

        boolean ru = RTConfigI18n.isRussian();
        String itemsTxt = chargeYieldPerClick > 1
                ? (chargeTargetItems + " (" + chargeTargetClicks + "×" + chargeYieldPerClick + ")")
                : String.valueOf(chargeTargetItems);
        if (elapsed >= HOLD_CHARGE_THRESHOLD_MS || chargeTargetClicks > 1) {
            lastOverlayLabel = (ru ? "Закупка: " : "Buy Fixed: ") + itemsTxt
                    + (chargeCap > 0 ? (" [" + (effectiveCount + chargeTargetItems) + "/" + chargeCap + "]") : "");
        } else if (chargeCap > 0) {
            updateOverlayText(effectiveCount, chargeCap, chargeIsBlock, false, now);
            return;
        } else {
            lastOverlayLabel = (ru ? "Покупка: " : "Buy: ") + itemsTxt;
        }
        lastOverlayCapped = cappedAtTarget;
        lastOverlayTimeMs = now;
    }

    private static void commitLmbCharge(Minecraft mc, GuiContainer gui, long now) {
        if (!chargingLmb) return;
        if (chargeCancelled) {
            clearChargeState();
            return;
        }
        updateLmbChargeState(mc, gui, now);

        int clicksToQueue = chargeTargetClicks;
        int slotNum = chargeSlotNumber;
        int yield = chargeYieldPerClick;
        boolean isBlock = chargeIsBlock;
        String familyKey = chargeFamilyKey;
        int cap = chargeCap;
        boolean forceNormal = (!chargeHasShopPrice && RTConfigTweaksConfig.fastBuyShopDetection == 0 && yield == 1 && clicksToQueue == 1);
        clearChargeState();

        if (clicksToQueue <= 0) {
            fastBuyCapReachedFeedback = true;
            return;
        }

        batchWindowId = gui.inventorySlots.windowId;
        batchSlotNumber = slotNum;
        batchRemainingClicks = clicksToQueue;
        batchTotalClicks = clicksToQueue;
        batchCompletedClicks = 0;
        batchYieldPerClick = yield;
        batchIsBlock = isBlock;
        batchFamilyKey = familyKey;
        batchCap = cap;
        batchForceNormalClick = forceNormal;
        nextBatchDispatchMs = 0L;

        processQueuedBatch(mc, gui, now);
    }

    private static void cancelLmbCharge(long now) {
        clearChargeState();
        chargeCancelled = true;
        fastBuyCapReachedFeedback = true;
        lastOverlayLabel = RTConfigI18n.isRussian() ? "Закупка отменена" : "Fast Buy cancelled";
        lastOverlayCapped = true;
        lastOverlayTimeMs = now;
    }

    private static void processQueuedBatch(Minecraft mc, GuiContainer gui, long now) {
        if (batchRemainingClicks <= 0) return;
        if (gui.inventorySlots == null || gui.inventorySlots.windowId != batchWindowId) {
            clearBatchState();
            return;
        }
        if (now < nextBatchDispatchMs) return;

        Slot slot = getSlotByNumber(gui.inventorySlots, batchSlotNumber);
        if (slot == null || !slot.getHasStack()) {
            clearBatchState();
            return;
        }

        if (batchCap > 0) {
            int actualCount = countByFamilyKey(mc, batchFamilyKey);
            int effectiveCount = actualCount + getPendingCountForFamily(batchFamilyKey);
            boolean preventOvercap = batchIsBlock && RTConfigTweaksConfig.fastBuyPreventOvercap;
            boolean atCap = effectiveCount >= batchCap
                    || (preventOvercap && effectiveCount + batchYieldPerClick > batchCap);
            if (atCap) {
                clearBatchState();
                fastBuyCapReachedFeedback = true;
                updateOverlayText(effectiveCount, batchCap, batchIsBlock, true, now);
                return;
            }
        }

        int mode = (!batchForceNormalClick && RTConfigTweaksConfig.fastBuyClickMode == 1) ? 1 : 0;
        int actualBefore = countByFamilyKey(mc, batchFamilyKey);
        if (!sendShopClickPacket(mc, gui, slot, mode)) {
            clearBatchState();
            return;
        }
        lastObservedFamilyActual.put(batchFamilyKey, actualBefore);
        pendingPurchases.add(new PendingPurchase(batchFamilyKey, batchYieldPerClick, now, now + getDynamicPendingTtlMs(mc)));

        batchRemainingClicks--;
        batchCompletedClicks++;
        nextBatchDispatchMs = now + Math.max(25L, RTConfigTweaksConfig.fastBuyDelayMs);

        if (batchTotalClicks > 1) {
            boolean ru = RTConfigI18n.isRussian();
            int boughtItems = batchCompletedClicks * batchYieldPerClick;
            int totalItems = batchTotalClicks * batchYieldPerClick;
            lastOverlayLabel = (ru ? "\u041a\u0443\u043f\u043b\u0435\u043d\u043e: " : "Buying: ") + boughtItems + " / " + totalItems;
            lastOverlayCapped = false;
            lastOverlayTimeMs = now;
        }
        if (batchRemainingClicks <= 0) {
            clearBatchState();
        }
    }

    private static Slot getSlotByNumber(Container container, int slotNumber) {
        if (container == null || slotNumber < 0) return null;
        List<Slot> slots = container.inventorySlots;
        if (slotNumber < slots.size()) {
            Slot direct = slots.get(slotNumber);
            if (direct != null && direct.slotNumber == slotNumber) {
                return direct;
            }
        }
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            if (s != null && s.slotNumber == slotNumber) {
                return s;
            }
        }
        return null;
    }

    private static void clearChargeState() {
        chargingLmb = false;
        chargeCancelled = false;
        chargeSlotNumber = -1;
        chargeStartMs = 0L;
        chargeTargetClicks = 1;
        chargeTargetItems = 1;
        chargeMaxClicks = 16;
        chargeYieldPerClick = 1;
        chargeProgressFrac = 0f;
    }

    private static void clearBatchState() {
        batchWindowId = -1;
        batchSlotNumber = -1;
        batchRemainingClicks = 0;
        batchTotalClicks = 0;
        batchCompletedClicks = 0;
        batchForceNormalClick = false;
        nextBatchDispatchMs = 0L;
    }

    private static void updateOverlayForSlot(Minecraft mc, ItemStack shopStack, long now) {
        if (shopStack == null || !RTConfigTweaksConfig.fastBuyShowOverlay) return;
        boolean isBuildingBlock = isBuildingBlock(shopStack);
        if (!isBuildingBlock && RTConfigTweaksConfig.fastBuyNonBlockLimit <= 0) return;

        int cap = isBuildingBlock
                ? (RTConfigTweaksConfig.fastBuyBlockLimitEnabled ? Math.max(1, RTConfigTweaksConfig.fastBuyMaxBlocks) : 0)
                : Math.max(0, RTConfigTweaksConfig.fastBuyNonBlockLimit);
        if (cap <= 0) return;

        String familyKey = resolveFamilyKey(shopStack, isBuildingBlock);
        int actualCount = countMatchingInventoryItems(mc, shopStack, isBuildingBlock);
        int effectiveCount = actualCount + getPendingCountForFamily(familyKey);
        int yieldPerClick = resolvePurchaseYield(mc, shopStack, isBuildingBlock);
        boolean capped = effectiveCount >= cap
                || (isBuildingBlock && RTConfigTweaksConfig.fastBuyPreventOvercap && effectiveCount + yieldPerClick > cap);
        updateOverlayText(effectiveCount, cap, isBuildingBlock, capped, now);
    }

    private static void updateOverlayText(int count, int cap, boolean isBlock, boolean capped, long now) {
        String prefix = RTConfigI18n.isRussian() ? "\u0411\u044b\u0441\u0442\u0440\u044b\u0439 \u0437\u0430\u043a\u0443\u043f: " : "Fast Buy: ";
        if (cap > 0) {
            String suffix = capped ? (RTConfigI18n.isRussian() ? " (\u041b\u0418\u041c\u0418\u0422)" : " (CAP)") : "";
            lastOverlayLabel = prefix + count + " / " + cap + suffix;
        } else {
            lastOverlayLabel = prefix + count;
        }
        lastOverlayCapped = capped;
        lastOverlayTimeMs = now;
    }

    private static void renderFastBuyOverlay(GuiContainer gui, Slot hoveredSlot, long now) {
        if (lastOverlayLabel == null || lastOverlayLabel.isEmpty()) return;
        boolean activeMode = chargingLmb || batchRemainingClicks > 0
                || (RTConfigTweaksConfig.fastBuyMode == 0 && continuousHoldActive && isFastBuyBindDown(-1));
        if (now - lastOverlayTimeMs > 1500L && !activeMode) return;
        if (!(gui instanceof IRtGuiContainerAccess)) return;

        IRtGuiContainerAccess acc = (IRtGuiContainerAccess) gui;
        int guiLeft = acc.rtconfig$getGuiLeft();
        int guiTop = acc.rtconfig$getGuiTop();
        int xSize = acc.rtconfig$getXSize();
        int ySize = acc.rtconfig$getYSize();

        final String text = lastOverlayLabel;
        final boolean capped = lastOverlayCapped || fastBuyCapReachedFeedback;
        final int accent = RTConfigTheme.accent();
        final float cy = guiTop + ySize + 5f;
        final float maxBottom = gui.height - 20f;
        final float pillY = cy <= maxBottom ? cy : Math.max(4f, guiTop - 22f);
        final boolean showChargeBar = chargingLmb && (now - chargeStartMs >= HOLD_CHARGE_THRESHOLD_MS || chargeTargetClicks > 1);
        final float chargeFrac = Math.max(0f, Math.min(1f, chargeProgressFrac));
        final Slot activeChargeSlot = chargingLmb ? getSlotByNumber(gui.inventorySlots, chargeSlotNumber) : null;
        final int slotBadgeCount = chargeTargetItems;

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            float textW = nvg.getTextWidth(vg, text, 9.2f, Fonts.SEMIBOLD);
            float pillW = textW + 18f;
            float pillH = showChargeBar ? 20f : 16f;
            float pillX = guiLeft + (xSize - pillW) * 0.5f;

            int bg = capped ? 0xD8261014 : 0xCC111319;
            int border = capped ? 0xE0F44336 : RTConfigTheme.withAlpha(accent, 185);
            int dotCol = capped ? 0xFFFF5252 : 0xFF4ADE80;
            int textCol = capped ? 0xFFFFB4B4 : 0xFFF2F5FA;

            nvg.drawRoundedRect(vg, pillX, pillY, pillW, pillH, bg, 5.5f);
            nvg.drawHollowRoundRect(vg, pillX, pillY, pillW, pillH, border, 5.5f, 0.9f);
            nvg.drawCircle(vg, pillX + 7f, pillY + (showChargeBar ? 8.0f : pillH * 0.5f), 2.2f, dotCol);
            nvg.drawText(vg, text, pillX + 12.5f, pillY + (showChargeBar ? 8.3f : pillH * 0.5f + 0.5f), textCol, 9.2f, Fonts.SEMIBOLD);

            if (showChargeBar) {
                float barX = pillX + 6f;
                float barY = pillY + 14.5f;
                float barW = Math.max(12f, pillW - 12f);
                nvg.drawRoundedRect(vg, barX, barY, barW, 2.5f, 0x45FFFFFF, 1.25f);
                if (chargeFrac > 0.01f) {
                    nvg.drawRoundedRect(vg, barX, barY, Math.max(3f, barW * chargeFrac), 2.5f,
                            capped ? 0xFFF97316 : RTConfigTheme.withAlpha(accent, 240), 1.25f);
                }
            }

            if (activeChargeSlot != null && slotBadgeCount > 0) {
                float sx = guiLeft + activeChargeSlot.xDisplayPosition;
                float sy = guiTop + activeChargeSlot.yDisplayPosition;
                nvg.drawHollowRoundRect(vg, sx - 1.5f, sy - 1.5f, 19f, 19f,
                        capped ? 0xFFF97316 : RTConfigTheme.withAlpha(accent, 235), 3.5f, 1.3f);
                if (showChargeBar) {
                    String tag = "×" + slotBadgeCount;
                    float tw = nvg.getTextWidth(vg, tag, 7.6f, Fonts.BOLD) + 6f;
                    float bx = sx + 8f - tw * 0.5f;
                    float by = sy - 11f;
                    nvg.drawRoundedRect(vg, bx, by, tw, 10f, 0xE60B0C12, 3.5f);
                    nvg.drawHollowRoundRect(vg, bx, by, tw, 10f, RTConfigTheme.withAlpha(accent, 210), 3.5f, 0.8f);
                    nvg.drawCenteredText(vg, tag, bx + tw * 0.5f, by + 5.2f, 0xFFFFFFFF, 7.6f, Fonts.BOLD);
                }
            }
        });
        restoreMinecraftGuiState();
    }

    private static void prunePendingPurchases(Minecraft mc, long now) {
        if (pendingPurchases.isEmpty()) {
            lastObservedFamilyActual.clear();
            return;
        }

        List<String> familiesToReconcile = new ArrayList<>();
        Set<String> seenFamilies = new HashSet<>();
        Iterator<PendingPurchase> it = pendingPurchases.iterator();
        while (it.hasNext()) {
            PendingPurchase p = it.next();
            if (p == null || now >= p.expiresAtMs || p.remainingPending <= 0) {
                it.remove();
                continue;
            }
            if (seenFamilies.add(p.familyKey)) {
                familiesToReconcile.add(p.familyKey);
            }
        }

        for (int i = 0; i < familiesToReconcile.size(); i++) {
            String familyKey = familiesToReconcile.get(i);
            int currentActual = countByFamilyKey(mc, familyKey);
            reconcileFamilyPending(familyKey, currentActual, now);
        }
    }

    private static void reconcileFamilyPending(String familyKey, int currentActual, long now) {
        Integer prevObj = lastObservedFamilyActual.get(familyKey);
        int prevActual = prevObj != null ? prevObj : currentActual;
        int deltaToConsume = Math.max(0, currentActual - prevActual);
        lastObservedFamilyActual.put(familyKey, currentActual);
        if (deltaToConsume <= 0) {
            return;
        }

        Iterator<PendingPurchase> it = pendingPurchases.iterator();
        while (it.hasNext() && deltaToConsume > 0) {
            PendingPurchase p = it.next();
            if (!p.familyKey.equals(familyKey)) continue;
            if (now >= p.expiresAtMs) {
                it.remove();
                continue;
            }
            int used = Math.min(p.remainingPending, deltaToConsume);
            p.remainingPending -= used;
            deltaToConsume -= used;
            if (p.remainingPending <= 0) {
                it.remove();
            }
        }
    }

    private static int getPendingCountForFamily(String familyKey) {
        int sum = 0;
        for (int i = 0; i < pendingPurchases.size(); i++) {
            PendingPurchase p = pendingPurchases.get(i);
            if (p != null && p.familyKey.equals(familyKey)) {
                sum += p.remainingPending;
            }
        }
        return sum;
    }

    private static boolean isBuildingBlock(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemBlock)) {
            return false;
        }
        Block block = ((ItemBlock) stack.getItem()).getBlock();
        if (block == null) return false;
        // Utility / trap blocks shouldn't be capped as building blocks
        return block != Blocks.tnt
                && block != Blocks.chest
                && block != Blocks.ender_chest
                && block != Blocks.trapped_chest
                && block != Blocks.ladder
                && block != Blocks.sponge
                && block != Blocks.web
                && block != Blocks.waterlily
                && block != Blocks.glass_pane
                && block != Blocks.stained_glass_pane
                && block != Blocks.barrier;
    }

    private static String resolveFamilyKey(ItemStack stack, boolean isBlock) {
        if (stack == null || stack.getItem() == null) return "none";
        if (isBlock && RTConfigTweaksConfig.fastBuyCountMode == 1) {
            return "all_building_blocks";
        }
        if (stack.getItem() instanceof ItemBlock) {
            Block b = ((ItemBlock) stack.getItem()).getBlock();
            if (b == Blocks.wool) return "family:wool";
            if (b == Blocks.stained_hardened_clay || b == Blocks.hardened_clay) return "family:clay";
            if (b == Blocks.stained_glass || b == Blocks.glass) return "family:glass";
            if (b == Blocks.planks) return "family:planks";
            if (b == Blocks.sandstone) return "family:sandstone";
        }
        return "item:" + Item.getIdFromItem(stack.getItem()) + ":" + stack.getMetadata();
    }

    private static int countMatchingInventoryItems(Minecraft mc, ItemStack targetStack, boolean isBlock) {
        String key = resolveFamilyKey(targetStack, isBlock);
        return countByFamilyKey(mc, key);
    }

    private static int countByFamilyKey(Minecraft mc, String familyKey) {
        if (mc == null || mc.thePlayer == null || mc.thePlayer.inventory == null) return 0;
        int total = 0;
        ItemStack[] main = mc.thePlayer.inventory.mainInventory;
        if (main != null) {
            for (int i = 0; i < main.length; i++) {
                ItemStack s = main[i];
                if (s != null && matchesFamilyKey(s, familyKey)) {
                    total += s.stackSize;
                }
            }
        }
        ItemStack cursor = mc.thePlayer.inventory.getItemStack();
        if (cursor != null && matchesFamilyKey(cursor, familyKey)) {
            total += cursor.stackSize;
        }
        return total;
    }

    private static boolean matchesFamilyKey(ItemStack stack, String familyKey) {
        if (stack == null || stack.getItem() == null || familyKey == null) return false;
        if ("all_building_blocks".equals(familyKey)) {
            return isBuildingBlock(stack);
        }
        if (stack.getItem() instanceof ItemBlock) {
            Block b = ((ItemBlock) stack.getItem()).getBlock();
            if ("family:wool".equals(familyKey)) return b == Blocks.wool;
            if ("family:clay".equals(familyKey)) return b == Blocks.stained_hardened_clay || b == Blocks.hardened_clay;
            if ("family:glass".equals(familyKey)) return b == Blocks.stained_glass || b == Blocks.glass;
            if ("family:planks".equals(familyKey)) return b == Blocks.planks;
            if ("family:sandstone".equals(familyKey)) return b == Blocks.sandstone;
        }
        String key = "item:" + Item.getIdFromItem(stack.getItem()) + ":" + stack.getMetadata();
        return familyKey.equals(key);
    }

    private static int resolvePurchaseYield(Minecraft mc, ItemStack stack, boolean isBuildingBlock) {
        if (stack == null) return 1;
        if (stack.stackSize > 1) {
            return stack.stackSize;
        }
        if (!isBuildingBlock) {
            return 1;
        }
        // Fallback: some custom Bedwars shop plugins set visual stackSize=1 and put quantity in display name or lore
        try {
            String displayName = stripFormatting(stack.getDisplayName()).toLowerCase(Locale.ENGLISH);
            int fromTitle = parseBundleCountLine(displayName);
            if (fromTitle > 1) {
                return fromTitle;
            }
            if (mc != null && mc.thePlayer != null) {
                List<String> lines = stack.getTooltip(mc.thePlayer, false);
                if (lines != null) {
                    for (int i = 1; i < lines.size(); i++) {
                        String line = stripFormatting(lines.get(i)).toLowerCase(Locale.ENGLISH);
                        if (containsAnyKeyword(line,
                                "iron", "gold", "diamond", "emerald", "bronze", "coin",
                                "cost", "price", "\u0436\u0435\u043b\u0435\u0437", "\u0437\u043e\u043b\u043e\u0442",
                                "\u0430\u043b\u043c\u0430\u0437", "\u0438\u0437\u0443\u043c\u0440\u0443\u0434",
                                "\u0431\u0440\u043e\u043d\u0437", "\u043c\u043e\u043d\u0435\u0442",
                                "\u0446\u0435\u043d\u0430", "\u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c")) {
                            continue;
                        }
                        int fromLine = parseBundleCountLine(line);
                        if (fromLine > 1) {
                            return fromLine;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return 1;
    }

    private static int parseBundleCountLine(String cleanLower) {
        if (cleanLower == null || cleanLower.isEmpty()) return 1;
        Matcher m = BUNDLE_COUNT_LABEL.matcher(cleanLower);
        if (m.find()) {
            int val = parseBoundedInt(m.group(1), 2, 64);
            if (val > 1) return val;
        }
        m = BUNDLE_COUNT_BEFORE_X.matcher(cleanLower);
        if (m.find()) {
            int val = parseBoundedInt(m.group(1), 2, 64);
            if (val > 1) return val;
        }
        m = BUNDLE_COUNT_AFTER_X.matcher(cleanLower);
        if (m.find()) {
            int val = parseBoundedInt(m.group(1), 2, 64);
            if (val > 1) return val;
        }
        m = BUNDLE_COUNT_PARENS.matcher(cleanLower);
        if (m.find()) {
            int val = parseBoundedInt(m.group(1), 2, 64);
            if (val > 1) return val;
        }
        return 1;
    }

    private static int parseBoundedInt(String raw, int min, int max) {
        try {
            int v = Integer.parseInt(raw);
            return (v >= min && v <= max) ? v : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    // ==================== MouseTweaks Logic ====================

    private static boolean canRunMouseTweaksInGui(GuiContainer gui) {
        if (gui == null || gui.inventorySlots == null) return false;
        if (!RTConfigTweaksConfig.mouseTweaksAllowPlayerInv) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && !hasOtherInventorySlots(mc, gui.inventorySlots)) {
                return false;
            }
        }
        if (gui instanceof GuiContainerCreative) {
            return ((GuiContainerCreative) gui).getSelectedTabIndex() == CreativeTabs.tabInventory.getTabIndex();
        }
        return true;
    }

    private static boolean isValidMouseTweaksSlot(Minecraft mc, GuiContainer gui, Slot slot) {
        if (slot == null || mc == null || mc.thePlayer == null) return false;
        if (!slot.canBeHovered() || !slot.canTakeStack(mc.thePlayer)) return false;
        if (slot instanceof SlotCrafting) return false;
        if (gui instanceof GuiContainerCreative && slot.inventory != mc.thePlayer.inventory) {
            return false;
        }
        return true;
    }

    private static void processDragSweep(Minecraft mc, GuiContainer gui, int mouseX, int mouseY, boolean isRmb) {
        Container container = gui.inventorySlots;
        if (lastDragMouseX < 0 || lastDragMouseY < 0) {
            handleSingleDragPoint(mc, gui, container, mouseX, mouseY);
            lastDragMouseX = mouseX;
            lastDragMouseY = mouseY;
            return;
        }

        int dx = mouseX - lastDragMouseX;
        int dy = mouseY - lastDragMouseY;
        double dist = Math.hypot(dx, dy);
        int steps = Math.max(1, (int) Math.ceil(dist / 6.0));
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / (float) steps;
            int sx = Math.round(lastDragMouseX + dx * t);
            int sy = Math.round(lastDragMouseY + dy * t);
            handleSingleDragPoint(mc, gui, container, sx, sy);
        }
        lastDragMouseX = mouseX;
        lastDragMouseY = mouseY;
    }

    private static void handleSingleDragPoint(Minecraft mc, GuiContainer gui, Container container, int x, int y) {
        Slot slot = getSlotAtPosition(gui, x, y);
        if (slot == null || visitedDragSlots.contains(slot.slotNumber)) {
            return;
        }
        if (!isValidMouseTweaksSlot(mc, gui, slot) || isShopSlotProtected(mc, gui, slot)) {
            return;
        }
        visitedDragSlots.add(slot.slotNumber);
        if (slot.getHasStack() && mc.thePlayer.inventory.getItemStack() == null) {
            quickMoveSlot(mc, container, slot);
        }
    }

    private static void massTransferMatching(Minecraft mc, GuiContainer gui, Container container, Slot sourceSlot) {
        ItemStack template = sourceSlot.getStack();
        if (template == null) return;
        ItemStack templateCopy = template.copy();

        boolean hasExternalSlots = hasOtherInventorySlots(mc, container);
        boolean sourceIsPlayer = (sourceSlot.inventory == mc.thePlayer.inventory);
        int sourceSlotIdx = sourceSlot.getSlotIndex();

        // Always move clicked slot first
        quickMoveSlot(mc, container, sourceSlot);

        List<Slot> slots = container.inventorySlots;
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            if (s == null || s == sourceSlot) continue;
            if (!isValidMouseTweaksSlot(mc, gui, s) || !s.getHasStack()) continue;
            if (isShopSlotProtected(mc, gui, s)) continue;

            if (hasExternalSlots) {
                // Keep transfer inside the same side (container vs player inventory)
                boolean sameSide = (s.inventory == mc.thePlayer.inventory) == sourceIsPlayer;
                if (!sameSide) continue;
            } else if (sourceIsPlayer && s.inventory == mc.thePlayer.inventory) {
                // Player self-inventory: split hotbar (0..8) vs main inventory (9..35)
                int idx = s.getSlotIndex();
                if (idx >= 36 || sourceSlotIdx >= 36) continue;
                boolean sourceHotbar = sourceSlotIdx < 9;
                boolean slotHotbar = idx < 9;
                if (sourceHotbar != slotHotbar) continue;
            } else if (s.inventory != sourceSlot.inventory) {
                continue;
            }

            if (areStacksEqualForTransfer(s.getStack(), templateCopy)) {
                quickMoveSlot(mc, container, s);
            }
        }
    }

    private static boolean handleWheelTransfer(Minecraft mc, GuiContainer gui, Container container, Slot hoveredSlot, boolean scrollUp) {
        int mode = RTConfigTweaksConfig.mouseTweaksWheelMode;
        if (mode == 0) {
            if (!hoveredSlot.getHasStack()) return false;
            quickMoveSlot(mc, container, hoveredSlot);
            return true;
        }

        boolean hasOther = hasOtherInventorySlots(mc, container);
        boolean hoveredIsPlayer = (hoveredSlot.inventory == mc.thePlayer.inventory);

        if (mode == 1) {
            // Directional Push / Pull (whole stack)
            if (hasOther) {
                if (hoveredIsPlayer && scrollUp) {
                    if (hoveredSlot.getHasStack()) {
                        quickMoveSlot(mc, container, hoveredSlot);
                        return true;
                    }
                } else if (!hoveredIsPlayer && !scrollUp) {
                    if (hoveredSlot.getHasStack()) {
                        quickMoveSlot(mc, container, hoveredSlot);
                        return true;
                    }
                } else {
                    // Pull a matching stack from the opposite inventory side
                    Slot pullSource = findMatchingOppositeSlot(mc, gui, container, hoveredSlot, !hoveredIsPlayer);
                    if (pullSource != null) {
                        quickMoveSlot(mc, container, pullSource);
                        return true;
                    }
                    if (hoveredSlot.getHasStack()) {
                        quickMoveSlot(mc, container, hoveredSlot);
                        return true;
                    }
                }
            } else if (hoveredSlot.getHasStack()) {
                quickMoveSlot(mc, container, hoveredSlot);
                return true;
            }
            return false;
        }

        // Mode 2: 1 Item per Scroll (MouseTweaks classic 1-item push/pull)
        if (hasOther) {
            if ((hoveredIsPlayer && scrollUp) || (!hoveredIsPlayer && !scrollUp)) {
                if (!hoveredSlot.getHasStack()) return false;
                return moveSingleItemToOtherSide(mc, gui, container, hoveredSlot, !hoveredIsPlayer);
            } else {
                // Pull 1 item from opposite side into hoveredSlot's side
                Slot source = findMatchingOppositeSlot(mc, gui, container, hoveredSlot, !hoveredIsPlayer);
                if (source != null) {
                    if (hoveredSlot.getHasStack()) {
                        ItemStack hs = hoveredSlot.getStack();
                        if (areStacksEqualForTransfer(hs, source.getStack()) && hs.stackSize < hs.getMaxStackSize()
                                && hoveredSlot.isItemValid(source.getStack())) {
                            sendSingleItemTransfer(mc, container, source, hoveredSlot);
                            return true;
                        }
                    } else if (hoveredSlot.isItemValid(source.getStack())) {
                        sendSingleItemTransfer(mc, container, source, hoveredSlot);
                        return true;
                    }
                    return moveSingleItemToOtherSide(mc, gui, container, source, hoveredIsPlayer);
                }
            }
        } else if (hoveredSlot.getHasStack()) {
            // Self-inventory fallback: quick-move 1 item between hotbar and main inventory
            boolean targetHotbar = hoveredSlot.getSlotIndex() >= 9;
            Slot dest = findDestinationSlotInPlayerInv(mc, container, hoveredSlot.getStack(), targetHotbar);
            if (dest != null) {
                sendSingleItemTransfer(mc, container, hoveredSlot, dest);
                return true;
            }
        }
        return false;
    }

    private static boolean moveSingleItemToOtherSide(Minecraft mc, GuiContainer gui, Container container, Slot sourceSlot, boolean destIsPlayer) {
        ItemStack srcStack = sourceSlot.getStack();
        if (srcStack == null) return false;
        Slot destSlot = findDestinationSlot(mc, gui, container, srcStack, destIsPlayer);
        if (destSlot == null) return false;
        sendSingleItemTransfer(mc, container, sourceSlot, destSlot);
        return true;
    }

    private static void sendSingleItemTransfer(Minecraft mc, Container container, Slot sourceSlot, Slot destSlot) {
        ItemStack src = sourceSlot.getStack();
        if (src == null) return;
        int windowId = container.windowId;
        // LMB picks up whole source stack
        mc.playerController.windowClick(windowId, sourceSlot.slotNumber, 0, 0, mc.thePlayer);
        // RMB places exact 1 item into destSlot
        mc.playerController.windowClick(windowId, destSlot.slotNumber, 1, 0, mc.thePlayer);
        // If anything remains on cursor, LMB puts it right back into sourceSlot
        if (mc.thePlayer.inventory.getItemStack() != null) {
            mc.playerController.windowClick(windowId, sourceSlot.slotNumber, 0, 0, mc.thePlayer);
        }
    }

    private static Slot findMatchingOppositeSlot(Minecraft mc, GuiContainer gui, Container container, Slot hoveredSlot, boolean searchPlayerSide) {
        ItemStack hoveredStack = hoveredSlot.getStack();
        List<Slot> slots = container.inventorySlots;
        Slot firstNonEmpty = null;
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            if (s == null || !isValidMouseTweaksSlot(mc, gui, s) || !s.getHasStack()) continue;
            if ((s.inventory == mc.thePlayer.inventory) != searchPlayerSide) continue;
            if (s.inventory == mc.thePlayer.inventory && s.getSlotIndex() >= 36) continue;
            if (hoveredStack != null && areStacksEqualForTransfer(s.getStack(), hoveredStack)) {
                return s;
            }
            if (firstNonEmpty == null) {
                firstNonEmpty = s;
            }
        }
        return hoveredStack == null ? firstNonEmpty : null;
    }

    private static Slot findDestinationSlot(Minecraft mc, GuiContainer gui, Container container, ItemStack stack, boolean destIsPlayer) {
        List<Slot> slots = container.inventorySlots;
        // Pass 1: partially filled matching slot
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            if (s == null || !s.canBeHovered()) continue;
            if ((s.inventory == mc.thePlayer.inventory) != destIsPlayer) continue;
            if (destIsPlayer && s.getSlotIndex() >= 36) continue;
            if (!s.isItemValid(stack) || !s.getHasStack()) continue;
            ItemStack existing = s.getStack();
            if (areStacksEqualForTransfer(existing, stack) && existing.stackSize < Math.min(s.getSlotStackLimit(), existing.getMaxStackSize())) {
                return s;
            }
        }
        // Pass 2: empty valid slot
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            if (s == null || !s.canBeHovered()) continue;
            if ((s.inventory == mc.thePlayer.inventory) != destIsPlayer) continue;
            if (destIsPlayer && s.getSlotIndex() >= 36) continue;
            if (!s.getHasStack() && s.isItemValid(stack)) {
                return s;
            }
        }
        return null;
    }

    private static Slot findDestinationSlotInPlayerInv(Minecraft mc, Container container, ItemStack stack, boolean wantHotbar) {
        List<Slot> slots = container.inventorySlots;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < slots.size(); i++) {
                Slot s = slots.get(i);
                if (s == null || s.inventory != mc.thePlayer.inventory) continue;
                int idx = s.getSlotIndex();
                if (idx < 0 || idx >= 36) continue;
                if ((idx < 9) != wantHotbar) continue;
                if (!s.isItemValid(stack)) continue;
                if (pass == 0 && s.getHasStack()) {
                    ItemStack ex = s.getStack();
                    if (areStacksEqualForTransfer(ex, stack) && ex.stackSize < ex.getMaxStackSize()) {
                        return s;
                    }
                } else if (pass == 1 && !s.getHasStack()) {
                    return s;
                }
            }
        }
        return null;
    }

    private static boolean hasOtherInventorySlots(Minecraft mc, Container container) {
        if (mc == null || mc.thePlayer == null || container == null) return false;
        List<Slot> slots = container.inventorySlots;
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            if (s != null && s.inventory != mc.thePlayer.inventory && !(s instanceof SlotCrafting)) {
                return true;
            }
        }
        return false;
    }

    private static void quickMoveSlot(Minecraft mc, Container container, Slot slot) {
        mc.playerController.windowClick(container.windowId, slot.slotNumber, 0, 1, mc.thePlayer);
    }

    private static boolean areStacksEqualForTransfer(ItemStack a, ItemStack b) {
        if (a == null || b == null) return false;
        if (a.getItem() != b.getItem()) return false;
        if (a.getMetadata() != b.getMetadata()) return false;
        return !RTConfigTweaksConfig.mouseTweaksMatchNbt || ItemStack.areItemStackTagsEqual(a, b);
    }

    // ==================== Helpers ====================

    private static Slot getSlotAtPosition(GuiContainer gui, int mouseX, int mouseY) {
        if (!(gui instanceof IRtGuiContainerAccess) || gui.inventorySlots == null) {
            return null;
        }
        IRtGuiContainerAccess acc = (IRtGuiContainerAccess) gui;
        int guiLeft = acc.rtconfig$getGuiLeft();
        int guiTop = acc.rtconfig$getGuiTop();
        List<Slot> slots = gui.inventorySlots.inventorySlots;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot == null || !slot.canBeHovered()) continue;
            int relX = mouseX - guiLeft;
            int relY = mouseY - guiTop;
            if (relX >= slot.xDisplayPosition - 1 && relX < slot.xDisplayPosition + 17
                    && relY >= slot.yDisplayPosition - 1 && relY < slot.yDisplayPosition + 17) {
                return slot;
            }
        }
        return null;
    }

    private static boolean containsAnyKeyword(String text, String... keywords) {
        if (text == null || text.isEmpty()) return false;
        for (int i = 0; i < keywords.length; i++) {
            if (text.contains(keywords[i])) {
                return true;
            }
        }
        return false;
    }

    private static String stripFormatting(String s) {
        if (s == null) return "";
        String clean = EnumChatFormatting.getTextWithoutFormattingCodes(s);
        return clean != null ? clean.trim() : "";
    }

    private static void resetWindowState(int newWindowId) {
        activeWindowId = newWindowId;
        pendingPurchases.clear();
        lastObservedFamilyActual.clear();
        lastFastBuyAttemptMs = 0L;
        lastFastBuySlot = -1;
        fastBuyCapReachedFeedback = false;
        continuousHoldActive = false;
        continuousSingleClickOnly = false;
        keyboardBindWasDown = false;
        lastOverlayLabel = "";
        lastOverlayCapped = false;
        clearChargeState();
        clearBatchState();
        clearDragState();
    }

    private static void clearDragState() {
        lmbDragging = false;
        rmbDragging = false;
        lastDragMouseX = -1;
        lastDragMouseY = -1;
        visitedDragSlots.clear();
    }

    public static void resetAllState() {
        resetWindowState(-1);
    }

    private static void restoreMinecraftGuiState() {
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.enableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
