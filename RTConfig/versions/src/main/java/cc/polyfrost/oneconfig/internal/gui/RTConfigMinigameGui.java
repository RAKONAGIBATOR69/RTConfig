package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.internal.RTConfigMinigameManager;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * In-game RTConfig Arcade Mini-Game GUI designed for Bedwars pre-game waiting or free play.
 * Includes 3 smooth 60fps games rendered with NanoVG:
 *  0 = Bedwars Snake (WASD / Arrows, Gold Apple +3 bonus)
 *  1 = Block Dash (Flappy-style Space / LMB gap runner)
 *  2 = Aim Reflex (30s target warmup with combo & accuracy tracking)
 */
public class RTConfigMinigameGui extends GuiScreen {
    private static final int PANEL_W = 560;
    private static final int PANEL_H = 412;

    private static final float ARENA_X = 20f;
    private static final float ARENA_Y = 86f;
    private static final float ARENA_W = 520f;
    private static final float ARENA_H = 276f;

    // Snake grid constants (26 x 14 cells -> 20px each inside 520x280, centered in 520x276)
    private static final int SNAKE_COLS = 26;
    private static final int SNAKE_ROWS = 13;
    private static final float SNAKE_CELL = 20f;

    private final GuiScreen parentScreen;
    private final Random rng = new Random();

    private int activeGame = RTConfigTweaksConfig.minigameDefaultGame; // 0=Snake, 1=Dash, 2=Aim
    private long lastFrameMs = System.currentTimeMillis();

    // ---- Game 0: Snake ----
    private final List<int[]> snakeBody = new ArrayList<>();
    private final ArrayDeque<Integer> snakeDirQueue = new ArrayDeque<>();
    private int snakeDir = 1; // 0=Up, 1=Right, 2=Down, 3=Left
    private int foodX = 16, foodY = 6;
    private boolean foodGold = false;
    private int applesEaten = 0;
    private int snakeScore = 0;
    private float snakeMoveAccum = 0f;
    private boolean snakeGameOver = false;
    private boolean snakePaused = false;
    private boolean snakeRecorded = false;

    // ---- Game 1: Block Dash ----
    private static final class DashPipe {
        float x;
        float gapY;
        float gapH;
        boolean passed;

        DashPipe(float x, float gapY, float gapH) {
            this.x = x;
            this.gapY = gapY;
            this.gapH = gapH;
        }
    }

    private final List<DashPipe> dashPipes = new ArrayList<>();
    private float dashBirdY = ARENA_H * 0.5f;
    private float dashBirdVel = 0f;
    private int dashScore = 0;
    private boolean dashStarted = false;
    private boolean dashGameOver = false;
    private boolean dashRecorded = false;
    private float dashSpawnTimer = 0f;

    // ---- Game 2: Aim Reflex ----
    private float targetX = ARENA_W * 0.5f;
    private float targetY = ARENA_H * 0.5f;
    private float targetMaxR = 24f;
    private float targetTimer = 0f;
    private float aimTimeLeft = 30.0f;
    private int aimScore = 0;
    private int aimCombo = 0;
    private int aimHits = 0;
    private int aimClicks = 0;
    private boolean aimActive = false;
    private boolean aimFinished = false;
    private boolean aimRecorded = false;

    public RTConfigMinigameGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        if (activeGame < 0 || activeGame > 2) activeGame = 0;
        resetSnake();
        resetDash();
        resetAim(false);
    }

    @Override
    public void initGui() {
        lastFrameMs = System.currentTimeMillis();
    }

    private float uiScale() {
        return RTConfigStudioWidgets.computeStudioScale(this.width, this.height, PANEL_W, PANEL_H, 20f);
    }

    private int localX(int rawX) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawX, RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, s), s);
    }

    private int localY(int rawY) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawY, RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, s), s);
    }

    // ==================== Game Reset & Logic ====================
    private void resetSnake() {
        snakeBody.clear();
        snakeBody.add(new int[]{8, 6});
        snakeBody.add(new int[]{7, 6});
        snakeBody.add(new int[]{6, 6});
        snakeDirQueue.clear();
        snakeDir = 1;
        snakeScore = 0;
        applesEaten = 0;
        snakeMoveAccum = 0f;
        snakeGameOver = false;
        snakePaused = false;
        snakeRecorded = false;
        spawnSnakeFood();
    }

    private void spawnSnakeFood() {
        for (int tries = 0; tries < 200; tries++) {
            int x = rng.nextInt(SNAKE_COLS);
            int y = rng.nextInt(SNAKE_ROWS);
            boolean onSnake = false;
            for (int[] seg : snakeBody) {
                if (seg[0] == x && seg[1] == y) {
                    onSnake = true;
                    break;
                }
            }
            if (!onSnake) {
                foodX = x;
                foodY = y;
                foodGold = (applesEaten > 0 && applesEaten % 5 == 0);
                return;
            }
        }
        foodX = 0;
        foodY = 0;
    }

    private void stepSnake(float dt) {
        if (snakeGameOver || snakePaused) return;
        float stepInterval = Math.max(0.062f, 0.135f - snakeScore * 0.0018f);
        snakeMoveAccum += dt;
        while (snakeMoveAccum >= stepInterval) {
            snakeMoveAccum -= stepInterval;
            if (!snakeDirQueue.isEmpty()) {
                snakeDir = snakeDirQueue.pollFirst();
            }
            int[] head = snakeBody.get(0);
            int nx = head[0];
            int ny = head[1];
            if (snakeDir == 0) ny--;
            else if (snakeDir == 1) nx++;
            else if (snakeDir == 2) ny++;
            else nx--;

            if (RTConfigTweaksConfig.minigameSnakeWrapWalls) {
                if (nx < 0) nx = SNAKE_COLS - 1;
                else if (nx >= SNAKE_COLS) nx = 0;
                if (ny < 0) ny = SNAKE_ROWS - 1;
                else if (ny >= SNAKE_ROWS) ny = 0;
            } else {
                if (nx < 0 || nx >= SNAKE_COLS || ny < 0 || ny >= SNAKE_ROWS) {
                    endSnake();
                    return;
                }
            }

            boolean ate = (nx == foodX && ny == foodY);
            int limit = ate ? snakeBody.size() : snakeBody.size() - 1;
            for (int i = 0; i < limit; i++) {
                int[] seg = snakeBody.get(i);
                if (seg[0] == nx && seg[1] == ny) {
                    endSnake();
                    return;
                }
            }

            snakeBody.add(0, new int[]{nx, ny});
            if (ate) {
                applesEaten++;
                snakeScore += foodGold ? 3 : 1;
                spawnSnakeFood();
            } else {
                snakeBody.remove(snakeBody.size() - 1);
            }
        }
    }

    private void endSnake() {
        snakeGameOver = true;
        if (!snakeRecorded) {
            snakeRecorded = true;
            RTConfigMinigameManager.INSTANCE.recordGameScore(0, snakeScore);
        }
    }

    private void resetDash() {
        dashPipes.clear();
        dashBirdY = ARENA_H * 0.48f;
        dashBirdVel = 0f;
        dashScore = 0;
        dashStarted = false;
        dashGameOver = false;
        dashRecorded = false;
        dashSpawnTimer = 0.6f;
    }

    private void flapDash() {
        if (dashGameOver) {
            resetDash();
            dashStarted = true;
            dashBirdVel = -240f;
            return;
        }
        if (!dashStarted) {
            dashStarted = true;
        }
        dashBirdVel = -240f;
    }

    private void stepDash(float dt) {
        if (!dashStarted || dashGameOver) return;
        dashBirdVel += 640f * dt;
        dashBirdY += dashBirdVel * dt;

        float birdX = 110f;
        float birdR = 10f;
        if (dashBirdY - birdR < 0f || dashBirdY + birdR > ARENA_H) {
            endDash();
            return;
        }

        float speed = 155f + Math.min(95f, dashScore * 2.5f);
        dashSpawnTimer += dt;
        float spawnInterval = Math.max(1.05f, 1.55f - dashScore * 0.012f);
        if (dashSpawnTimer >= spawnInterval) {
            dashSpawnTimer = 0f;
            float gapH = Math.max(76f, 102f - dashScore * 0.6f);
            float minCenter = gapH * 0.5f + 22f;
            float maxCenter = ARENA_H - gapH * 0.5f - 22f;
            float gapY = minCenter + rng.nextFloat() * Math.max(10f, maxCenter - minCenter);
            dashPipes.add(new DashPipe(ARENA_W + 24f, gapY, gapH));
        }

        float pipeW = 36f;
        for (int i = dashPipes.size() - 1; i >= 0; i--) {
            DashPipe p = dashPipes.get(i);
            p.x -= speed * dt;
            if (!p.passed && p.x + pipeW * 0.5f < birdX) {
                p.passed = true;
                dashScore++;
            }
            if (birdX + birdR > p.x && birdX - birdR < p.x + pipeW) {
                float gapTop = p.gapY - p.gapH * 0.5f;
                float gapBot = p.gapY + p.gapH * 0.5f;
                if (dashBirdY - birdR < gapTop || dashBirdY + birdR > gapBot) {
                    endDash();
                    return;
                }
            }
            if (p.x + pipeW < -20f) {
                dashPipes.remove(i);
            }
        }
    }

    private void endDash() {
        dashGameOver = true;
        if (!dashRecorded) {
            dashRecorded = true;
            RTConfigMinigameManager.INSTANCE.recordGameScore(1, dashScore);
        }
    }

    private void resetAim(boolean startNow) {
        aimScore = 0;
        aimCombo = 0;
        aimHits = 0;
        aimClicks = 0;
        aimTimeLeft = 30.0f;
        aimActive = startNow;
        aimFinished = false;
        aimRecorded = false;
        spawnAimTarget();
    }

    private void spawnAimTarget() {
        float margin = 36f;
        targetX = margin + rng.nextFloat() * (ARENA_W - margin * 2f);
        targetY = margin + rng.nextFloat() * (ARENA_H - margin * 2f);
        targetMaxR = 23f;
        targetTimer = 0f;
    }

    private void stepAim(float dt) {
        if (!aimActive || aimFinished) return;
        aimTimeLeft -= dt;
        targetTimer += dt;
        if (targetTimer >= 1.75f) {
            aimCombo = 0;
            spawnAimTarget();
        }
        if (aimTimeLeft <= 0f) {
            aimTimeLeft = 0f;
            aimActive = false;
            aimFinished = true;
            if (!aimRecorded) {
                aimRecorded = true;
                RTConfigMinigameManager.INSTANCE.recordGameScore(2, aimScore);
            }
        }
    }

    private float getCurrentAimRadius() {
        float life = Math.min(1f, targetTimer / 1.75f);
        return targetMaxR * (1.0f - 0.52f * life);
    }

    // ==================== Input ====================
    @Override
    protected void mouseClicked(int rawX, int rawY, int mouseButton) throws IOException {
        super.mouseClicked(rawX, rawY, mouseButton);
        if (mouseButton != 0) return;

        int mx = localX(rawX);
        int my = localY(rawY);

        // Close button
        if (inBox(mx, my, PANEL_W - 92, 14, 72, 22)) {
            mc.displayGuiScreen(parentScreen);
            return;
        }

        // Game tabs (y = 50)
        if (inBox(mx, my, 20, 50, 128, 24)) {
            activeGame = 0;
            RTConfigTweaksConfig.minigameDefaultGame = 0;
            RTConfigTweaksConfig.getInstance().save();
            return;
        }
        if (inBox(mx, my, 154, 50, 128, 24)) {
            activeGame = 1;
            RTConfigTweaksConfig.minigameDefaultGame = 1;
            RTConfigTweaksConfig.getInstance().save();
            return;
        }
        if (inBox(mx, my, 288, 50, 128, 24)) {
            activeGame = 2;
            RTConfigTweaksConfig.minigameDefaultGame = 2;
            RTConfigTweaksConfig.getInstance().save();
            return;
        }

        // Bottom controls (y = PANEL_H - 36)
        int btnY = PANEL_H - 36;
        if (inBox(mx, my, 20, btnY, 110, 22)) {
            restartCurrentGame();
            return;
        }
        if (activeGame == 0 && inBox(mx, my, 138, btnY, 156, 22)) {
            RTConfigTweaksConfig.minigameSnakeWrapWalls = !RTConfigTweaksConfig.minigameSnakeWrapWalls;
            RTConfigTweaksConfig.getInstance().save();
            return;
        }
        if (inBox(mx, my, PANEL_W - 122, btnY, 102, 22)) {
            mc.displayGuiScreen(null);
            return;
        }

        // Arena click handling
        if (inBox(mx, my, ARENA_X, ARENA_Y, ARENA_W, ARENA_H)) {
            float ax = mx - ARENA_X;
            float ay = my - ARENA_Y;
            if (activeGame == 1) {
                flapDash();
            } else if (activeGame == 2) {
                if (!aimActive) {
                    resetAim(true);
                    return;
                }
                aimClicks++;
                float r = getCurrentAimRadius() + 3f;
                float dx = ax - targetX;
                float dy = ay - targetY;
                if (dx * dx + dy * dy <= r * r) {
                    aimHits++;
                    aimCombo++;
                    int mult = Math.min(5, 1 + aimCombo / 4);
                    aimScore += 10 * mult;
                    spawnAimTarget();
                } else {
                    aimCombo = 0;
                }
            }
        }
    }

    private void restartCurrentGame() {
        if (activeGame == 0) resetSnake();
        else if (activeGame == 1) resetDash();
        else resetAim(true);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parentScreen);
            return;
        }
        if (activeGame == 0) {
            int wanted = -1;
            if (keyCode == Keyboard.KEY_W || keyCode == Keyboard.KEY_UP) wanted = 0;
            else if (keyCode == Keyboard.KEY_D || keyCode == Keyboard.KEY_RIGHT) wanted = 1;
            else if (keyCode == Keyboard.KEY_S || keyCode == Keyboard.KEY_DOWN) wanted = 2;
            else if (keyCode == Keyboard.KEY_A || keyCode == Keyboard.KEY_LEFT) wanted = 3;
            else if (keyCode == Keyboard.KEY_P) {
                snakePaused = !snakePaused;
                return;
            } else if ((keyCode == Keyboard.KEY_R || keyCode == Keyboard.KEY_SPACE) && snakeGameOver) {
                resetSnake();
                return;
            }
            if (wanted >= 0 && !snakeGameOver) {
                int lastPlanned = snakeDirQueue.isEmpty() ? snakeDir : snakeDirQueue.peekLast();
                if (wanted != lastPlanned && Math.abs(wanted - lastPlanned) != 2 && snakeDirQueue.size() < 2) {
                    snakeDirQueue.addLast(wanted);
                }
            }
        } else if (activeGame == 1) {
            if (keyCode == Keyboard.KEY_SPACE || keyCode == Keyboard.KEY_W || keyCode == Keyboard.KEY_UP) {
                flapDash();
            } else if (keyCode == Keyboard.KEY_R) {
                resetDash();
            }
        } else if (activeGame == 2) {
            if (keyCode == Keyboard.KEY_R || keyCode == Keyboard.KEY_SPACE) {
                resetAim(true);
            }
        }
    }

    // ==================== Rendering ====================
    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        long now = System.currentTimeMillis();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;

        if (activeGame == 0) stepSnake(dt);
        else if (activeGame == 1) stepDash(dt);
        else stepAim(dt);

        final boolean ru = RTConfigI18n.isRussian();
        final float scale = uiScale();
        final float txOrigin = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float tyOrigin = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, txOrigin, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, tyOrigin, scale);

        final RTConfigMinigameManager.MinigameStats stats = RTConfigMinigameManager.INSTANCE.getStats();
        final boolean inLobby = RTConfigMinigameManager.INSTANCE.isInBedwarsWaitingLobby();
        final String lobbyHint = RTConfigMinigameManager.INSTANCE.getLobbyStatusHint();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x98060508);
            nvg.translate(vg, txOrigin, tyOrigin);
            nvg.scale(vg, scale, scale);

            nvg.drawRoundedRect(vg, 0, 0, PANEL_W, PANEL_H, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 244), 14f);
            nvg.drawHollowRoundRect(vg, 0.5f, 0.5f, PANEL_W - 1f, PANEL_H - 1f, RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 150), 14f, 1f);

            // Header
            int accent = RTConfigTheme.accent();
            nvg.drawSvg(vg, SVGs.BOX, 18f, 17f, 16f, 16f, accent);
            nvg.drawText(vg, ru ? "RTConfig Аркада" : "RTConfig Arcade", 40f, 25f, RTConfigTheme.text100(), 13.5f, Fonts.SEMIBOLD);

            // Lobby badge
            String badgeText = inLobby
                    ? (ru ? ("BEDWARS ОЖИДАНИЕ" + (lobbyHint.isEmpty() ? "" : " • " + lobbyHint)) : ("BEDWARS WAITING" + (lobbyHint.isEmpty() ? "" : " • " + lobbyHint)))
                    : (ru ? "СВОБОДНАЯ ИГРА" : "FREE PLAY");
            int badgeCol = inLobby ? 0xFFF5A623 : RTConfigTheme.text60();
            float badgeW = nvg.getTextWidth(vg, badgeText, 8.8f, Fonts.SEMIBOLD) + 18f;
            float badgeX = PANEL_W - 102f - badgeW;
            nvg.drawRoundedRect(vg, badgeX, 15f, badgeW, 20f, RTConfigTheme.withAlpha(badgeCol, 28), 6f);
            nvg.drawHollowRoundRect(vg, badgeX, 15f, badgeW, 20f, RTConfigTheme.withAlpha(badgeCol, 135), 6f, 0.8f);
            nvg.drawCenteredText(vg, badgeText, badgeX + badgeW * 0.5f, 25.5f, badgeCol, 8.8f, Fonts.SEMIBOLD);

            boolean closeTopHov = inBox(mx, my, PANEL_W - 92, 14, 72, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 92, 14, 72, 22, 6f,
                    ru ? "Закрыть" : "Close", 10f, Fonts.SEMIBOLD, true, closeTopHov,
                    RTConfigStudioWidgets.smoothHover("mg_close_top", closeTopHov), false, false);

            // Game tabs & live score readout
            String[] tabLabels = ru
                    ? new String[]{"Змейка", "Прыжок (Dash)", "Аим-тренажёр"}
                    : new String[]{"Snake", "Block Dash", "Aim Reflex"};
            float[] tabX = new float[]{20f, 154f, 288f};
            for (int i = 0; i < 3; i++) {
                boolean hov = inBox(mx, my, tabX[i], 50, 128, 24);
                RTConfigStudioWidgets.drawStudioButton(vg, tabX[i], 50, 128, 24, 6f, tabLabels[i], 10f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("mg_tab_" + i, hov), activeGame == i, false);
            }

            int curScore = activeGame == 0 ? snakeScore : (activeGame == 1 ? dashScore : aimScore);
            int bestScore = activeGame == 0 ? Math.max(stats.bestSnake, snakeScore)
                    : (activeGame == 1 ? Math.max(stats.bestDash, dashScore) : Math.max(stats.bestAim, aimScore));
            String scoreStr = (ru ? "Счёт: " : "Score: ") + curScore + "   •   " + (ru ? "Рекорд: " : "Best: ") + bestScore;
            nvg.drawText(vg, scoreStr, 428f, 62.5f, RTConfigTheme.text85(), 10f, Fonts.SEMIBOLD);

            // Arena background
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 210), 10f);
            nvg.drawHollowRoundRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 140), 10f, 1f);

            if (activeGame == 0) {
                drawSnakeArena(nvg, vg, ru, accent);
            } else if (activeGame == 1) {
                drawDashArena(nvg, vg, ru, accent);
            } else {
                drawAimArena(nvg, vg, ru, accent);
            }

            // Bottom bar
            int btnY = PANEL_H - 36;
            boolean restartHov = inBox(mx, my, 20, btnY, 110, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, 20, btnY, 110, 22, 6f, ru ? "Заново (R)" : "Restart (R)", 10f, Fonts.SEMIBOLD,
                    true, restartHov, RTConfigStudioWidgets.smoothHover("mg_rst", restartHov), false, false);

            if (activeGame == 0) {
                boolean wrapHov = inBox(mx, my, 138, btnY, 156, 22);
                String wrapTxt = (ru ? "Сквозь стены: " : "Wrap Walls: ") + (RTConfigTweaksConfig.minigameSnakeWrapWalls ? (ru ? "ВКЛ" : "ON") : (ru ? "ВЫКЛ" : "OFF"));
                RTConfigStudioWidgets.drawStudioButton(vg, 138, btnY, 156, 22, 6f, wrapTxt, 9.5f, Fonts.SEMIBOLD,
                        true, wrapHov, RTConfigStudioWidgets.smoothHover("mg_wrap", wrapHov), RTConfigTweaksConfig.minigameSnakeWrapWalls, false);
            } else if (activeGame == 1) {
                nvg.drawText(vg, ru ? "Пробел / ЛКМ — прыжок" : "Space / LMB to Jump", 142f, btnY + 11.5f, RTConfigTheme.text60(), 9.5f, Fonts.MEDIUM);
            } else {
                int accPct = aimClicks > 0 ? Math.round((aimHits * 100f) / aimClicks) : 100;
                String aimInfo = String.format(java.util.Locale.US, "%s %.1fs  •  %s %d%%  •  x%d",
                        ru ? "Время:" : "Time:", aimTimeLeft,
                        ru ? "Точность:" : "Acc:", accPct,
                        Math.min(5, 1 + aimCombo / 4));
                nvg.drawText(vg, aimInfo, 142f, btnY + 11.5f, RTConfigTheme.text85(), 9.5f, Fonts.SEMIBOLD);
            }

            boolean retHov = inBox(mx, my, PANEL_W - 122, btnY, 102, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 122, btnY, 102, 22, 6f, ru ? "В игру" : "Return", 10f, Fonts.SEMIBOLD,
                    true, retHov, RTConfigStudioWidgets.smoothHover("mg_ret", retHov), true, false);
        });
    }

    private void drawSnakeArena(NanoVGHelper nvg, long vg, boolean ru, int accent) {
        float offX = ARENA_X;
        float offY = ARENA_Y + (ARENA_H - SNAKE_ROWS * SNAKE_CELL) * 0.5f;

        // Subtle grid
        for (int gx = 1; gx < SNAKE_COLS; gx++) {
            float x = offX + gx * SNAKE_CELL;
            nvg.drawLine(vg, x, offY, x, offY + SNAKE_ROWS * SNAKE_CELL, 0.7f, 0x10FFFFFF);
        }
        for (int gy = 1; gy < SNAKE_ROWS; gy++) {
            float y = offY + gy * SNAKE_CELL;
            nvg.drawLine(vg, offX, y, offX + SNAKE_COLS * SNAKE_CELL, y, 0.7f, 0x10FFFFFF);
        }

        // Apple / Golden Apple
        float fx = offX + foodX * SNAKE_CELL + SNAKE_CELL * 0.5f;
        float fy = offY + foodY * SNAKE_CELL + SNAKE_CELL * 0.5f;
        int foodCol = foodGold ? 0xFFFFC838 : 0xFFE84855;
        nvg.drawCircle(vg, fx, fy, 8.5f, RTConfigTheme.withAlpha(foodCol, 65));
        nvg.drawCircle(vg, fx, fy, 6.2f, foodCol);

        // Snake segments
        for (int i = snakeBody.size() - 1; i >= 0; i--) {
            int[] seg = snakeBody.get(i);
            float sx = offX + seg[0] * SNAKE_CELL + 2f;
            float sy = offY + seg[1] * SNAKE_CELL + 2f;
            float sz = SNAKE_CELL - 4f;
            int segCol = (i == 0) ? accent : RTConfigTheme.withAlpha(accent, Math.max(95, 225 - i * 4));
            nvg.drawRoundedRect(vg, sx, sy, sz, sz, segCol, i == 0 ? 5.5f : 4f);
        }

        if (snakeGameOver) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0xB809090D, 10f);
            nvg.drawCenteredText(vg, ru ? "ИГРА ОКОНЧЕНА" : "GAME OVER", ARENA_X + ARENA_W * 0.5f, ARENA_Y + 116f, 0xFFFF5A68, 16f, Fonts.SEMIBOLD);
            nvg.drawCenteredText(vg, (ru ? "Счёт: " : "Score: ") + snakeScore + "  •  " + (ru ? "Нажмите R или Пробел" : "Press R or Space"),
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 144f, RTConfigTheme.text85(), 11f, Fonts.MEDIUM);
        }
    }

    private void drawDashArena(NanoVGHelper nvg, long vg, boolean ru, int accent) {
        float birdX = ARENA_X + 110f;
        float birdY = ARENA_Y + dashBirdY;

        for (DashPipe p : dashPipes) {
            float px = ARENA_X + p.x;
            float gapTop = p.gapY - p.gapH * 0.5f;
            float gapBot = p.gapY + p.gapH * 0.5f;
            if (px + 36f < ARENA_X || px > ARENA_X + ARENA_W) continue;
            float clampedX = Math.max(ARENA_X + 2f, px);
            float clampedR = Math.min(ARENA_X + ARENA_W - 2f, px + 36f);
            float drawW = clampedR - clampedX;
            if (drawW <= 1f) continue;

            if (gapTop > 2f) {
                nvg.drawRoundedRect(vg, clampedX, ARENA_Y + 2f, drawW, gapTop - 2f, RTConfigTheme.withAlpha(accent, 185), 4f);
            }
            float botH = ARENA_H - gapBot - 2f;
            if (botH > 2f) {
                nvg.drawRoundedRect(vg, clampedX, ARENA_Y + gapBot, drawW, botH, RTConfigTheme.withAlpha(accent, 185), 4f);
            }
        }

        // Player block
        nvg.drawRoundedRect(vg, birdX - 10f, birdY - 10f, 20f, 20f, 0xFFFFFFFF, 5f);
        nvg.drawHollowRoundRect(vg, birdX - 10f, birdY - 10f, 20f, 20f, accent, 5f, 1.8f);

        if (!dashStarted) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0x7008090D, 10f);
            nvg.drawCenteredText(vg, ru ? "Нажмите ПРОБЕЛ или ЛКМ для старта" : "Press SPACE or Click to Start",
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + ARENA_H * 0.5f, RTConfigTheme.text100(), 13f, Fonts.SEMIBOLD);
        } else if (dashGameOver) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0xB809090D, 10f);
            nvg.drawCenteredText(vg, ru ? "СТОЛКНОВЕНИЕ!" : "CRASHED!", ARENA_X + ARENA_W * 0.5f, ARENA_Y + 116f, 0xFFFF5A68, 16f, Fonts.SEMIBOLD);
            nvg.drawCenteredText(vg, (ru ? "Пройдено: " : "Cleared: ") + dashScore + "  •  " + (ru ? "Клик / Пробел" : "Click / Space to retry"),
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 144f, RTConfigTheme.text85(), 11f, Fonts.MEDIUM);
        }
    }

    private void drawAimArena(NanoVGHelper nvg, long vg, boolean ru, int accent) {
        if (aimActive) {
            float r = getCurrentAimRadius();
            float tx = ARENA_X + targetX;
            float ty = ARENA_Y + targetY;
            nvg.drawCircle(vg, tx, ty, r + 4f, RTConfigTheme.withAlpha(accent, 55));
            nvg.drawCircle(vg, tx, ty, r, accent);
            nvg.drawCircle(vg, tx, ty, Math.max(4f, r * 0.45f), 0xFFFFFFFF);
        } else if (aimFinished) {
            int accPct = aimClicks > 0 ? Math.round((aimHits * 100f) / aimClicks) : 100;
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0xB809090D, 10f);
            nvg.drawCenteredText(vg, ru ? "РАУНД ЗАВЕРШЁН" : "ROUND COMPLETE", ARENA_X + ARENA_W * 0.5f, ARENA_Y + 112f, accent, 15.5f, Fonts.SEMIBOLD);
            nvg.drawCenteredText(vg, (ru ? "Очки: " : "Score: ") + aimScore + "  •  " + (ru ? "Точность: " : "Accuracy: ") + accPct + "%",
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 140f, RTConfigTheme.text100(), 11.5f, Fonts.MEDIUM);
            nvg.drawCenteredText(vg, ru ? "Кликните по арене или нажмите Пробел для нового раунда" : "Click anywhere inside to start another 30s round",
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 166f, RTConfigTheme.text60(), 10f, Fonts.REGULAR);
        } else {
            nvg.drawCenteredText(vg, ru ? "Кликните по арене для старта (30 сек)" : "Click anywhere inside to start (30s warmup)",
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + ARENA_H * 0.5f, RTConfigTheme.text100(), 13f, Fonts.SEMIBOLD);
        }
    }

    private static boolean inBox(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx <= x + w && my <= y + h;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
