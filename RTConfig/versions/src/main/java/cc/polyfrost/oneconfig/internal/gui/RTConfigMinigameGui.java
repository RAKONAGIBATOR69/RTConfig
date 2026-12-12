package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.internal.RTConfigAssetBridgeImpl;
import cc.polyfrost.oneconfig.internal.RTConfigMinigameManager;
import cc.polyfrost.oneconfig.internal.RTConfigMinigameNetwork;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * In-game RTConfig Arcade Mini-Game GUI:
 * - Console-style horizontal sliding game carousel hub (Tetris, Ping-Pong, Flappy Bird, Snake, Minesweeper)
 * - Crisp native NanoVG vector artwork (zero blurry/broken sprite loads)
 * - Ping-Pong verified RTConfig peer Online MP lobby + 2P Local + vs Bot (keyboard W/S or Arrows only)
 */
public class RTConfigMinigameGui extends GuiScreen {
    private static final int PANEL_W = 656;
    private static final int PANEL_H = 446;

    private static final float ARENA_X = 20f;
    private static final float ARENA_Y = 76f;
    private static final float ARENA_W = 616f;
    private static final float ARENA_H = 320f;

    // Snake grid constants (29 x 14 cells -> 20px each = 580x280 centered)
    private static final int SNAKE_COLS = 29;
    private static final int SNAKE_ROWS = 14;
    private static final float SNAKE_CELL = 20f;

    // Tetris constants (10 x 20 grid -> 14px cell = 140x280 centered)
    private static final int TETRIS_COLS = 10;
    private static final int TETRIS_ROWS = 20;
    private static final float TETRIS_CELL = 14f;

    private static final int[][][][] TETROMINOES = {
            // 0: I
            {
                    {{0, 1}, {1, 1}, {2, 1}, {3, 1}},
                    {{2, 0}, {2, 1}, {2, 2}, {2, 3}},
                    {{0, 2}, {1, 2}, {2, 2}, {3, 2}},
                    {{1, 0}, {1, 1}, {1, 2}, {1, 3}}
            },
            // 1: O
            {
                    {{1, 0}, {2, 0}, {1, 1}, {2, 1}},
                    {{1, 0}, {2, 0}, {1, 1}, {2, 1}},
                    {{1, 0}, {2, 0}, {1, 1}, {2, 1}},
                    {{1, 0}, {2, 0}, {1, 1}, {2, 1}}
            },
            // 2: T
            {
                    {{1, 0}, {0, 1}, {1, 1}, {2, 1}},
                    {{1, 0}, {1, 1}, {2, 1}, {1, 2}},
                    {{0, 1}, {1, 1}, {2, 1}, {1, 2}},
                    {{1, 0}, {0, 1}, {1, 1}, {1, 2}}
            },
            // 3: S
            {
                    {{1, 0}, {2, 0}, {0, 1}, {1, 1}},
                    {{1, 0}, {1, 1}, {2, 1}, {2, 2}},
                    {{1, 1}, {2, 1}, {0, 2}, {1, 2}},
                    {{0, 0}, {0, 1}, {1, 1}, {1, 2}}
            },
            // 4: Z
            {
                    {{0, 0}, {1, 0}, {1, 1}, {2, 1}},
                    {{2, 0}, {1, 1}, {2, 1}, {1, 2}},
                    {{0, 1}, {1, 1}, {1, 2}, {2, 2}},
                    {{1, 0}, {0, 1}, {1, 1}, {0, 2}}
            },
            // 5: J
            {
                    {{0, 0}, {0, 1}, {1, 1}, {2, 1}},
                    {{1, 0}, {2, 0}, {1, 1}, {1, 2}},
                    {{0, 1}, {1, 1}, {2, 1}, {2, 2}},
                    {{1, 0}, {1, 1}, {0, 2}, {1, 2}}
            },
            // 6: L
            {
                    {{2, 0}, {0, 1}, {1, 1}, {2, 1}},
                    {{1, 0}, {1, 1}, {1, 2}, {2, 2}},
                    {{0, 1}, {1, 1}, {2, 1}, {0, 2}},
                    {{0, 0}, {1, 0}, {1, 1}, {1, 2}}
            }
    };

    private static final int[] TETRIS_COLORS = {
            0xFF36D9F5, 0xFFF6D54A, 0xFFB85CFF, 0xFF4BE277, 0xFFFF5268, 0xFF4A7EFF, 0xFFFF9838
    };

    private final GuiScreen parentScreen;
    private final Random rng = new Random();
    private final RTConfigStudioWidgets.StudioColorPickerState colorPicker = new RTConfigStudioWidgets.StudioColorPickerState();

    // Console Carousel Hub State
    private boolean viewCarousel = true;
    private int activeGame = Math.max(0, Math.min(4, RTConfigTweaksConfig.minigameDefaultGame));
    private int carouselTarget = activeGame;
    private float carouselAnim = activeGame;

    private boolean viewLeaderboard = false;
    private boolean viewThemes = false;
    private int editingCustomSlot = 0; // 0=bg, 1=accent, 2=secondary
    private long lastFrameMs = System.currentTimeMillis();

    // ---- Game 0: Tetris ----
    private final int[][] tetrisGrid = new int[TETRIS_ROWS][TETRIS_COLS];
    private final List<Integer> tetrisBag = new ArrayList<>();
    private final int[] tetrisNext = new int[3];
    private int curType = 0, curRot = 0, curX = 3, curY = 0;
    private int holdType = -1;
    private boolean holdUsed = false;
    private int tetrisScore = 0;
    private int tetrisLines = 0;
    private int tetrisLevel = 1;
    private float tetrisDropAccum = 0f;
    private float tetrisHorizAccum = 0f;
    private float tetrisLineFlashTimer = 0f;
    private boolean tetrisGameOver = false;
    private boolean tetrisPaused = false;
    private boolean tetrisRecorded = false;

    // ---- Game 1: Ping-Pong ----
    private int pongSubMode = 0; // 0 = vs Bot, 1 = 2P Local, 2 = Online MP
    private float pongPaddleH = 56f;
    private float pongPaddleW = 11f;
    private float pongLeftY = ARENA_H * 0.5f;
    private float pongRightY = ARENA_H * 0.5f;
    private float pongBallX = ARENA_W * 0.5f;
    private float pongBallY = ARENA_H * 0.5f;
    private float pongBallVx = 240f;
    private float pongBallVy = 95f;
    private final List<float[]> pongTrail = new ArrayList<>();
    private int pongLeftScore = 0;
    private int pongRightScore = 0;
    private boolean pongStarted = false;
    private boolean pongMatchOver = false;
    private boolean pongRecorded = false;
    private float pongNetSyncTimer = 0f;
    private int lastSeenMpResetSeq = -1;
    private float pongBotAimOffset = 0f;
    private int pongMpRosterScroll = 0;

    // ---- Game 2: Flappy Bird ----
    private static final class FlappyPipe {
        float x;
        float gapY;
        float gapH;
        boolean passed;

        FlappyPipe(float x, float gapY, float gapH) {
            this.x = x;
            this.gapY = gapY;
            this.gapH = gapH;
        }
    }

    private final List<FlappyPipe> flappyPipes = new ArrayList<>();
    private float flappyBirdY = ARENA_H * 0.45f;
    private float flappyBirdVel = 0f;
    private int flappyScore = 0;
    private boolean flappyStarted = false;
    private boolean flappyGameOver = false;
    private boolean flappyRecorded = false;
    private float flappySpawnTimer = 0f;
    private float flappyWingTimer = 0f;
    private float flappyGroundScroll = 0f;
    private float flappyCloudScroll = 0f;
    private float flappyCityScroll = 0f;

    // ---- Game 3: Snake ----
    private final List<int[]> snakeBody = new ArrayList<>();
    private final ArrayDeque<Integer> snakeDirQueue = new ArrayDeque<>();
    private int snakeDir = 1; // 0=Up,1=Right,2=Down,3=Left
    private int foodX = 18, foodY = 7;
    private boolean foodGold = false;
    private int applesEaten = 0;
    private int snakeScore = 0;
    private float snakeMoveAccum = 0f;
    private boolean snakeGameOver = false;
    private boolean snakePaused = false;
    private boolean snakeRecorded = false;

    // ---- Game 4: Minesweeper ----
    private int msDifficulty = 0; // 0 = Easy (9x9,10), 1 = Medium (16x10,22), 2 = Hard (22x12,42)
    private int msCols = 9;
    private int msRows = 9;
    private int msMinesTotal = 10;
    private final boolean[][] msMines = new boolean[12][22];
    private final boolean[][] msRevealed = new boolean[12][22];
    private final boolean[][] msFlagged = new boolean[12][22];
    private final int[][] msAdj = new int[12][22];
    private boolean msStarted = false;
    private boolean msGameOver = false;
    private boolean msWon = false;
    private boolean msRecorded = false;
    private boolean msFlagMode = false;
    private int msHitR = -1;
    private int msHitC = -1;
    private float msTimerAccum = 0f;

    public RTConfigMinigameGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        resetTetris();
        resetPong(false);
        resetFlappy();
        resetSnake();
        resetMinesweeper();
    }

    @Override
    public void initGui() {
        lastFrameMs = System.currentTimeMillis();
        carouselTarget = Math.max(0, Math.min(4, RTConfigTweaksConfig.minigameDefaultGame));
        carouselAnim = carouselTarget;
        activeGame = carouselTarget;
        RTConfigMinigameNetwork.INSTANCE.requestPeerDiscovery(true);
    }

    private float uiScale() {
        return RTConfigStudioWidgets.computeStudioScale(this.width, this.height, PANEL_W, PANEL_H, 18f);
    }

    private int localX(int rawX) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawX, RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, s), s);
    }

    private int localY(int rawY) {
        float s = uiScale();
        return RTConfigStudioWidgets.toStudioMouse(rawY, RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, s), s);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && viewCarousel && !viewLeaderboard && !viewThemes && !colorPicker.open) {
            if (wheel > 0) slideCarousel(-1);
            else slideCarousel(1);
        } else if (wheel != 0 && !viewCarousel && activeGame == 1 && pongSubMode == 2 && !RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
            List<String> list = RTConfigMinigameNetwork.INSTANCE.getOnlineOtherPlayers();
            int maxS = Math.max(0, list.size() - 6);
            if (wheel > 0) pongMpRosterScroll = Math.max(0, pongMpRosterScroll - 1);
            else pongMpRosterScroll = Math.min(maxS, pongMpRosterScroll + 1);
        }
    }

    private void slideCarousel(int delta) {
        int next = Math.max(0, Math.min(4, carouselTarget + delta));
        if (next != carouselTarget) {
            carouselTarget = next;
            RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
        }
    }

    private void launchGameFromCarousel(int idx) {
        activeGame = Math.max(0, Math.min(4, idx));
        carouselTarget = activeGame;
        viewCarousel = false;
        viewLeaderboard = false;
        viewThemes = false;
        RTConfigTweaksConfig.minigameDefaultGame = activeGame;
        RTConfigTweaksConfig.getInstance().save();
        RTConfigMinigameManager.playSound("random.orb", 1.2f);
        if (activeGame == 1 && pongSubMode == 2) {
            RTConfigMinigameNetwork.INSTANCE.requestPeerDiscovery(true);
        }
    }

    // ==================== Theme Helpers ====================
    private int resolveThemeBg() {
        switch (RTConfigTweaksConfig.minigameThemePreset) {
            case 1: return 0xFF0C0918; // Cyber Neon
            case 2: return 0xFF1A2818; // Retro GameBoy
            case 3: return 0xFF170B10; // Crimson Arena
            case 4: return 0xFF151023; // Sunset Arcade
            case 5: return RTConfigTweaksConfig.minigameCustomBgColor != null
                    ? (RTConfigTweaksConfig.minigameCustomBgColor.getRGB() | 0xFF000000) : 0xFF101119;
            case 0:
            default: return RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 230);
        }
    }

    private int resolveThemeAccent() {
        switch (RTConfigTweaksConfig.minigameThemePreset) {
            case 1: return 0xFF00E8FF;
            case 2: return 0xFF8BAC0F;
            case 3: return 0xFFFF3A5C;
            case 4: return 0xFFFF7A45;
            case 5: return RTConfigTweaksConfig.minigameCustomAccentColor != null
                    ? (RTConfigTweaksConfig.minigameCustomAccentColor.getRGB() | 0xFF000000) : RTConfigTheme.accent();
            case 0:
            default: return RTConfigTheme.accent();
        }
    }

    private int resolveThemeSecondary() {
        switch (RTConfigTweaksConfig.minigameThemePreset) {
            case 1: return 0xFFFF3EB5;
            case 2: return 0xFFBBCF32;
            case 3: return 0xFFFFBA38;
            case 4: return 0xFFFFD148;
            case 5: return RTConfigTweaksConfig.minigameCustomSecondaryColor != null
                    ? (RTConfigTweaksConfig.minigameCustomSecondaryColor.getRGB() | 0xFF000000) : RTConfigTheme.accentLight();
            case 0:
            default: return RTConfigTheme.accentLight();
        }
    }

    // ==================== Game 0: Tetris Logic ====================
    private void resetTetris() {
        for (int r = 0; r < TETRIS_ROWS; r++) {
            Arrays.fill(tetrisGrid[r], -1);
        }
        tetrisBag.clear();
        holdType = -1;
        holdUsed = false;
        tetrisScore = 0;
        tetrisLines = 0;
        tetrisLevel = 1;
        tetrisDropAccum = 0f;
        tetrisHorizAccum = 0f;
        tetrisLineFlashTimer = 0f;
        tetrisGameOver = false;
        tetrisPaused = false;
        tetrisRecorded = false;
        for (int i = 0; i < 3; i++) tetrisNext[i] = pullBagPiece();
        spawnTetrisPiece(pullBagPiece());
    }

    private int pullBagPiece() {
        if (tetrisBag.isEmpty()) {
            for (int i = 0; i < 7; i++) tetrisBag.add(i);
            java.util.Collections.shuffle(tetrisBag, rng);
        }
        return tetrisBag.remove(0);
    }

    private void spawnTetrisPiece(int type) {
        curType = type;
        curRot = 0;
        curX = 3;
        curY = 0;
        holdUsed = false;
        if (!canPlacePiece(curType, curRot, curX, curY)) {
            endTetris();
        }
    }

    private void advanceNextPiece() {
        int next = tetrisNext[0];
        tetrisNext[0] = tetrisNext[1];
        tetrisNext[1] = tetrisNext[2];
        tetrisNext[2] = pullBagPiece();
        spawnTetrisPiece(next);
    }

    private boolean canPlacePiece(int type, int rot, int gx, int gy) {
        int[][] shape = TETROMINOES[type][rot & 3];
        for (int[] b : shape) {
            int cx = gx + b[0];
            int cy = gy + b[1];
            if (cx < 0 || cx >= TETRIS_COLS || cy < 0 || cy >= TETRIS_ROWS) return false;
            if (tetrisGrid[cy][cx] != -1) return false;
        }
        return true;
    }

    private boolean tryMoveTetris(int dx, int dy) {
        if (canPlacePiece(curType, curRot, curX + dx, curY + dy)) {
            curX += dx;
            curY += dy;
            return true;
        }
        return false;
    }

    private void rotateTetris() {
        int nextRot = (curRot + 1) & 3;
        int[] kicks = {0, -1, 1, -2, 2};
        for (int k : kicks) {
            if (canPlacePiece(curType, nextRot, curX + k, curY)) {
                curRot = nextRot;
                curX += k;
                RTConfigMinigameManager.playSound("note.hat", 1.25f);
                return;
            }
        }
    }

    private void holdTetrisPiece() {
        if (holdUsed || tetrisGameOver || tetrisPaused) return;
        holdUsed = true;
        int oldHold = holdType;
        holdType = curType;
        if (oldHold == -1) {
            advanceNextPiece();
        } else {
            curType = oldHold;
            curRot = 0;
            curX = 3;
            curY = 0;
        }
        RTConfigMinigameManager.playSound("gui.button.press", 1.2f);
    }

    private void hardDropTetris() {
        if (tetrisGameOver || tetrisPaused) return;
        int dropped = 0;
        while (tryMoveTetris(0, 1)) dropped++;
        tetrisScore += dropped * 2;
        lockTetrisPiece();
    }

    private void lockTetrisPiece() {
        int[][] shape = TETROMINOES[curType][curRot & 3];
        for (int[] b : shape) {
            int cx = curX + b[0];
            int cy = curY + b[1];
            if (cy >= 0 && cy < TETRIS_ROWS && cx >= 0 && cx < TETRIS_COLS) {
                tetrisGrid[cy][cx] = curType;
            }
        }
        int cleared = 0;
        for (int r = TETRIS_ROWS - 1; r >= 0; r--) {
            boolean full = true;
            for (int c = 0; c < TETRIS_COLS; c++) {
                if (tetrisGrid[r][c] == -1) {
                    full = false;
                    break;
                }
            }
            if (full) {
                cleared++;
                for (int rr = r; rr > 0; rr--) {
                    System.arraycopy(tetrisGrid[rr - 1], 0, tetrisGrid[rr], 0, TETRIS_COLS);
                }
                Arrays.fill(tetrisGrid[0], -1);
                r++;
            }
        }
        if (cleared > 0) {
            int[] pts = {0, 100, 300, 500, 800};
            tetrisScore += pts[Math.min(4, cleared)] * tetrisLevel;
            tetrisLines += cleared;
            int prevLvl = tetrisLevel;
            tetrisLevel = 1 + (tetrisLines / 10);
            tetrisLineFlashTimer = 0.24f;
            if (tetrisLevel > prevLvl) {
                RTConfigMinigameManager.playSound("random.levelup", 1.0f);
            } else {
                RTConfigMinigameManager.playSound("random.orb", 1.05f + cleared * 0.1f);
            }
        } else {
            RTConfigMinigameManager.playSound("note.bd", 0.9f);
        }
        advanceNextPiece();
    }

    private void endTetris() {
        tetrisGameOver = true;
        RTConfigMinigameManager.playSound("mob.villager.no", 0.9f);
        if (!tetrisRecorded) {
            tetrisRecorded = true;
            RTConfigMinigameManager.INSTANCE.recordGameScore(0, tetrisScore, tetrisLines + " lines");
        }
    }

    private void stepTetris(float dt) {
        if (tetrisGameOver || tetrisPaused) return;
        if (tetrisLineFlashTimer > 0f) tetrisLineFlashTimer = Math.max(0f, tetrisLineFlashTimer - dt);

        boolean softDrop = Keyboard.isKeyDown(Keyboard.KEY_S) || Keyboard.isKeyDown(Keyboard.KEY_DOWN);
        boolean leftHeld = Keyboard.isKeyDown(Keyboard.KEY_A) || Keyboard.isKeyDown(Keyboard.KEY_LEFT);
        boolean rightHeld = Keyboard.isKeyDown(Keyboard.KEY_D) || Keyboard.isKeyDown(Keyboard.KEY_RIGHT);

        if (leftHeld ^ rightHeld) {
            tetrisHorizAccum += dt;
            if (tetrisHorizAccum >= 0.135f) {
                tetrisHorizAccum = 0.065f;
                tryMoveTetris(leftHeld ? -1 : 1, 0);
            }
        } else {
            tetrisHorizAccum = 0f;
        }

        float baseInterval = Math.max(0.085f, 0.72f - (tetrisLevel - 1) * 0.062f);
        float interval = softDrop ? Math.min(0.055f, baseInterval * 0.18f) : baseInterval;
        tetrisDropAccum += dt;
        if (tetrisDropAccum >= interval) {
            tetrisDropAccum = 0f;
            if (!tryMoveTetris(0, 1)) {
                lockTetrisPiece();
            } else if (softDrop) {
                tetrisScore += 1;
            }
        }
    }

    // ==================== Game 1: Ping-Pong Logic ====================
    private void resetPong(boolean startImmediately) {
        pongLeftY = ARENA_H * 0.5f;
        pongRightY = ARENA_H * 0.5f;
        pongLeftScore = 0;
        pongRightScore = 0;
        pongMatchOver = false;
        pongRecorded = false;
        pongStarted = startImmediately;
        pongTrail.clear();
        launchPongBall(rng.nextBoolean() ? 1 : -1);
    }

    private void launchPongBall(int dirX) {
        pongBallX = ARENA_W * 0.5f;
        pongBallY = ARENA_H * 0.5f;
        float speed = 250f + Math.min(90f, (pongLeftScore + pongRightScore) * 10f);
        float angle = (rng.nextFloat() - 0.5f) * 0.9f;
        pongBallVx = (float) (Math.cos(angle) * speed * dirX);
        pongBallVy = (float) (Math.sin(angle) * speed);
        pongBotAimOffset = (rng.nextFloat() - 0.5f) * 26f;
    }

    private void stepPong(float dt, int localMouseY) {
        RTConfigMinigameNetwork net = RTConfigMinigameNetwork.INSTANCE;
        if (net.isMpActive() && net.getMpResetSeq() != lastSeenMpResetSeq) {
            lastSeenMpResetSeq = net.getMpResetSeq();
            viewCarousel = false;
            activeGame = 1;
            pongSubMode = 2;
            resetPong(true);
        }

        boolean moveUpL = Keyboard.isKeyDown(Keyboard.KEY_W) || (pongSubMode != 1 && Keyboard.isKeyDown(Keyboard.KEY_UP));
        boolean moveDnL = Keyboard.isKeyDown(Keyboard.KEY_S) || (pongSubMode != 1 && Keyboard.isKeyDown(Keyboard.KEY_DOWN));
        float paddleSpeed = 285f;

        if (pongSubMode == 2 && net.isMpActive()) {
            if (moveUpL) pongLeftY -= paddleSpeed * dt;
            if (moveDnL) pongLeftY += paddleSpeed * dt;
            pongLeftY = clampPaddle(pongLeftY);

            if (net.isMpHost()) {
                pongRightY += (net.getRemotePaddleY() - pongRightY) * Math.min(1f, dt * 22f);
                pongRightY = clampPaddle(pongRightY);
                if (!pongMatchOver) {
                    simulatePongBall(dt);
                }
                pongNetSyncTimer += dt;
                if (pongNetSyncTimer >= 0.045f) {
                    pongNetSyncTimer = 0f;
                    net.sendHostState(pongBallX, pongBallY, pongBallVx, pongBallVy, pongLeftY, pongLeftScore, pongRightScore, pongMatchOver);
                }
            } else {
                pongRightY += (net.getRemotePaddleY() - pongRightY) * Math.min(1f, dt * 18f);
                float ageSec = Math.min(0.15f, Math.max(0f, (System.currentTimeMillis() - net.getLastSyncPacketMs()) / 1000f));
                float extX = ARENA_W - (net.getNetBallX() + net.getNetBallVx() * ageSec);
                float extY = net.getNetBallY() + net.getNetBallVy() * ageSec;
                pongBallX += (extX - pongBallX) * Math.min(1f, dt * 24f);
                pongBallY += (extY - pongBallY) * Math.min(1f, dt * 24f);
                pongLeftScore = net.getLocalScore();
                pongRightScore = net.getRemoteScore();
                pongMatchOver = net.isMpMatchOver();
                pongStarted = true;
                pongNetSyncTimer += dt;
                if (pongNetSyncTimer >= 0.045f) {
                    pongNetSyncTimer = 0f;
                    net.sendGuestPaddle(pongLeftY);
                }
            }
            updatePongTrail();
            return;
        }

        if (pongSubMode == 2) return;

        if (moveUpL) pongLeftY -= paddleSpeed * dt;
        if (moveDnL) pongLeftY += paddleSpeed * dt;
        pongLeftY = clampPaddle(pongLeftY);

        if (pongSubMode == 1) {
            if (Keyboard.isKeyDown(Keyboard.KEY_UP)) pongRightY -= paddleSpeed * dt;
            if (Keyboard.isKeyDown(Keyboard.KEY_DOWN)) pongRightY += paddleSpeed * dt;
        } else if (pongStarted && !pongMatchOver) {
            float botSpeed = RTConfigTweaksConfig.minigamePongDifficulty == 0 ? 155f
                    : (RTConfigTweaksConfig.minigamePongDifficulty == 2 ? 320f : 225f);
            float aimY = (pongBallVx > 0) ? (pongBallY + pongBotAimOffset) : (ARENA_H * 0.5f);
            float diff = aimY - pongRightY;
            if (Math.abs(diff) > 3f) {
                pongRightY += Math.signum(diff) * Math.min(Math.abs(diff), botSpeed * dt);
            }
        }
        pongRightY = clampPaddle(pongRightY);

        if (!pongStarted || pongMatchOver) return;
        simulatePongBall(dt);
        updatePongTrail();
    }

    private void simulatePongBall(float dt) {
        pongBallX += pongBallVx * dt;
        pongBallY += pongBallVy * dt;

        float r = 7f;
        if (pongBallY - r <= 4f) {
            pongBallY = 4f + r;
            pongBallVy = Math.abs(pongBallVy);
            RTConfigMinigameManager.playSound("note.hat", 1.1f);
        } else if (pongBallY + r >= ARENA_H - 4f) {
            pongBallY = ARENA_H - 4f - r;
            pongBallVy = -Math.abs(pongBallVy);
            RTConfigMinigameManager.playSound("note.hat", 1.1f);
        }

        float lpX = 24f + pongPaddleW;
        if (pongBallVx < 0 && pongBallX - r <= lpX && pongBallX >= 18f) {
            if (Math.abs(pongBallY - pongLeftY) <= pongPaddleH * 0.5f + r) {
                pongBallX = lpX + r;
                float hitNorm = (pongBallY - pongLeftY) / (pongPaddleH * 0.5f);
                float speed = Math.min(460f, (float) Math.hypot(pongBallVx, pongBallVy) * 1.045f);
                float angle = hitNorm * 0.88f;
                pongBallVx = (float) (Math.cos(angle) * speed);
                pongBallVy = (float) (Math.sin(angle) * speed);
                RTConfigMinigameManager.playSound("note.pling", 1.15f);
            }
        }

        float rpX = ARENA_W - 24f - pongPaddleW;
        if (pongBallVx > 0 && pongBallX + r >= rpX && pongBallX <= ARENA_W - 18f) {
            if (Math.abs(pongBallY - pongRightY) <= pongPaddleH * 0.5f + r) {
                pongBallX = rpX - r;
                float hitNorm = (pongBallY - pongRightY) / (pongPaddleH * 0.5f);
                float speed = Math.min(460f, (float) Math.hypot(pongBallVx, pongBallVy) * 1.045f);
                float angle = hitNorm * 0.88f;
                pongBallVx = -(float) (Math.cos(angle) * speed);
                pongBallVy = (float) (Math.sin(angle) * speed);
                pongBotAimOffset = (rng.nextFloat() - 0.5f) * (RTConfigTweaksConfig.minigamePongDifficulty == 2 ? 12f : 30f);
                RTConfigMinigameManager.playSound("note.pling", 1.35f);
            }
        }

        if (pongBallX < -8f) {
            pongRightScore++;
            RTConfigMinigameManager.playSound("note.bassattack", 0.9f);
            checkPongFinish(-1);
        } else if (pongBallX > ARENA_W + 8f) {
            pongLeftScore++;
            RTConfigMinigameManager.playSound("random.orb", 1.2f);
            checkPongFinish(1);
        }
    }

    private void checkPongFinish(int nextServeDir) {
        pongTrail.clear();
        if (pongLeftScore >= 7 || pongRightScore >= 7) {
            pongMatchOver = true;
            boolean p1Win = pongLeftScore >= 7;
            RTConfigMinigameManager.playSound(p1Win ? "random.levelup" : "mob.villager.no", 1.0f);
            if (!pongRecorded) {
                pongRecorded = true;
                String lbl = pongSubMode == 2 ? ("MP vs " + RTConfigMinigameNetwork.INSTANCE.getOpponentName())
                        : (pongSubMode == 1 ? "2P" : "Bot");
                RTConfigMinigameManager.INSTANCE.recordPongMatch(p1Win, pongLeftScore * 100, lbl);
            }
        } else {
            launchPongBall(nextServeDir);
        }
    }

    private void updatePongTrail() {
        pongTrail.add(0, new float[]{pongBallX, pongBallY});
        if (pongTrail.size() > 8) pongTrail.remove(pongTrail.size() - 1);
    }

    private float clampPaddle(float y) {
        float half = pongPaddleH * 0.5f + 4f;
        return Math.max(half, Math.min(ARENA_H - half, y));
    }

    // ==================== Game 2: Flappy Bird Logic ====================
    private void resetFlappy() {
        flappyPipes.clear();
        flappyBirdY = ARENA_H * 0.45f;
        flappyBirdVel = 0f;
        flappyScore = 0;
        flappyStarted = false;
        flappyGameOver = false;
        flappyRecorded = false;
        flappySpawnTimer = 0.55f;
        flappyWingTimer = 0f;
        flappyGroundScroll = 0f;
        flappyCloudScroll = 0f;
        flappyCityScroll = 0f;
    }

    private void flapFlappy() {
        if (flappyGameOver) {
            resetFlappy();
            flappyStarted = true;
            flappyBirdVel = -245f;
            RTConfigMinigameManager.playSound("mob.chicken.plop", 1.25f);
            return;
        }
        if (!flappyStarted) flappyStarted = true;
        flappyBirdVel = -245f;
        RTConfigMinigameManager.playSound("mob.chicken.plop", 1.25f);
    }

    private void stepFlappy(float dt) {
        flappyWingTimer += dt;
        float scrollSpeed = flappyStarted ? (165f + Math.min(95f, flappyScore * 2.5f)) : 70f;
        if (!flappyGameOver) {
            flappyGroundScroll = (flappyGroundScroll + scrollSpeed * dt) % 20f;
            flappyCloudScroll = (flappyCloudScroll + scrollSpeed * 0.24f * dt) % (ARENA_W + 60f);
            flappyCityScroll = (flappyCityScroll + scrollSpeed * 0.42f * dt) % (ARENA_W + 44f);
        }
        if (!flappyStarted) {
            // Gentle idle float before first flap
            flappyBirdY = ARENA_H * 0.44f + (float) Math.sin(flappyWingTimer * 4.5f) * 6f;
            return;
        }
        if (flappyGameOver) return;

        flappyBirdVel += 670f * dt;
        flappyBirdY += flappyBirdVel * dt;

        float birdX = 136f;
        float birdR = 10f;
        float groundTop = ARENA_H - 18f;
        if (flappyBirdY - birdR < 0f || flappyBirdY + birdR > groundTop) {
            endFlappy();
            return;
        }

        float speed = 165f + Math.min(95f, flappyScore * 2.5f);
        flappySpawnTimer += dt;
        float spawnInterval = Math.max(1.04f, 1.50f - flappyScore * 0.012f);
        if (flappySpawnTimer >= spawnInterval) {
            flappySpawnTimer = 0f;
            float gapH = Math.max(82f, 112f - flappyScore * 0.6f);
            float minCenter = gapH * 0.5f + 22f;
            float maxCenter = groundTop - gapH * 0.5f - 22f;
            float gapY = minCenter + rng.nextFloat() * Math.max(10f, maxCenter - minCenter);
            flappyPipes.add(new FlappyPipe(ARENA_W + 24f, gapY, gapH));
        }

        float pipeW = 40f;
        for (int i = flappyPipes.size() - 1; i >= 0; i--) {
            FlappyPipe p = flappyPipes.get(i);
            p.x -= speed * dt;
            if (!p.passed && p.x + pipeW * 0.5f < birdX) {
                p.passed = true;
                flappyScore++;
                RTConfigMinigameManager.playSound("random.orb", 1.3f);
            }
            if (birdX + birdR > p.x && birdX - birdR < p.x + pipeW) {
                float gapTop = p.gapY - p.gapH * 0.5f;
                float gapBot = p.gapY + p.gapH * 0.5f;
                if (flappyBirdY - birdR < gapTop || flappyBirdY + birdR > gapBot) {
                    endFlappy();
                    return;
                }
            }
            if (p.x + pipeW < -28f) flappyPipes.remove(i);
        }
    }

    private void endFlappy() {
        flappyGameOver = true;
        RTConfigMinigameManager.playSound("mob.villager.no", 0.9f);
        if (!flappyRecorded) {
            flappyRecorded = true;
            RTConfigMinigameManager.INSTANCE.recordGameScore(2, flappyScore, flappyScore + " pipes");
        }
    }

    // ==================== Game 3: Snake Logic ====================
    private void resetSnake() {
        snakeBody.clear();
        snakeBody.add(new int[]{8, 7});
        snakeBody.add(new int[]{7, 7});
        snakeBody.add(new int[]{6, 7});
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
        for (int tries = 0; tries < 250; tries++) {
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
        float stepInterval = Math.max(0.058f, 0.132f - snakeScore * 0.0018f);
        snakeMoveAccum += dt;
        while (snakeMoveAccum >= stepInterval) {
            snakeMoveAccum -= stepInterval;
            if (!snakeDirQueue.isEmpty()) snakeDir = snakeDirQueue.pollFirst();
            int[] head = snakeBody.get(0);
            int nx = head[0], ny = head[1];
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
                RTConfigMinigameManager.playSound(foodGold ? "random.levelup" : "random.orb", foodGold ? 1.25f : 1.15f);
                spawnSnakeFood();
            } else {
                snakeBody.remove(snakeBody.size() - 1);
            }
        }
    }

    private void endSnake() {
        snakeGameOver = true;
        RTConfigMinigameManager.playSound("mob.villager.no", 0.9f);
        if (!snakeRecorded) {
            snakeRecorded = true;
            RTConfigMinigameManager.INSTANCE.recordGameScore(3, snakeScore, applesEaten + " apples");
        }
    }

    // ==================== Game 4: Minesweeper Logic ====================
    private void resetMinesweeper() {
        if (msDifficulty == 0) {
            msCols = 9;
            msRows = 9;
            msMinesTotal = 10;
        } else if (msDifficulty == 1) {
            msCols = 16;
            msRows = 10;
            msMinesTotal = 22;
        } else {
            msCols = 22;
            msRows = 12;
            msMinesTotal = 42;
        }
        for (int r = 0; r < 12; r++) {
            Arrays.fill(msMines[r], false);
            Arrays.fill(msRevealed[r], false);
            Arrays.fill(msFlagged[r], false);
            Arrays.fill(msAdj[r], 0);
        }
        msStarted = false;
        msGameOver = false;
        msWon = false;
        msRecorded = false;
        msHitR = -1;
        msHitC = -1;
        msTimerAccum = 0f;
    }

    private void stepMinesweeper(float dt) {
        if (msStarted && !msGameOver && !msWon) {
            msTimerAccum = Math.min(999f, msTimerAccum + dt);
        }
    }

    private void placeMinesweeperMines(int safeR, int safeC) {
        List<int[]> pool = new ArrayList<>();
        for (int r = 0; r < msRows; r++) {
            for (int c = 0; c < msCols; c++) {
                if (Math.abs(r - safeR) <= 1 && Math.abs(c - safeC) <= 1) continue;
                pool.add(new int[]{r, c});
            }
        }
        java.util.Collections.shuffle(pool, rng);
        int toPlace = Math.min(msMinesTotal, pool.size());
        for (int i = 0; i < toPlace; i++) {
            int[] pos = pool.get(i);
            msMines[pos[0]][pos[1]] = true;
        }
        for (int r = 0; r < msRows; r++) {
            for (int c = 0; c < msCols; c++) {
                if (msMines[r][c]) {
                    msAdj[r][c] = -1;
                    continue;
                }
                int cnt = 0;
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        int nr = r + dr, nc = c + dc;
                        if (nr >= 0 && nr < msRows && nc >= 0 && nc < msCols && msMines[nr][nc]) {
                            cnt++;
                        }
                    }
                }
                msAdj[r][c] = cnt;
            }
        }
    }

    private void revealMinesweeperCell(int startR, int startC) {
        if (msGameOver || msWon || startR < 0 || startR >= msRows || startC < 0 || startC >= msCols) return;
        if (msFlagged[startR][startC] || msRevealed[startR][startC]) return;

        if (!msStarted) {
            msStarted = true;
            placeMinesweeperMines(startR, startC);
        }

        if (msMines[startR][startC]) {
            msHitR = startR;
            msHitC = startC;
            msGameOver = true;
            RTConfigMinigameManager.playSound("mob.villager.no", 0.85f);
            if (!msRecorded) {
                msRecorded = true;
                RTConfigMinigameManager.INSTANCE.recordMinesweeperLoss();
            }
            return;
        }

        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{startR, startC});
        msRevealed[startR][startC] = true;
        while (!queue.isEmpty()) {
            int[] cur = queue.pollFirst();
            int r = cur[0], c = cur[1];
            if (msAdj[r][c] != 0) continue;
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    if (dr == 0 && dc == 0) continue;
                    int nr = r + dr, nc = c + dc;
                    if (nr >= 0 && nr < msRows && nc >= 0 && nc < msCols && !msRevealed[nr][nc] && !msFlagged[nr][nc] && !msMines[nr][nc]) {
                        msRevealed[nr][nc] = true;
                        queue.addLast(new int[]{nr, nc});
                    }
                }
            }
        }
        RTConfigMinigameManager.playSound("note.hat", 1.15f);
        checkMinesweeperWin();
    }

    private void chordMinesweeperCell(int r, int c) {
        if (msGameOver || msWon || !msRevealed[r][c] || msAdj[r][c] <= 0) return;
        int flags = 0;
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                int nr = r + dr, nc = c + dc;
                if (nr >= 0 && nr < msRows && nc >= 0 && nc < msCols && msFlagged[nr][nc]) {
                    flags++;
                }
            }
        }
        if (flags == msAdj[r][c]) {
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    int nr = r + dr, nc = c + dc;
                    if (nr >= 0 && nr < msRows && nc >= 0 && nc < msCols && !msRevealed[nr][nc] && !msFlagged[nr][nc]) {
                        revealMinesweeperCell(nr, nc);
                        if (msGameOver || msWon) return;
                    }
                }
            }
        }
    }

    private void toggleMinesweeperFlag(int r, int c) {
        if (msGameOver || msWon || r < 0 || r >= msRows || c < 0 || c >= msCols || msRevealed[r][c]) return;
        msFlagged[r][c] = !msFlagged[r][c];
        RTConfigMinigameManager.playSound("gui.button.press", msFlagged[r][c] ? 1.35f : 0.9f);
    }

    private void checkMinesweeperWin() {
        for (int r = 0; r < msRows; r++) {
            for (int c = 0; c < msCols; c++) {
                if (!msMines[r][c] && !msRevealed[r][c]) return;
            }
        }
        msWon = true;
        for (int r = 0; r < msRows; r++) {
            for (int c = 0; c < msCols; c++) {
                if (msMines[r][c]) msFlagged[r][c] = true;
            }
        }
        RTConfigMinigameManager.playSound("random.levelup", 1.15f);
        if (!msRecorded) {
            msRecorded = true;
            RTConfigMinigameManager.INSTANCE.recordMinesweeperWin((int) Math.ceil(msTimerAccum), msDifficulty);
        }
    }

    private int countMinesweeperFlags() {
        int cnt = 0;
        for (int r = 0; r < msRows; r++) {
            for (int c = 0; c < msCols; c++) {
                if (msFlagged[r][c]) cnt++;
            }
        }
        return cnt;
    }

    private float msCellSize() {
        return msDifficulty == 0 ? 27f : (msDifficulty == 1 ? 24f : 21f);
    }

    private float msGridOriginX() {
        return ARENA_X + (ARENA_W - msCols * msCellSize()) * 0.5f;
    }

    private float msGridOriginY() {
        float topHudH = 42f;
        float availH = ARENA_H - topHudH;
        return ARENA_Y + topHudH + (availH - msRows * msCellSize()) * 0.5f;
    }

    // ==================== Input ====================
    private int mcMouseX() {
        if (this.mc == null || this.mc.displayWidth <= 0) return this.width / 2;
        return org.lwjgl.input.Mouse.getX() * this.width / this.mc.displayWidth;
    }

    private int mcMouseY() {
        if (this.mc == null || this.mc.displayHeight <= 0) return this.height / 2;
        return this.height - org.lwjgl.input.Mouse.getY() * this.height / this.mc.displayHeight - 1;
    }

    @Override
    protected void mouseClicked(int rawX, int rawY, int mouseButton) throws IOException {
        super.mouseClicked(rawX, rawY, mouseButton);
        int mx = localX(rawX);
        int my = localY(rawY);

        if (colorPicker.open) {
            Integer chosen = colorPicker.mouseClicked(mx, my, mouseButton, false);
            if (chosen != null) {
                RTConfigTweaksConfig.minigameThemePreset = 5;
                if (editingCustomSlot == 0) RTConfigTweaksConfig.minigameCustomBgColor = new OneColor(chosen);
                else if (editingCustomSlot == 1) RTConfigTweaksConfig.minigameCustomAccentColor = new OneColor(chosen);
                else RTConfigTweaksConfig.minigameCustomSecondaryColor = new OneColor(chosen);
                RTConfigTweaksConfig.getInstance().save();
                RTConfigMinigameManager.playSound("gui.button.press", 1.2f);
            }
            return;
        }
        boolean allowRightClickMs = mouseButton == 1 && !viewCarousel && !viewLeaderboard && !viewThemes && activeGame == 4;
        if (mouseButton != 0 && !allowRightClickMs) return;

        if (allowRightClickMs) {
            if (inBox(mx, my, ARENA_X, ARENA_Y, ARENA_W, ARENA_H)) {
                handleMinesweeperArenaClick(mx, my, true);
            }
            return;
        }

        // Top Bar Buttons
        if (inBox(mx, my, PANEL_W - 88, 12, 68, 22)) {
            mc.displayGuiScreen(parentScreen);
            return;
        }
        if (inBox(mx, my, PANEL_W - 172, 12, 78, 22)) {
            viewLeaderboard = !viewLeaderboard;
            viewThemes = false;
            RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
            return;
        }
        if (inBox(mx, my, PANEL_W - 246, 12, 68, 22)) {
            viewThemes = !viewThemes;
            viewLeaderboard = false;
            RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
            return;
        }
        if (inBox(mx, my, PANEL_W - 306, 12, 54, 22)) {
            RTConfigTweaksConfig.minigameSoundsEnabled = !RTConfigTweaksConfig.minigameSoundsEnabled;
            RTConfigTweaksConfig.getInstance().save();
            if (RTConfigTweaksConfig.minigameSoundsEnabled) {
                RTConfigMinigameManager.playSound("gui.button.press", 1.2f);
            }
            return;
        }

        // Incoming MP challenge accept/decline pill in header if visible
        String inviter = RTConfigMinigameNetwork.INSTANCE.getIncomingInviter();
        if (!inviter.isEmpty()) {
            if (inBox(mx, my, 170, 12, 62, 22)) {
                RTConfigMinigameNetwork.INSTANCE.acceptIncomingInvite();
                viewCarousel = false;
                activeGame = 1;
                pongSubMode = 2;
                viewLeaderboard = false;
                viewThemes = false;
                return;
            }
            if (inBox(mx, my, 236, 12, 62, 22)) {
                RTConfigMinigameNetwork.INSTANCE.declineIncomingInvite();
                return;
            }
        }

        // Theme / Leaderboard overlays
        if (viewThemes) {
            handleThemeViewClick(mx, my);
            return;
        }
        if (viewLeaderboard) {
            if (inBox(mx, my, ARENA_X + ARENA_W - 104, ARENA_Y + 12, 90, 22)) {
                viewLeaderboard = false;
            }
            return;
        }

        // Back to Carousel Hub button when inside a game
        if (!viewCarousel && inBox(mx, my, 20, 44, 114, 24)) {
            viewCarousel = true;
            carouselTarget = activeGame;
            RTConfigMinigameManager.playSound("gui.button.press", 1.05f);
            return;
        }

        // Console Carousel Hub clicks
        if (viewCarousel) {
            float centerX = PANEL_W * 0.5f;
            float cardCenterY = 232f;

            // Bottom Carousel Arrows & Dots (5 games)
            float navY = 398f;
            if (inBox(mx, my, centerX - 116f, navY - 12f, 28f, 24f)) {
                slideCarousel(-1);
                return;
            }
            if (inBox(mx, my, centerX + 88f, navY - 12f, 28f, 24f)) {
                slideCarousel(1);
                return;
            }
            for (int i = 0; i < 5; i++) {
                float dx = centerX - 48f + i * 24f;
                if (inBox(mx, my, dx - 10f, navY - 10f, 20f, 20f)) {
                    carouselTarget = i;
                    RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
                    return;
                }
            }

            // Check focused card first, then adjacent cards
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < 5; i++) {
                    if (pass == 0 && i != carouselTarget) continue;
                    if (pass == 1 && i == carouselTarget) continue;
                    float dist = Math.abs(i - carouselAnim);
                    if (dist > 1.75f) continue;
                    float cs = Math.max(0.76f, 1.0f - dist * 0.16f);
                    float cw = 224f * cs;
                    float ch = 266f * cs;
                    float cx = centerX + (i - carouselAnim) * 238f - cw * 0.5f;
                    float cy = cardCenterY - ch * 0.5f;
                    if (inBox(mx, my, cx, cy, cw, ch)) {
                        if (i == carouselTarget) {
                            launchGameFromCarousel(i);
                        } else {
                            carouselTarget = i;
                            RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
                        }
                        return;
                    }
                }
            }
            return;
        }

        // Bottom bar (when in active game, y = PANEL_H - 36)
        int btnY = PANEL_H - 36;
        if (inBox(mx, my, 20, btnY, 106, 22)) {
            restartCurrentGame();
            RTConfigMinigameManager.playSound("gui.button.press", 1.1f);
            return;
        }
        if (inBox(mx, my, PANEL_W - 114, btnY, 94, 22)) {
            mc.displayGuiScreen(null);
            return;
        }

        if (activeGame == 1) {
            for (int m = 0; m < 3; m++) {
                float px = 134f + m * 76f;
                if (inBox(mx, my, px, btnY, 72f, 22f)) {
                    pongSubMode = m;
                    if (m != 2 && RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
                        RTConfigMinigameNetwork.INSTANCE.leaveMatch();
                    }
                    if (m == 2) {
                        RTConfigMinigameNetwork.INSTANCE.requestPeerDiscovery(true);
                    }
                    resetPong(m == 0);
                    return;
                }
            }
            if (pongSubMode == 0 && inBox(mx, my, 370, btnY, 118, 22)) {
                RTConfigTweaksConfig.minigamePongDifficulty = (RTConfigTweaksConfig.minigamePongDifficulty + 1) % 3;
                RTConfigTweaksConfig.getInstance().save();
                return;
            }
            if (pongSubMode == 2 && RTConfigMinigameNetwork.INSTANCE.isMpActive() && inBox(mx, my, 370, btnY, 118, 22)) {
                RTConfigMinigameNetwork.INSTANCE.leaveMatch();
                return;
            }
        } else if (activeGame == 2) {
            if (inBox(mx, my, 134, btnY, 128, 22)) {
                RTConfigTweaksConfig.minigameFlappyTheme = (RTConfigTweaksConfig.minigameFlappyTheme + 1) % 3;
                RTConfigTweaksConfig.getInstance().save();
                RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
                return;
            }
        } else if (activeGame == 3) {
            if (inBox(mx, my, 134, btnY, 152, 22)) {
                RTConfigTweaksConfig.minigameSnakeWrapWalls = !RTConfigTweaksConfig.minigameSnakeWrapWalls;
                RTConfigTweaksConfig.getInstance().save();
                return;
            }
        } else if (activeGame == 4) {
            if (inBox(mx, my, 134, btnY, 134, 22)) {
                msDifficulty = (msDifficulty + 1) % 3;
                resetMinesweeper();
                RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
                return;
            }
            if (inBox(mx, my, 276, btnY, 118, 22)) {
                msFlagMode = !msFlagMode;
                RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
                return;
            }
        }

        // Arena Clicks
        if (inBox(mx, my, ARENA_X, ARENA_Y, ARENA_W, ARENA_H)) {
            if (activeGame == 1) {
                if (pongSubMode == 2 && !RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
                    handlePongMpLobbyClick(mx, my);
                } else if (pongSubMode == 2 && RTConfigMinigameNetwork.INSTANCE.isMpActive() && pongMatchOver) {
                    RTConfigMinigameNetwork.INSTANCE.requestRematch();
                } else if (!pongStarted || pongMatchOver) {
                    resetPong(true);
                }
            } else if (activeGame == 2) {
                flapFlappy();
            } else if (activeGame == 4) {
                handleMinesweeperArenaClick(mx, my, false);
            }
        }
    }

    private void handleMinesweeperArenaClick(int mx, int my, boolean rightClick) {
        // Smiley reset button top center of Minesweeper arena
        if (!rightClick && inBox(mx, my, ARENA_X + ARENA_W * 0.5f - 16f, ARENA_Y + 8f, 32f, 26f)) {
            resetMinesweeper();
            RTConfigMinigameManager.playSound("gui.button.press", 1.1f);
            return;
        }
        float cell = msCellSize();
        float gx = msGridOriginX();
        float gy = msGridOriginY();
        int c = (int) Math.floor((mx - gx) / cell);
        int r = (int) Math.floor((my - gy) / cell);
        if (r < 0 || r >= msRows || c < 0 || c >= msCols) return;

        if (rightClick || msFlagMode) {
            toggleMinesweeperFlag(r, c);
        } else if (msRevealed[r][c]) {
            chordMinesweeperCell(r, c);
        } else {
            revealMinesweeperCell(r, c);
        }
    }

    private void handlePongMpLobbyClick(int mx, int my) {
        RTConfigMinigameNetwork net = RTConfigMinigameNetwork.INSTANCE;
        if (inBox(mx, my, ARENA_X + ARENA_W - 118f, ARENA_Y + 12f, 100f, 22f)) {
            net.requestPeerDiscovery(true);
            RTConfigMinigameManager.playSound("gui.button.press", 1.2f);
            return;
        }
        String inviter = net.getIncomingInviter();
        if (!inviter.isEmpty()) {
            if (inBox(mx, my, ARENA_X + 160, ARENA_Y + 42, 100, 22)) {
                net.acceptIncomingInvite();
                return;
            }
            if (inBox(mx, my, ARENA_X + 270, ARENA_Y + 42, 100, 22)) {
                net.declineIncomingInvite();
                return;
            }
        }
        List<String> players = net.getOnlineOtherPlayers();
        float listTop = ARENA_Y + 82f;
        for (int i = 0; i < 6; i++) {
            int idx = pongMpRosterScroll + i;
            if (idx >= players.size()) break;
            float ry = listTop + i * 32f;
            if (inBox(mx, my, ARENA_X + ARENA_W - 140f, ry + 3f, 96f, 22f)) {
                net.sendInvite(players.get(idx));
                return;
            }
        }
    }

    private void handleThemeViewClick(int mx, int my) {
        for (int i = 0; i < 6; i++) {
            int col = i % 3;
            int row = i / 3;
            float cx = ARENA_X + 18f + col * 196f;
            float cy = ARENA_Y + 48f + row * 72f;
            if (inBox(mx, my, cx, cy, 184f, 62f)) {
                RTConfigTweaksConfig.minigameThemePreset = i;
                RTConfigTweaksConfig.getInstance().save();
                RTConfigMinigameManager.playSound("gui.button.press", 1.2f);
                return;
            }
        }

        float swY = ARENA_Y + 216f;
        for (int s = 0; s < 3; s++) {
            float sx = ARENA_X + 18f + s * 196f;
            if (inBox(mx, my, sx, swY, 184f, 44f)) {
                editingCustomSlot = s;
                int cur = s == 0 ? resolveThemeBg() : (s == 1 ? resolveThemeAccent() : resolveThemeSecondary());
                colorPicker.openAt(cur, sx, swY, PANEL_W, PANEL_H, false);
                return;
            }
        }
    }

    @Override
    protected void mouseClickMove(int rawX, int rawY, int clickedMouseButton, long timeSinceLastClick) {
        if (colorPicker.open) {
            colorPicker.mouseClickMove(localX(rawX), localY(rawY), false);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        colorPicker.mouseReleased();
    }

    private void restartCurrentGame() {
        if (activeGame == 0) resetTetris();
        else if (activeGame == 1) {
            if (pongSubMode == 2 && RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
                RTConfigMinigameNetwork.INSTANCE.requestRematch();
            } else {
                resetPong(pongSubMode != 2);
            }
        } else if (activeGame == 2) resetFlappy();
        else if (activeGame == 3) resetSnake();
        else resetMinesweeper();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (colorPicker.open) {
                colorPicker.close();
                return;
            }
            if (viewLeaderboard || viewThemes) {
                viewLeaderboard = false;
                viewThemes = false;
                return;
            }
            if (!viewCarousel) {
                viewCarousel = true;
                carouselTarget = activeGame;
                return;
            }
            mc.displayGuiScreen(parentScreen);
            return;
        }

        if (viewCarousel && !viewLeaderboard && !viewThemes) {
            if (keyCode == Keyboard.KEY_A || keyCode == Keyboard.KEY_LEFT) {
                slideCarousel(-1);
                return;
            }
            if (keyCode == Keyboard.KEY_D || keyCode == Keyboard.KEY_RIGHT) {
                slideCarousel(1);
                return;
            }
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER || keyCode == Keyboard.KEY_SPACE) {
                launchGameFromCarousel(carouselTarget);
                return;
            }
            return;
        }

        if (keyCode == Keyboard.KEY_R) {
            restartCurrentGame();
            return;
        }

        if (activeGame == 0) {
            if (keyCode == Keyboard.KEY_P) {
                tetrisPaused = !tetrisPaused;
                return;
            }
            if (tetrisGameOver && keyCode == Keyboard.KEY_SPACE) {
                resetTetris();
                return;
            }
            if (!tetrisGameOver && !tetrisPaused) {
                if (keyCode == Keyboard.KEY_A || keyCode == Keyboard.KEY_LEFT) {
                    if (tryMoveTetris(-1, 0)) RTConfigMinigameManager.playSound("note.hat", 0.95f);
                } else if (keyCode == Keyboard.KEY_D || keyCode == Keyboard.KEY_RIGHT) {
                    if (tryMoveTetris(1, 0)) RTConfigMinigameManager.playSound("note.hat", 0.95f);
                } else if (keyCode == Keyboard.KEY_W || keyCode == Keyboard.KEY_UP) {
                    rotateTetris();
                } else if (keyCode == Keyboard.KEY_SPACE) {
                    hardDropTetris();
                } else if (keyCode == Keyboard.KEY_C) {
                    holdTetrisPiece();
                }
            }
        } else if (activeGame == 1) {
            if (keyCode == Keyboard.KEY_SPACE && pongSubMode != 2) {
                if (!pongStarted || pongMatchOver) resetPong(true);
            }
        } else if (activeGame == 2) {
            if (keyCode == Keyboard.KEY_SPACE || keyCode == Keyboard.KEY_W || keyCode == Keyboard.KEY_UP) {
                flapFlappy();
            }
        } else if (activeGame == 3) {
            int wanted = -1;
            if (keyCode == Keyboard.KEY_W || keyCode == Keyboard.KEY_UP) wanted = 0;
            else if (keyCode == Keyboard.KEY_D || keyCode == Keyboard.KEY_RIGHT) wanted = 1;
            else if (keyCode == Keyboard.KEY_S || keyCode == Keyboard.KEY_DOWN) wanted = 2;
            else if (keyCode == Keyboard.KEY_A || keyCode == Keyboard.KEY_LEFT) wanted = 3;
            else if (keyCode == Keyboard.KEY_P) {
                snakePaused = !snakePaused;
                return;
            } else if (keyCode == Keyboard.KEY_SPACE && snakeGameOver) {
                resetSnake();
                return;
            }
            if (wanted >= 0 && !snakeGameOver) {
                int lastPlanned = snakeDirQueue.isEmpty() ? snakeDir : snakeDirQueue.peekLast();
                if (wanted != lastPlanned && Math.abs(wanted - lastPlanned) != 2 && snakeDirQueue.size() < 2) {
                    snakeDirQueue.addLast(wanted);
                }
            }
        } else if (activeGame == 4) {
            if (keyCode == Keyboard.KEY_F) {
                msFlagMode = !msFlagMode;
                RTConfigMinigameManager.playSound("gui.button.press", 1.15f);
            } else if (keyCode == Keyboard.KEY_SPACE && (msGameOver || msWon)) {
                resetMinesweeper();
            }
        }
    }

    // ==================== Rendering ====================
    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (this.mc != null && this.mc.theWorld == null) {
            RTConfigAssetBridgeImpl.INSTANCE.renderOutOfWorldBackdrop();
        } else {
            this.drawDefaultBackground();
        }

        long now = System.currentTimeMillis();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;

        carouselAnim += (carouselTarget - carouselAnim) * Math.min(1f, dt * 11f);
        if (Math.abs(carouselTarget - carouselAnim) < 0.002f) carouselAnim = carouselTarget;

        final boolean ru = RTConfigI18n.isRussian();
        final float scale = uiScale();
        final float txOrigin = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float tyOrigin = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, txOrigin, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, tyOrigin, scale);

        if (!viewCarousel && !viewLeaderboard && !viewThemes) {
            if (activeGame == 0) stepTetris(dt);
            else if (activeGame == 1) stepPong(dt, my);
            else if (activeGame == 2) stepFlappy(dt);
            else if (activeGame == 3) stepSnake(dt);
            else stepMinesweeper(dt);
        } else if (RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
            // Keep MP auto-resume snappy if challenger accepts
            stepPong(dt, my);
        }

        final RTConfigMinigameManager.MinigameStats stats = RTConfigMinigameManager.INSTANCE.getStats();
        final boolean inLobby = RTConfigMinigameManager.INSTANCE.isInBedwarsWaitingLobby();
        final String lobbyHint = RTConfigMinigameManager.INSTANCE.getLobbyStatusHint();
        final int themeBg = resolveThemeBg();
        final int themeAcc = resolveThemeAccent();
        final int themeSec = resolveThemeSecondary();

        NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            NanoVGHelper nvg = NanoVGHelper.INSTANCE;
            nvg.drawRect(vg, 0, 0, this.width, this.height, 0x98060508);
            nvg.translate(vg, txOrigin, tyOrigin);
            nvg.scale(vg, scale, scale);

            RTConfigStudioWidgets.drawStudioPanel(vg, 0, 0, PANEL_W, PANEL_H, 14f,
                    RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 248), RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 175));

            // Header
            nvg.drawRoundedRect(vg, 16f, 11f, 24f, 24f, RTConfigTheme.withAlpha(themeAcc, 36), 6.5f);
            nvg.drawHollowRoundRect(vg, 16f, 11f, 24f, 24f, RTConfigTheme.withAlpha(themeSec, 125), 6.5f, 1.0f);
            nvg.drawSvg(vg, SVGs.BOX, 20f, 15f, 16f, 16f, themeSec);
            nvg.drawText(vg, ru ? "Аркада" : "Arcade", 46f, 23f, RTConfigTheme.text100(), 13.5f, Fonts.SEMIBOLD);

            String inviter = RTConfigMinigameNetwork.INSTANCE.getIncomingInviter();
            if (!inviter.isEmpty()) {
                nvg.drawText(vg, inviter + ":", 136f, 23f, 0xFF4BE277, 9.2f, Fonts.SEMIBOLD);
                RTConfigStudioWidgets.drawStudioButton(vg, 170f, 12f, 62f, 22f, 6f,
                        ru ? "Принять" : "Accept", 8.8f, Fonts.SEMIBOLD, true, inBox(mx, my, 170, 12, 62, 22),
                        0.4f, true, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 236f, 12f, 62f, 22f, 6f,
                        ru ? "Откл." : "Decline", 8.8f, Fonts.SEMIBOLD, true, inBox(mx, my, 236, 12, 62, 22),
                        0.4f, false, true);
            } else {
                String badgeText = inLobby
                        ? ("BEDWARS" + (lobbyHint.isEmpty() ? "" : " • " + lobbyHint))
                        : (ru ? "АРКАДА" : "ARCADE");
                int badgeCol = inLobby ? 0xFFF5A623 : RTConfigTheme.text60();
                nvg.drawRoundedRect(vg, 152f, 13f, 132f, 20f, RTConfigTheme.withAlpha(badgeCol, 26), 6f);
                nvg.drawCenteredText(vg, badgeText, 218f, 23.5f, badgeCol, 8.6f, Fonts.SEMIBOLD);
            }

            // Header Action Buttons
            boolean sfxHov = inBox(mx, my, PANEL_W - 306, 12, 54, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 306, 12, 54, 22, 6f,
                    RTConfigTweaksConfig.minigameSoundsEnabled ? "SFX:ON" : "MUTE", 8.6f, Fonts.SEMIBOLD, true, sfxHov,
                    RTConfigStudioWidgets.smoothHover("mg_sfx", sfxHov), RTConfigTweaksConfig.minigameSoundsEnabled, false);

            boolean thHov = inBox(mx, my, PANEL_W - 246, 12, 68, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 246, 12, 68, 22, 6f,
                    ru ? "Темы" : "Themes", 9.2f, Fonts.SEMIBOLD, true, thHov,
                    RTConfigStudioWidgets.smoothHover("mg_thm", thHov), viewThemes, false);

            boolean lbHov = inBox(mx, my, PANEL_W - 172, 12, 78, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 172, 12, 78, 22, 6f,
                    ru ? "Рекорды" : "Leaders", 9.2f, Fonts.SEMIBOLD, true, lbHov,
                    RTConfigStudioWidgets.smoothHover("mg_lb", lbHov), viewLeaderboard, false);

            boolean closeTopHov = inBox(mx, my, PANEL_W - 88, 12, 68, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 88, 12, 68, 22, 6f,
                    ru ? "Закрыть" : "Close", 9.5f, Fonts.SEMIBOLD, true, closeTopHov,
                    RTConfigStudioWidgets.smoothHover("mg_close_top", closeTopHov), false, false);

            if (viewThemes) {
                nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, themeBg, 10f);
                nvg.drawHollowRoundRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, RTConfigTheme.withAlpha(themeAcc, 130), 10f, 1.15f);
                drawThemesOverlay(nvg, vg, ru, themeAcc, themeSec, mx, my);
            } else if (viewLeaderboard) {
                nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, themeBg, 10f);
                nvg.drawHollowRoundRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, RTConfigTheme.withAlpha(themeAcc, 130), 10f, 1.15f);
                drawLeaderboardOverlay(nvg, vg, ru, stats, themeAcc, themeSec);
            } else if (viewCarousel) {
                drawConsoleCarouselHub(nvg, vg, ru, stats, themeBg, themeAcc, themeSec, mx, my);
            } else {
                // Active Game Top Strip (Back to Games + Title + Score/Best)
                boolean backHov = inBox(mx, my, 20, 44, 114, 24);
                RTConfigStudioWidgets.drawStudioButton(vg, 20, 44, 114, 24, 6f,
                        ru ? "◀ Все игры" : "◀ All Games", 9.5f, Fonts.SEMIBOLD, true, backHov,
                        RTConfigStudioWidgets.smoothHover("mg_back_hub", backHov), false, false);

                String[] tabLabels = ru
                        ? new String[]{"Тетрис", "Пинг-Понг", "Flappy Bird", "Змейка", "Сапёр"}
                        : new String[]{"Tetris", "Ping-Pong", "Flappy Bird", "Snake", "Minesweeper"};
                nvg.drawText(vg, tabLabels[activeGame], 148f, 56.5f, themeSec, 13.0f, Fonts.BOLD);

                int curScore = activeGame == 0 ? tetrisScore
                        : (activeGame == 1 ? pongLeftScore * 100 : (activeGame == 2 ? flappyScore : snakeScore));
                int bestScore = activeGame == 0 ? Math.max(stats.bestTetris, tetrisScore)
                        : (activeGame == 1 ? stats.pongWins
                        : (activeGame == 2 ? Math.max(Math.max(stats.bestFlappy, stats.bestDash), flappyScore)
                        : Math.max(stats.bestSnake, snakeScore)));
                String scoreStr;
                if (activeGame == 1) {
                    scoreStr = (ru ? "Побед: " : "Wins: ") + stats.pongWins + "  •  " + (ru ? "Серия: " : "Streak: ") + stats.bestPongStreak;
                } else if (activeGame == 4) {
                    String bestMs = stats.bestMinesweeperSec > 0 ? (stats.bestMinesweeperSec + "s") : "--";
                    scoreStr = (ru ? "Время: " : "Time: ") + ((int) msTimerAccum) + "s   •   " + (ru ? "Лучшее: " : "Best: ") + bestMs;
                } else {
                    scoreStr = (ru ? "Счёт: " : "Score: ") + curScore + "   •   " + (ru ? "Рекорд: " : "Best: ") + bestScore;
                }
                nvg.drawText(vg, scoreStr, 446f, 56.5f, RTConfigTheme.text85(), 9.8f, Fonts.SEMIBOLD);

                // Arena Shell
                nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, themeBg, 10f);
                nvg.drawHollowRoundRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H,
                        RTConfigTheme.withAlpha(themeAcc, 130), 10f, 1.15f);

                if (activeGame == 0) drawTetrisArena(nvg, vg, ru, themeAcc, themeSec);
                else if (activeGame == 1) drawPongArena(nvg, vg, ru, themeAcc, themeSec, mx, my);
                else if (activeGame == 2) drawFlappyArena(nvg, vg, ru, themeAcc, themeSec);
                else if (activeGame == 3) drawSnakeArena(nvg, vg, ru, themeAcc, themeSec);
                else drawMinesweeperArena(nvg, vg, ru, themeAcc, themeSec, mx, my);

                // Bottom Control Bar
                int btnY = PANEL_H - 36;
                boolean restartHov = inBox(mx, my, 20, btnY, 106, 22);
                RTConfigStudioWidgets.drawStudioButton(vg, 20, btnY, 106, 22, 6f, ru ? "Заново (R)" : "Restart (R)", 9.6f, Fonts.SEMIBOLD,
                        true, restartHov, RTConfigStudioWidgets.smoothHover("mg_rst", restartHov), false, false);

                if (activeGame == 0) {
                    nvg.drawText(vg, ru ? "A/D двигать • W поворот • S вниз • Space сброс • C карман" : "A/D move • W rotate • S drop • Space slam • C hold",
                            138f, btnY + 11.5f, RTConfigTheme.text65(), 9.0f, Fonts.MEDIUM);
                } else if (activeGame == 1) {
                    String[] modeLbls = ru ? new String[]{"vs Бот", "2 Игрока", "Онлайн MP"} : new String[]{"vs Bot", "2P Local", "Online MP"};
                    for (int m = 0; m < 3; m++) {
                        float px = 134f + m * 76f;
                        boolean mh = inBox(mx, my, px, btnY, 72f, 22f);
                        RTConfigStudioWidgets.drawStudioButton(vg, px, btnY, 72f, 22f, 6f, modeLbls[m], 9.0f, Fonts.SEMIBOLD,
                                true, mh, RTConfigStudioWidgets.smoothHover("mg_pm_" + m, mh), pongSubMode == m, false);
                    }
                    if (pongSubMode == 0) {
                        String[] diffs = ru ? new String[]{"Casual", "Balanced", "Pro"} : new String[]{"Casual", "Balanced", "Pro"};
                        String dStr = (ru ? "Бот: " : "Bot: ") + diffs[Math.max(0, Math.min(2, RTConfigTweaksConfig.minigamePongDifficulty))];
                        boolean dh = inBox(mx, my, 370, btnY, 106, 22);
                        RTConfigStudioWidgets.drawStudioButton(vg, 370, btnY, 106, 22, 6f, dStr, 9.0f, Fonts.SEMIBOLD,
                                true, dh, RTConfigStudioWidgets.smoothHover("mg_pd", dh), false, false);
                        nvg.drawText(vg, "W/S | ↑/↓", 482f, btnY + 11.5f, RTConfigTheme.text60(), 8.8f, Fonts.SEMIBOLD);
                    } else if (pongSubMode == 1) {
                        nvg.drawText(vg, "P1: W / S   •   P2: ↑ / ↓", 372f, btnY + 11.5f, RTConfigTheme.text70(), 9.2f, Fonts.SEMIBOLD);
                    } else if (RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
                        boolean lvh = inBox(mx, my, 370, btnY, 106, 22);
                        RTConfigStudioWidgets.drawStudioButton(vg, 370, btnY, 106, 22, 6f,
                                ru ? "Выйти из MP" : "Leave Match", 9.0f, Fonts.SEMIBOLD, true, lvh,
                                RTConfigStudioWidgets.smoothHover("mg_plv", lvh), false, true);
                        nvg.drawText(vg, "W/S | ↑/↓", 482f, btnY + 11.5f, RTConfigTheme.text60(), 8.8f, Fonts.SEMIBOLD);
                    }
                } else if (activeGame == 2) {
                    int fTheme = Math.max(0, Math.min(2, RTConfigTweaksConfig.minigameFlappyTheme));
                    String[] fThemeLbls = ru ? new String[]{"Тема: Классика", "Тема: Аркада", "Тема: Неон"}
                            : new String[]{"Theme: Classic", "Theme: Arcade", "Theme: Neon"};
                    boolean ftHov = inBox(mx, my, 134, btnY, 128, 22);
                    RTConfigStudioWidgets.drawStudioButton(vg, 134, btnY, 128, 22, 6f, fThemeLbls[fTheme], 8.9f, Fonts.SEMIBOLD,
                            true, ftHov, RTConfigStudioWidgets.smoothHover("mg_ft", ftHov), fTheme > 0, false);
                    nvg.drawText(vg, ru ? "Пробел / ЛКМ / W — полёт" : "Space / LMB / W to Flap", 272f, btnY + 11.5f, RTConfigTheme.text70(), 9.2f, Fonts.MEDIUM);
                } else if (activeGame == 3) {
                    boolean wrapHov = inBox(mx, my, 134, btnY, 152, 22);
                    String wrapTxt = (ru ? "Сквозь стены: " : "Wrap Walls: ") + (RTConfigTweaksConfig.minigameSnakeWrapWalls ? (ru ? "ВКЛ" : "ON") : (ru ? "ВЫКЛ" : "OFF"));
                    RTConfigStudioWidgets.drawStudioButton(vg, 134, btnY, 152, 22, 6f, wrapTxt, 9.0f, Fonts.SEMIBOLD,
                            true, wrapHov, RTConfigStudioWidgets.smoothHover("mg_wrap", wrapHov), RTConfigTweaksConfig.minigameSnakeWrapWalls, false);
                    nvg.drawText(vg, "WASD / ↑↓←→ • P " + (ru ? "Пауза" : "Pause"), 296f, btnY + 11.5f, RTConfigTheme.text60(), 9.0f, Fonts.MEDIUM);
                } else {
                    String[] diffNames = ru ? new String[]{"Новичок 9×9", "Любитель 16×10", "Профи 22×12"} : new String[]{"Easy 9×9", "Medium 16×10", "Hard 22×12"};
                    boolean mdHov = inBox(mx, my, 134, btnY, 134, 22);
                    RTConfigStudioWidgets.drawStudioButton(vg, 134, btnY, 134, 22, 6f, diffNames[msDifficulty], 9.0f, Fonts.SEMIBOLD,
                            true, mdHov, RTConfigStudioWidgets.smoothHover("mg_ms_diff", mdHov), false, false);
                    boolean mfHov = inBox(mx, my, 276, btnY, 118, 22);
                    String mfLbl = (ru ? "Флаг [F]: " : "Flag [F]: ") + (msFlagMode ? (ru ? "ВКЛ" : "ON") : (ru ? "ВЫКЛ" : "OFF"));
                    RTConfigStudioWidgets.drawStudioButton(vg, 276, btnY, 118, 22, 6f, mfLbl, 8.9f, Fonts.SEMIBOLD,
                            true, mfHov, RTConfigStudioWidgets.smoothHover("mg_ms_flg", mfHov), msFlagMode, false);
                    nvg.drawText(vg, ru ? "ЛКМ открыть • ПКМ/F флаг" : "LMB reveal • RMB/F flag", 402f, btnY + 11.5f, RTConfigTheme.text60(), 8.6f, Fonts.MEDIUM);
                }

                boolean retHov = inBox(mx, my, PANEL_W - 114, btnY, 94, 22);
                RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 114, btnY, 94, 22, 6f, ru ? "В игру" : "Return", 9.6f, Fonts.SEMIBOLD,
                        true, retHov, RTConfigStudioWidgets.smoothHover("mg_ret", retHov), true, false);
            }

            if (colorPicker.open) {
                colorPicker.draw(vg, mx, my, false);
            }
            nvg.resetTransform(vg);
        });
    }

    // ==================== Console Horizontal Sliding Carousel ====================
    private void drawConsoleCarouselHub(NanoVGHelper nvg, long vg, boolean ru, RTConfigMinigameManager.MinigameStats stats,
                                        int bgCol, int acc, int sec, int mx, int my) {
        nvg.drawCenteredText(vg, ru ? "Выберите мини-игру  •  A / D или колёсико  •  Enter — старт"
                        : "Select a Mini-Game  •  A / D or Scroll  •  Enter to Launch",
                PANEL_W * 0.5f, 58f, RTConfigTheme.text70(), 9.8f, Fonts.MEDIUM);

        float stageX = 18f;
        float stageY = 76f;
        float stageW = PANEL_W - 36f;
        float stageH = 294f;
        nvg.drawGradientRoundedRect(vg, stageX, stageY, stageW, stageH,
                RTConfigTheme.withAlpha(bgCol, 210), RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 220),
                12f, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawHollowRoundRect(vg, stageX, stageY, stageW, stageH, RTConfigTheme.withAlpha(acc, 90), 12f, 1.0f);

        String[] names = ru
                ? new String[]{"Тетрис", "Пинг-Понг", "Flappy Bird", "Змейка", "Сапёр"}
                : new String[]{"Tetris", "Ping-Pong", "Flappy Bird", "Snake", "Minesweeper"};
        String[] subs = ru
                ? new String[]{"Классика 10×20 • Карман и скорость", "vs Бот • 2 Игрока • Онлайн MP", "Векторные трубы и физика", "Портальные стены и золотые яблоки", "Классический поиск мин • 3 уровня"}
                : new String[]{"Classic 10×20 • Hold & Speed", "vs Bot • 2P Local • Online MP", "Crisp vector pipes & flight", "Wrap borders & golden apples", "Classic Mine Sweep • 3 Modes"};
        String[] bests = {
                (ru ? "Рекорд: " : "Best: ") + stats.bestTetris,
                (ru ? "Побед: " : "Wins: ") + stats.pongWins,
                (ru ? "Рекорд: " : "Best: ") + Math.max(stats.bestFlappy, stats.bestDash),
                (ru ? "Рекорд: " : "Best: ") + stats.bestSnake,
                (ru ? "Лучшее: " : "Best: ") + (stats.bestMinesweeperSec > 0 ? stats.bestMinesweeperSec + "s" : "--")
        };

        Scissor clip = ScissorHelper.INSTANCE.scissor(vg, stageX + 4f, stageY + 2f, stageW - 8f, stageH - 4f);
        float centerX = PANEL_W * 0.5f;
        float cardCenterY = stageY + stageH * 0.5f;

        // Draw back cards first, then centered focused card on top
        Integer[] order = {0, 1, 2, 3, 4};
        Arrays.sort(order, (a, b) -> Float.compare(Math.abs(b - carouselAnim), Math.abs(a - carouselAnim)));

        for (int idx : order) {
            float dist = Math.abs(idx - carouselAnim);
            if (dist > 1.85f) continue;

            float cs = Math.max(0.76f, 1.0f - dist * 0.16f);
            float alpha = Math.max(0.32f, 1.0f - dist * 0.42f);
            int a255 = Math.round(alpha * 255f);

            float cw = 224f * cs;
            float ch = 266f * cs;
            float cx = centerX + (idx - carouselAnim) * 238f - cw * 0.5f;
            float cy = cardCenterY - ch * 0.5f;

            boolean focused = (idx == carouselTarget && dist < 0.25f);
            boolean hov = inBox(mx, my, cx, cy, cw, ch);

            if (focused) {
                nvg.drawRoundedRect(vg, cx - 5f, cy - 5f, cw + 10f, ch + 10f, RTConfigTheme.withAlpha(acc, 38), 16f * cs);
            }

            int topFill = RTConfigTheme.withAlpha(focused ? RTConfigTheme.blend(RTConfigTheme.bgCard(), acc, 0.16f) : RTConfigTheme.bgCard(), a255);
            int botFill = RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), a255);
            nvg.drawGradientRoundedRect(vg, cx, cy, cw, ch, topFill, botFill, 12f * cs, NanoVGHelper.GradientDirection.DOWN);
            int borderCol = focused ? RTConfigTheme.withAlpha(acc, 235)
                    : (hov ? RTConfigTheme.withAlpha(sec, 160) : RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alpha * 50f)));
            nvg.drawHollowRoundRect(vg, cx, cy, cw, ch, borderCol, 12f * cs, focused ? 1.5f : 1.0f);

            // Top Artwork Banner inside card
            float pad = 10f * cs;
            float artX = cx + pad;
            float artY = cy + pad;
            float artW = cw - pad * 2f;
            float artH = 118f * cs;
            nvg.drawRoundedRect(vg, artX, artY, artW, artH, RTConfigTheme.withAlpha(0xFF0B0D14, a255), 8f * cs);
            drawCarouselArt(nvg, vg, idx, artX, artY, artW, artH, cs, alpha, acc, sec);

            // Title, Description & Best pill
            nvg.drawCenteredText(vg, names[idx], cx + cw * 0.5f, artY + artH + 22f * cs,
                    RTConfigTheme.withAlpha(0xFFFFFFFF, a255), 14.0f * cs, Fonts.BOLD);
            nvg.drawCenteredText(vg, subs[idx], cx + cw * 0.5f, artY + artH + 41f * cs,
                    RTConfigTheme.withAlpha(RTConfigTheme.text75(), a255), 9.0f * cs, Fonts.REGULAR);

            float badgeW = 92f * cs;
            float badgeY = artY + artH + 54f * cs;
            nvg.drawRoundedRect(vg, cx + (cw - badgeW) * 0.5f, badgeY, badgeW, 18f * cs,
                    RTConfigTheme.withAlpha(sec, Math.round(alpha * 34f)), 9f * cs);
            nvg.drawCenteredText(vg, bests[idx], cx + cw * 0.5f, badgeY + 9.5f * cs,
                    RTConfigTheme.withAlpha(sec, a255), 8.8f * cs, Fonts.SEMIBOLD);

            // Bottom Action CTA on Card
            float btnW = cw - pad * 2f;
            float btnH = 26f * cs;
            float btnY = cy + ch - pad - btnH;
            if (focused) {
                nvg.drawGradientRoundedRect(vg, cx + pad, btnY, btnW, btnH,
                        RTConfigTheme.accentLight(), acc, 7f * cs, NanoVGHelper.GradientDirection.DOWN);
                nvg.drawCenteredText(vg, ru ? "▶  ИГРАТЬ" : "▶  PLAY", cx + cw * 0.5f, btnY + btnH * 0.5f + 0.5f,
                        RTConfigTheme.onAccent(255), 10.2f * cs, Fonts.BOLD);
            } else {
                nvg.drawRoundedRect(vg, cx + pad, btnY, btnW, btnH, RTConfigTheme.withAlpha(RTConfigTheme.controlNormal(), a255), 7f * cs);
                nvg.drawCenteredText(vg, ru ? "Выбрать" : "Select", cx + cw * 0.5f, btnY + btnH * 0.5f + 0.5f,
                        RTConfigTheme.withAlpha(RTConfigTheme.text80(), a255), 9.4f * cs, Fonts.SEMIBOLD);
            }
        }
        ScissorHelper.INSTANCE.resetScissor(vg, clip);

        // Bottom Console Pagination Bar (<  o o ● o o  >)
        float navY = 398f;
        boolean lHov = inBox(mx, my, centerX - 116f, navY - 12f, 28f, 24f);
        RTConfigStudioWidgets.drawStudioButton(vg, centerX - 116f, navY - 12f, 28f, 24f, 12f, "◀", 9.5f, Fonts.BOLD,
                carouselTarget > 0, lHov, 0.4f, false, false);

        for (int i = 0; i < 5; i++) {
            float dx = centerX - 48f + i * 24f;
            boolean sel = (i == carouselTarget);
            nvg.drawCircle(vg, dx, navY, sel ? 5.2f : 3.4f, sel ? acc : RTConfigTheme.withAlpha(0xFFFFFFFF, 75));
        }

        boolean rHov = inBox(mx, my, centerX + 88f, navY - 12f, 28f, 24f);
        RTConfigStudioWidgets.drawStudioButton(vg, centerX + 88f, navY - 12f, 28f, 24f, 12f, "▶", 9.5f, Fonts.BOLD,
                carouselTarget < 4, rHov, 0.4f, false, false);
    }

    private void drawCarouselArt(NanoVGHelper nvg, long vg, int gameIdx, float x, float y, float w, float h,
                                 float cs, float alpha, int acc, int sec) {
        int a = Math.round(alpha * 255f);
        float cx = x + w * 0.5f;
        float cy = y + h * 0.5f;
        if (gameIdx == 0) {
            // Tetris mini neon blocks
            float bs = 15f * cs;
            drawVectorTetrisTile(vg, nvg, 2, cx - bs * 1.5f, cy - bs * 0.5f, bs, alpha);
            drawVectorTetrisTile(vg, nvg, 2, cx - bs * 0.5f, cy - bs * 0.5f, bs, alpha);
            drawVectorTetrisTile(vg, nvg, 2, cx + bs * 0.5f, cy - bs * 0.5f, bs, alpha);
            drawVectorTetrisTile(vg, nvg, 2, cx - bs * 0.5f, cy - bs * 1.5f, bs, alpha);

            drawVectorTetrisTile(vg, nvg, 0, cx - bs * 2.8f, cy + bs * 1.1f, bs, alpha);
            drawVectorTetrisTile(vg, nvg, 0, cx - bs * 1.8f, cy + bs * 1.1f, bs, alpha);
            drawVectorTetrisTile(vg, nvg, 0, cx - bs * 0.8f, cy + bs * 1.1f, bs, alpha);
            drawVectorTetrisTile(vg, nvg, 6, cx + bs * 0.8f, cy + bs * 1.1f, bs, alpha);
            drawVectorTetrisTile(vg, nvg, 6, cx + bs * 1.8f, cy + bs * 1.1f, bs, alpha);
        } else if (gameIdx == 1) {
            // Ping-Pong mini court
            nvg.drawLine(vg, cx, y + 10f * cs, cx, y + h - 10f * cs, 1.4f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alpha * 70)));
            nvg.drawRoundedRect(vg, x + 20f * cs, cy - 22f * cs, 7f * cs, 42f * cs, RTConfigTheme.withAlpha(acc, a), 3f * cs);
            nvg.drawRoundedRect(vg, x + w - 27f * cs, cy - 12f * cs, 7f * cs, 42f * cs, RTConfigTheme.withAlpha(sec, a), 3f * cs);
            nvg.drawCircle(vg, cx - 16f * cs, cy - 4f * cs, 4f * cs, RTConfigTheme.withAlpha(sec, Math.round(alpha * 90)));
            nvg.drawCircle(vg, cx + 10f * cs, cy - 6f * cs, 6.5f * cs, RTConfigTheme.withAlpha(0xFFFFFFFF, a));
        } else if (gameIdx == 2) {
            // Flappy Bird mini sky + 3D pipe + bird
            nvg.drawGradientRoundedRect(vg, x, y, w, h,
                    RTConfigTheme.withAlpha(0xFF1F4D7A, a), RTConfigTheme.withAlpha(0xFF56A9D4, a), 8f * cs, NanoVGHelper.GradientDirection.DOWN);
            nvg.drawRect(vg, x, y + h - 12f * cs, w, 12f * cs, RTConfigTheme.withAlpha(0xFF6BBF36, a));
            drawShadedFlappyPipe(nvg, vg, x + w - 46f * cs, y + h * 0.56f, 26f * cs, h * 0.44f - 12f * cs, false, alpha);
            drawVectorFlappyBird(nvg, vg, x + w * 0.36f, y + h * 0.46f, 0.92f * cs, -0.18f, true, alpha);
        } else if (gameIdx == 3) {
            // Snake mini segments + apple
            float cell = 14f * cs;
            int[][] pts = {{-3, 1}, {-2, 1}, {-1, 1}, {-1, 0}, {0, 0}, {1, 0}};
            for (int i = 0; i < pts.length; i++) {
                int col = (i == pts.length - 1) ? sec : RTConfigTheme.withAlpha(acc, Math.round(alpha * (140 + i * 18)));
                nvg.drawRoundedRect(vg, cx + pts[i][0] * cell, cy + pts[i][1] * cell, cell - 2f, cell - 2f, col, 4f * cs);
            }
            drawVectorApple(nvg, vg, cx + 2.7f * cell, cy + 0.3f * cell, cell * 0.55f, false, alpha);
        } else {
            // Minesweeper 4x4 mini grid with digits, flag & bomb
            float cell = 21f * cs;
            float gx = cx - cell * 2f;
            float gy = cy - cell * 2f;
            for (int r = 0; r < 4; r++) {
                for (int c = 0; c < 4; c++) {
                    float tx = gx + c * cell + 1f;
                    float ty = gy + r * cell + 1f;
                    float ts = cell - 2f;
                    boolean open = (r + c <= 2) || (r == 1 && c == 2);
                    if (open) {
                        nvg.drawRoundedRect(vg, tx, ty, ts, ts, RTConfigTheme.withAlpha(0xFF1A1E2A, a), 3f * cs);
                        if (r == 0 && c == 1) {
                            nvg.drawCenteredText(vg, "1", tx + ts * 0.5f, ty + ts * 0.52f, RTConfigTheme.withAlpha(0xFF55A8FF, a), 10.5f * cs, Fonts.BOLD);
                        } else if (r == 1 && c == 1) {
                            nvg.drawCenteredText(vg, "2", tx + ts * 0.5f, ty + ts * 0.52f, RTConfigTheme.withAlpha(0xFF4BE277, a), 10.5f * cs, Fonts.BOLD);
                        }
                    } else {
                        nvg.drawRoundedRect(vg, tx, ty, ts, ts, RTConfigTheme.withAlpha(0xFF2B3246, a), 3f * cs);
                        nvg.drawHollowRoundRect(vg, tx, ty, ts, ts, RTConfigTheme.withAlpha(acc, Math.round(alpha * 110)), 3f * cs, 0.8f);
                        if (r == 0 && c == 3) {
                            drawVectorFlag(nvg, vg, tx + ts * 0.5f, ty + ts * 0.5f, ts * 0.72f, alpha);
                        } else if (r == 2 && c == 2) {
                            drawVectorMine(nvg, vg, tx + ts * 0.5f, ty + ts * 0.5f, ts * 0.34f, false, alpha);
                        }
                    }
                }
            }
        }
    }

    // ==================== Vector Component Drawers ====================
    private void drawVectorTetrisTile(long vg, NanoVGHelper nvg, int type, float x, float y, float sz, float alpha) {
        int base = TETRIS_COLORS[Math.max(0, Math.min(6, type))];
        int a = Math.round(alpha * 255f);
        int light = RTConfigTheme.blend(base, 0xFFFFFFFF, 0.36f);
        int dark = RTConfigTheme.blend(base, 0xFF000000, 0.38f);
        nvg.drawRoundedRect(vg, x + 0.5f, y + 0.5f, sz - 1f, sz - 1f, RTConfigTheme.withAlpha(dark, a), 2.5f);
        nvg.drawRoundedRect(vg, x + 1.2f, y + 1.2f, sz - 2.6f, sz - 2.6f, RTConfigTheme.withAlpha(base, a), 2.0f);
        nvg.drawRoundedRect(vg, x + 2.2f, y + 2.2f, (sz - 4.4f) * 0.55f, 2.2f, RTConfigTheme.withAlpha(light, a), 1f);
    }

    private void drawShadedFlappyPipe(NanoVGHelper nvg, long vg, float px, float py, float pw, float ph, boolean isTop, float alpha) {
        drawShadedFlappyPipe(nvg, vg, px, py, pw, ph, isTop, alpha, 0, RTConfigTheme.accent(), RTConfigTheme.accentLight());
    }

    private void drawShadedFlappyPipe(NanoVGHelper nvg, long vg, float px, float py, float pw, float ph, boolean isTop, float alpha, int theme, int acc, int sec) {
        if (ph < 2f || pw < 4f) return;
        int a = Math.round(alpha * 255f);
        int outline;
        int darkG;
        int midG;
        int hiG;
        if (theme == 1) {
            outline = RTConfigTheme.withAlpha(RTConfigTheme.blend(acc, 0xFF000000, 0.72f), a);
            darkG = RTConfigTheme.withAlpha(RTConfigTheme.blend(acc, 0xFF000000, 0.36f), a);
            midG = RTConfigTheme.withAlpha(acc, a);
            hiG = RTConfigTheme.withAlpha(RTConfigTheme.blend(sec, 0xFFFFFFFF, 0.35f), a);
        } else if (theme == 2) {
            outline = RTConfigTheme.withAlpha(0xFF08F7FE, a);
            darkG = RTConfigTheme.withAlpha(0xFF10132E, a);
            midG = RTConfigTheme.withAlpha(0xFF1C234D, a);
            hiG = RTConfigTheme.withAlpha(0xFF39FFF3, Math.round(alpha * 220f));
        } else {
            outline = RTConfigTheme.withAlpha(0xFF13331A, a);
            darkG = RTConfigTheme.withAlpha(0xFF2E8827, a);
            midG = RTConfigTheme.withAlpha(0xFF56D245, a);
            hiG = RTConfigTheme.withAlpha(0xFF9DF786, a);
        }

        // Pipe main shaft
        nvg.drawRoundedRect(vg, px, py, pw, ph, outline, 2f);
        nvg.drawRect(vg, px + 1.5f, py + 1f, pw - 3f, Math.max(0f, ph - 2f), darkG);
        nvg.drawRect(vg, px + 1.5f, py + 1f, (pw - 3f) * 0.65f, Math.max(0f, ph - 2f), midG);
        nvg.drawRect(vg, px + pw * 0.20f, py + 1f, pw * 0.16f, Math.max(0f, ph - 2f), hiG);

        // Overhanging 3D Collar Lip
        if (ph >= 14f) {
            float capH = 14f;
            float capY = isTop ? (py + ph - capH) : py;
            float capX = px - 3f;
            float capW = pw + 6f;
            nvg.drawRoundedRect(vg, capX, capY, capW, capH, outline, 3f);
            nvg.drawRoundedRect(vg, capX + 1.5f, capY + 1.5f, capW - 3f, capH - 3f, darkG, 2f);
            nvg.drawRect(vg, capX + 1.5f, capY + 1.5f, (capW - 3f) * 0.68f, capH - 3f, midG);
            nvg.drawRect(vg, capX + capW * 0.20f, capY + 1.5f, capW * 0.16f, capH - 3f, hiG);
        }
    }

    private void drawVectorFlappyBird(NanoVGHelper nvg, long vg, float bx, float by, float s, float tiltRad, boolean wingUp, float alpha) {
        drawVectorFlappyBird(nvg, vg, bx, by, s, tiltRad, wingUp, alpha, 0, RTConfigTheme.accent(), RTConfigTheme.accentLight());
    }

    private void drawVectorFlappyBird(NanoVGHelper nvg, long vg, float bx, float by, float s, float tiltRad, boolean wingUp, float alpha, int theme, int acc, int sec) {
        int a = Math.round(alpha * 255f);
        nvg.translate(vg, bx, by);
        nvg.rotate(vg, tiltRad);

        int contourCol = theme == 2 ? 0xFF06F5FF : 0xFF221A24;
        int bodyBase = theme == 1 ? RTConfigTheme.blend(acc, sec, 0.35f) : (theme == 2 ? 0xFFFF2E97 : 0xFFF5B719);
        int bodyHi = theme == 1 ? RTConfigTheme.blend(sec, 0xFFFFFFFF, 0.25f) : (theme == 2 ? 0xFFFF7BD1 : 0xFFFFDC4A);

        // Outer dark/neon contour + Body
        nvg.drawCircle(vg, 0f, 0f, 12.2f * s, RTConfigTheme.withAlpha(contourCol, a));
        nvg.drawCircle(vg, 0f, 0f, 10.6f * s, RTConfigTheme.withAlpha(bodyBase, a));
        nvg.drawCircle(vg, -1f * s, -1.5f * s, 8.6f * s, RTConfigTheme.withAlpha(bodyHi, a));

        // Expressive eye
        nvg.drawCircle(vg, 5.2f * s, -3.2f * s, 4.4f * s, RTConfigTheme.withAlpha(0xFF221A24, a));
        nvg.drawCircle(vg, 5.2f * s, -3.2f * s, 3.4f * s, RTConfigTheme.withAlpha(0xFFFFFFFF, a));
        nvg.drawCircle(vg, 6.2f * s, -3.2f * s, 1.5f * s, RTConfigTheme.withAlpha(0xFF14151C, a));
        nvg.drawCircle(vg, 5.7f * s, -4.0f * s, 0.7f * s, RTConfigTheme.withAlpha(0xFFFFFFFF, a));

        // Upper + lower orange beak
        nvg.drawRoundedRect(vg, 7.5f * s, -0.5f * s, 8.5f * s, 4.0f * s, RTConfigTheme.withAlpha(theme == 2 ? 0xFFFFB830 : 0xFFFF6D3A, a), 2f * s);
        nvg.drawRoundedRect(vg, 7.5f * s, 2.8f * s, 7.2f * s, 3.0f * s, RTConfigTheme.withAlpha(theme == 2 ? 0xFFFF7A26 : 0xFFE04826, a), 1.5f * s);

        // Animated flapping wing
        float wy = (wingUp ? -2.2f : 2.6f) * s;
        nvg.drawRoundedRect(vg, -9.5f * s, wy - 3.6f * s, 10.5f * s, 6.8f * s, RTConfigTheme.withAlpha(0xFF221A24, a), 3.4f * s);
        nvg.drawRoundedRect(vg, -8.3f * s, wy - 2.6f * s, 8.3f * s, 4.8f * s, RTConfigTheme.withAlpha(theme == 2 ? 0xFF7AF9FF : 0xFFFFF6DC, a), 2.4f * s);

        nvg.rotate(vg, -tiltRad);
        nvg.translate(vg, -bx, -by);
    }

    private void drawVectorApple(NanoVGHelper nvg, long vg, float cx, float cy, float r, boolean gold, float alpha) {
        int a = Math.round(alpha * 255f);
        int mainC = gold ? 0xFFFFCA28 : 0xFFE83A4E;
        int darkC = gold ? 0xFFCC8A08 : 0xFF9F1B2C;
        nvg.drawCircle(vg, cx, cy, r + 3f, RTConfigTheme.withAlpha(mainC, Math.round(alpha * 60f)));
        nvg.drawCircle(vg, cx, cy + 0.5f, r, RTConfigTheme.withAlpha(darkC, a));
        nvg.drawCircle(vg, cx - r * 0.12f, cy - r * 0.1f, r * 0.85f, RTConfigTheme.withAlpha(mainC, a));
        nvg.drawCircle(vg, cx - r * 0.35f, cy - r * 0.38f, r * 0.25f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alpha * 210f)));
        // Stem & green leaf
        nvg.drawRoundedRect(vg, cx - 1f, cy - r - 3.5f, 2f, 4f, RTConfigTheme.withAlpha(0xFF7A4B28, a), 1f);
        nvg.drawRoundedRect(vg, cx + 1f, cy - r - 3f, 4.5f, 2.5f, RTConfigTheme.withAlpha(0xFF4FD15E, a), 1.2f);
    }

    // ==================== Sub-Renderers ====================
    private void drawMiniPieceBox(NanoVGHelper nvg, long vg, float bx, float by, int type) {
        if (type < 0 || type > 6) return;
        int[][] shape = TETROMINOES[type][0];
        float cSz = 11f;
        for (int[] b : shape) {
            drawVectorTetrisTile(vg, nvg, type, bx + b[0] * cSz, by + b[1] * cSz, cSz, 1.0f);
        }
    }

    private void drawTetrisArena(NanoVGHelper nvg, long vg, boolean ru, int acc, int sec) {
        float boardW = TETRIS_COLS * TETRIS_CELL;
        float boardH = TETRIS_ROWS * TETRIS_CELL;
        float bx = ARENA_X + (ARENA_W - boardW) * 0.5f;
        float by = ARENA_Y + (ARENA_H - boardH) * 0.5f;

        nvg.drawRoundedRect(vg, bx - 4f, by - 4f, boardW + 8f, boardH + 8f, 0xCC07070D, 6f);
        nvg.drawHollowRoundRect(vg, bx - 4f, by - 4f, boardW + 8f, boardH + 8f, RTConfigTheme.withAlpha(acc, 180), 6f, 1.2f);
        for (int c = 1; c < TETRIS_COLS; c++) {
            nvg.drawLine(vg, bx + c * TETRIS_CELL, by, bx + c * TETRIS_CELL, by + boardH, 0.6f, 0x10FFFFFF);
        }
        for (int r = 1; r < TETRIS_ROWS; r++) {
            nvg.drawLine(vg, bx, by + r * TETRIS_CELL, bx + boardW, by + r * TETRIS_CELL, 0.6f, 0x10FFFFFF);
        }

        // HOLD card
        float leftCardX = bx - 122f;
        RTConfigStudioWidgets.drawStudioCard(vg, leftCardX, by, 102f, 86f, 8f, 0xAA0C0D15, RTConfigTheme.controlBorder());
        nvg.drawText(vg, ru ? "КАРМАН (C)" : "HOLD (C)", leftCardX + 10f, by + 15f, RTConfigTheme.text70(), 8.8f, Fonts.SEMIBOLD);
        if (holdType >= 0) {
            drawMiniPieceBox(nvg, vg, leftCardX + 26f, by + 32f, holdType);
        }

        // Stats card
        RTConfigStudioWidgets.drawStudioCard(vg, leftCardX, by + 98f, 102f, 108f, 8f, 0xAA0C0D15, RTConfigTheme.controlBorder());
        nvg.drawText(vg, ru ? "УРОВЕНЬ" : "LEVEL", leftCardX + 10f, by + 116f, RTConfigTheme.text60(), 8.5f, Fonts.MEDIUM);
        nvg.drawText(vg, String.valueOf(tetrisLevel), leftCardX + 10f, by + 132f, acc, 15f, Fonts.BOLD);
        nvg.drawText(vg, ru ? "ЛИНИИ" : "LINES", leftCardX + 10f, by + 156f, RTConfigTheme.text60(), 8.5f, Fonts.MEDIUM);
        nvg.drawText(vg, String.valueOf(tetrisLines), leftCardX + 10f, by + 172f, sec, 14f, Fonts.BOLD);

        // NEXT card
        float rightCardX = bx + boardW + 20f;
        RTConfigStudioWidgets.drawStudioCard(vg, rightCardX, by, 104f, 182f, 8f, 0xAA0C0D15, RTConfigTheme.controlBorder());
        nvg.drawText(vg, ru ? "ДАЛЕЕ" : "NEXT", rightCardX + 10f, by + 15f, RTConfigTheme.text70(), 8.8f, Fonts.SEMIBOLD);
        for (int i = 0; i < 3; i++) {
            drawMiniPieceBox(nvg, vg, rightCardX + 28f, by + 32f + i * 48f, tetrisNext[i]);
        }

        // Placed blocks
        for (int r = 0; r < TETRIS_ROWS; r++) {
            for (int c = 0; c < TETRIS_COLS; c++) {
                int t = tetrisGrid[r][c];
                if (t >= 0) {
                    drawVectorTetrisTile(vg, nvg, t, bx + c * TETRIS_CELL, by + r * TETRIS_CELL, TETRIS_CELL, 1.0f);
                }
            }
        }

        // Active piece
        if (!tetrisGameOver) {
            int[][] shape = TETROMINOES[curType][curRot & 3];
            for (int[] b : shape) {
                drawVectorTetrisTile(vg, nvg, curType, bx + (curX + b[0]) * TETRIS_CELL, by + (curY + b[1]) * TETRIS_CELL, TETRIS_CELL, 1.0f);
            }
        }

        if (tetrisLineFlashTimer > 0f) {
            nvg.drawRoundedRect(vg, bx, by, boardW, boardH, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(tetrisLineFlashTimer * 260f)), 4f);
        }

        if (tetrisPaused && !tetrisGameOver) {
            nvg.drawRoundedRect(vg, bx, by, boardW, boardH, 0xAA08090D, 4f);
            nvg.drawCenteredText(vg, ru ? "ПАУЗА" : "PAUSED", bx + boardW * 0.5f, by + boardH * 0.5f, RTConfigTheme.text100(), 14f, Fonts.BOLD);
        } else if (tetrisGameOver) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0xB809090D, 10f);
            nvg.drawCenteredText(vg, ru ? "ИГРА ОКОНЧЕНА" : "GAME OVER", ARENA_X + ARENA_W * 0.5f, ARENA_Y + 122f, 0xFFFF5A68, 17f, Fonts.BOLD);
            nvg.drawCenteredText(vg, (ru ? "Очки: " : "Score: ") + tetrisScore + "  •  " + (ru ? "Нажмите R или Пробел" : "Press R or Space"),
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 152f, RTConfigTheme.text85(), 11f, Fonts.MEDIUM);
        }
    }

    private void drawPongArena(NanoVGHelper nvg, long vg, boolean ru, int acc, int sec, int mx, int my) {
        RTConfigMinigameNetwork net = RTConfigMinigameNetwork.INSTANCE;
        if (pongSubMode == 2 && !net.isMpActive()) {
            // Verified RTConfig Multiplayer Challenge Lobby
            nvg.drawText(vg, ru ? "Игроки с RTConfig онлайн (проверенные пиры):"
                    : "Verified RTConfig Players Online:",
                    ARENA_X + 18f, ARENA_Y + 22f, RTConfigTheme.text90(), 10.5f, Fonts.SEMIBOLD);

            boolean refHov = inBox(mx, my, ARENA_X + ARENA_W - 118f, ARENA_Y + 12f, 100f, 22f);
            RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + ARENA_W - 118f, ARENA_Y + 12f, 100f, 22f, 6f,
                    ru ? "↻ Обновить" : "↻ Scan Peers", 9.0f, Fonts.SEMIBOLD, true, refHov,
                    RTConfigStudioWidgets.smoothHover("mg_mp_ref", refHov), false, false);

            String inv = net.getIncomingInviter();
            if (!inv.isEmpty()) {
                RTConfigStudioWidgets.drawStudioCard(vg, ARENA_X + 18f, ARENA_Y + 36f, ARENA_W - 36f, 34f, 8f,
                        RTConfigTheme.blend(RTConfigTheme.bgCard(), 0xFF4BE277, 0.22f), 0xFF4BE277);
                nvg.drawText(vg, inv + (ru ? " зовёт играть!" : " challenged you!"), ARENA_X + 30f, ARENA_Y + 54f, 0xFFFFFFFF, 10.2f, Fonts.SEMIBOLD);
                RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + 160f, ARENA_Y + 42f, 100f, 22f, 6f,
                        ru ? "Принять" : "Accept", 9.2f, Fonts.SEMIBOLD, true, inBox(mx, my, ARENA_X + 160, ARENA_Y + 42, 100, 22), 0.5f, true, false);
                RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + 270f, ARENA_Y + 42f, 100f, 22f, 6f,
                        ru ? "Отклонить" : "Decline", 9.2f, Fonts.SEMIBOLD, true, inBox(mx, my, ARENA_X + 270, ARENA_Y + 42, 100, 22), 0.5f, false, true);
            } else {
                String outTarget = net.getOutgoingInviteTarget();
                if (!outTarget.isEmpty()) {
                    nvg.drawText(vg, (ru ? "Ожидаем ответ от " : "Waiting for ") + outTarget + "...",
                            ARENA_X + 18f, ARENA_Y + 54f, sec, 10f, Fonts.MEDIUM);
                } else {
                    nvg.drawText(vg, ru ? "Отображаются только игроки с RTConfig на сервере / LAN (другие игроки скрыты)."
                            : "Showing only verified RTConfig users on this LAN/Forge server (vanilla players are filtered).",
                            ARENA_X + 18f, ARENA_Y + 54f, RTConfigTheme.text60(), 9.0f, Fonts.REGULAR);
                }
            }

            List<String> players = net.getOnlineOtherPlayers();
            if (players.isEmpty()) {
                nvg.drawCenteredText(vg, ru ? "Игроки с RTConfig пока не обнаружены" : "No verified RTConfig players found",
                        ARENA_X + ARENA_W * 0.5f, ARENA_Y + 172f, RTConfigTheme.text75(), 11.5f, Fonts.MEDIUM);
                nvg.drawCenteredText(vg, ru ? "Нажмите «↻ Обновить» или сыграйте в «2 Игрока» на одной клавиатуре"
                                : "Click '↻ Scan Peers' or play '2P Local' on one keyboard",
                        ARENA_X + ARENA_W * 0.5f, ARENA_Y + 194f, RTConfigTheme.text50(), 9.2f, Fonts.REGULAR);
            } else {
                float listTop = ARENA_Y + 82f;
                for (int i = 0; i < 6; i++) {
                    int idx = pongMpRosterScroll + i;
                    if (idx >= players.size()) break;
                    String pName = players.get(idx);
                    float ry = listTop + i * 32f;
                    RTConfigStudioWidgets.drawStudioCard(vg, ARENA_X + 18f, ry, ARENA_W - 36f, 28f, 7f,
                            RTConfigTheme.controlNormal(), RTConfigTheme.controlBorder());
                    nvg.drawCircle(vg, ARENA_X + 30f, ry + 14f, 3.5f, 0xFF4BE277);
                    nvg.drawText(vg, pName, ARENA_X + 42f, ry + 14.5f, RTConfigTheme.text100(), 10.2f, Fonts.SEMIBOLD);
                    boolean invH = inBox(mx, my, ARENA_X + ARENA_W - 140f, ry + 3f, 96f, 22f);
                    RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + ARENA_W - 140f, ry + 3f, 96f, 22f, 6f,
                            ru ? "Пригласить" : "Invite", 9.2f, Fonts.SEMIBOLD, true, invH,
                            RTConfigStudioWidgets.smoothHover("mg_pinv_" + i, invH), true, false);
                }
            }
            return;
        }

        // Court center ring & divider
        float cx = ARENA_X + ARENA_W * 0.5f;
        float cy = ARENA_Y + ARENA_H * 0.5f;
        nvg.drawCircle(vg, cx, cy, 42f, RTConfigTheme.withAlpha(0xFFFFFFFF, 10));
        for (float dy = 10f; dy < ARENA_H - 12f; dy += 16f) {
            nvg.drawRoundedRect(vg, cx - 1.5f, ARENA_Y + dy, 3f, 9f, RTConfigTheme.withAlpha(0xFFFFFFFF, 45), 1.5f);
        }

        nvg.drawCenteredText(vg, String.valueOf(pongLeftScore), cx - 44f, ARENA_Y + 34f, acc, 26f, Fonts.BOLD);
        nvg.drawCenteredText(vg, String.valueOf(pongRightScore), cx + 44f, ARENA_Y + 34f, sec, 26f, Fonts.BOLD);
        if (pongSubMode == 2 && net.isMpActive()) {
            nvg.drawCenteredText(vg, "vs " + net.getOpponentName(), cx, ARENA_Y + 14f, RTConfigTheme.text60(), 9.0f, Fonts.MEDIUM);
        }

        // Crisp Glowing Vector Paddles
        float lpX = ARENA_X + 24f;
        float rpX = ARENA_X + ARENA_W - 24f - pongPaddleW;
        float lpY = ARENA_Y + pongLeftY - pongPaddleH * 0.5f;
        float rpY = ARENA_Y + pongRightY - pongPaddleH * 0.5f;

        nvg.drawGradientRoundedRect(vg, lpX, lpY, pongPaddleW, pongPaddleH, RTConfigTheme.blend(acc, 0xFFFFFFFF, 0.35f), acc, 5.5f, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawRoundedRect(vg, lpX + 3f, lpY + 6f, 2.5f, pongPaddleH - 12f, 0xAAFFFFFF, 1.2f);
        nvg.drawGradientRoundedRect(vg, rpX, rpY, pongPaddleW, pongPaddleH, RTConfigTheme.blend(sec, 0xFFFFFFFF, 0.35f), sec, 5.5f, NanoVGHelper.GradientDirection.DOWN);
        nvg.drawRoundedRect(vg, rpX + pongPaddleW - 5.5f, rpY + 6f, 2.5f, pongPaddleH - 12f, 0xAAFFFFFF, 1.2f);

        // Motion trail
        for (int i = pongTrail.size() - 1; i >= 0; i--) {
            float[] t = pongTrail.get(i);
            float alpha = Math.max(0.08f, (1f - i / 8f) * 0.42f);
            float tr = 6.8f * (1f - i * 0.09f);
            nvg.drawCircle(vg, ARENA_X + t[0], ARENA_Y + t[1], tr, RTConfigTheme.withAlpha(sec, Math.round(alpha * 255)));
        }

        // Energy Orb Ball
        float bx = ARENA_X + pongBallX;
        float by = ARENA_Y + pongBallY;
        nvg.drawCircle(vg, bx, by, 11f, RTConfigTheme.withAlpha(acc, 72));
        nvg.drawCircle(vg, bx, by, 7.2f, 0xFFFFFFFF);
        nvg.drawCircle(vg, bx - 2f, by - 2f, 2.2f, 0xFFFFFFFF);

        if (!pongStarted) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0x6A08090D, 10f);
            nvg.drawCenteredText(vg, ru ? "Кликните по арене или нажмите Пробел" : "Click Arena or Press Space to Serve",
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + ARENA_H * 0.5f, 0xFFFFFFFF, 12.5f, Fonts.SEMIBOLD);
        } else if (pongMatchOver) {
            boolean win = pongLeftScore >= 7;
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0xB409090D, 10f);
            nvg.drawCenteredText(vg, win ? (ru ? "ПОБЕДА!" : "YOU WIN!") : (ru ? "ПОРАЖЕНИЕ" : "DEFEAT"),
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 132f, win ? 0xFF4BE277 : 0xFFFF5A68, 18f, Fonts.BOLD);
            nvg.drawCenteredText(vg, pongLeftScore + "  -  " + pongRightScore + "  •  " + (ru ? "Нажмите R или Клик" : "Press R or Click to rematch"),
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 162f, RTConfigTheme.text85(), 11f, Fonts.MEDIUM);
        }
    }

    private void drawFlappyArena(NanoVGHelper nvg, long vg, boolean ru, int acc, int sec) {
        Scissor clip = ScissorHelper.INSTANCE.scissor(vg, ARENA_X + 1f, ARENA_Y + 1f, ARENA_W - 2f, ARENA_H - 2f);
        int fTheme = Math.max(0, Math.min(2, RTConfigTweaksConfig.minigameFlappyTheme));

        int skyTop = fTheme == 1 ? RTConfigTheme.blend(0xFF11101C, acc, 0.25f) : (fTheme == 2 ? 0xFF0A071A : 0xFF1A3A5A);
        int skyBot = fTheme == 1 ? RTConfigTheme.blend(0xFF241E3A, sec, 0.22f) : (fTheme == 2 ? 0xFF2B104A : 0xFF489DC4);
        nvg.drawGradientRoundedRect(vg, ARENA_X + 1f, ARENA_Y + 1f, ARENA_W - 2f, ARENA_H - 18f,
                skyTop, skyBot, 9f, NanoVGHelper.GradientDirection.DOWN);

        // Smooth jitter-free parallax clouds / neon stars & distant city silhouette
        for (int i = 0; i < 6; i++) {
            float rawX = i * 116f - flappyCloudScroll;
            while (rawX < -30f) rawX += (ARENA_W + 60f);
            float cx = ARENA_X + rawX;
            float cy = ARENA_Y + 46f + (i % 3) * 28f;
            if (fTheme == 2) {
                nvg.drawCircle(vg, cx, cy - 8f, 1.8f, 0xCC7AF9FF);
                nvg.drawCircle(vg, cx + 28f, cy + 6f, 1.4f, 0xAAFF5AC8);
            } else {
                int cCol = fTheme == 1 ? 0x1DFFFFFF : 0x26FFFFFF;
                nvg.drawCircle(vg, cx, cy, 16f, cCol);
                nvg.drawCircle(vg, cx + 14f, cy - 4f, 13f, cCol);
                nvg.drawCircle(vg, cx - 14f, cy + 2f, 11f, cCol);
            }
        }
        float horizonY = ARENA_Y + ARENA_H - 18f;
        int cityCol = fTheme == 1 ? RTConfigTheme.withAlpha(RTConfigTheme.blend(acc, 0xFF101018, 0.65f), 90)
                : (fTheme == 2 ? 0x77120C28 : 0x33142B3E);
        for (int b = 0; b < 16; b++) {
            float rawBx = b * 44f - flappyCityScroll;
            while (rawBx < -22f) rawBx += (ARENA_W + 44f);
            float bx = ARENA_X + rawBx;
            float bh = 24f + ((b * 17) % 28);
            nvg.drawRect(vg, bx, horizonY - bh, 36f, bh, cityCol);
            if (fTheme == 2) {
                nvg.drawRect(vg, bx, horizonY - bh, 36f, 1.2f, (b % 2 == 0) ? 0xAA08F7FE : 0xAAFF2E97);
            }
        }

        // Crisp 3D Shaded Pipes
        float pipeW = 40f;
        for (FlappyPipe p : flappyPipes) {
            float px = ARENA_X + p.x;
            float gapTop = p.gapY - p.gapH * 0.5f;
            float gapBot = p.gapY + p.gapH * 0.5f;
            if (px + pipeW + 6f < ARENA_X || px - 6f > ARENA_X + ARENA_W) continue;
            if (gapTop > 2f) {
                drawShadedFlappyPipe(nvg, vg, px, ARENA_Y, pipeW, gapTop, true, 1.0f, fTheme, acc, sec);
            }
            float botH = (ARENA_H - 18f) - gapBot;
            if (botH > 2f) {
                drawShadedFlappyPipe(nvg, vg, px, ARENA_Y + gapBot, pipeW, botH, false, 1.0f, fTheme, acc, sec);
            }
        }

        // Multi-layered scrolling Ground & Soil
        int soilCol = fTheme == 1 ? 0xFF181924 : (fTheme == 2 ? 0xFF0E0820 : 0xFFCDB977);
        int grassDark = fTheme == 1 ? RTConfigTheme.blend(acc, 0xFF101218, 0.35f) : (fTheme == 2 ? 0xFF6B1478 : 0xFF6BC238);
        int grassHi = fTheme == 1 ? sec : (fTheme == 2 ? 0xFF08F7FE : 0xFF8BE252);
        int lineCol = fTheme == 1 ? acc : (fTheme == 2 ? 0xFFFF2E97 : 0xFF284F18);
        nvg.drawRect(vg, ARENA_X, horizonY, ARENA_W, 18f, soilCol);
        nvg.drawRect(vg, ARENA_X, horizonY, ARENA_W, 6f, grassDark);
        for (float gx = -20f; gx < ARENA_W + 20f; gx += 20f) {
            float sx = ARENA_X + gx - flappyGroundScroll;
            nvg.drawRect(vg, sx, horizonY, 10f, 5f, grassHi);
        }
        nvg.drawLine(vg, ARENA_X, horizonY, ARENA_X + ARENA_W, horizonY, 1.4f, lineCol);

        // Crisp Rotated Animated Vector Flappy Bird
        float birdX = ARENA_X + 136f;
        float birdY = ARENA_Y + flappyBirdY;
        boolean wingUp = flappyBirdVel < 35f || ((int) (flappyWingTimer * 9f) % 2 == 0);
        float tiltRad = flappyStarted ? Math.max(-0.45f, Math.min(0.68f, flappyBirdVel / 420f)) : 0f;
        drawVectorFlappyBird(nvg, vg, birdX, birdY, 1.05f, tiltRad, wingUp, 1.0f, fTheme, acc, sec);

        // Big crisp Score Counter top center
        if (flappyStarted && !flappyGameOver) {
            nvg.drawCenteredText(vg, String.valueOf(flappyScore), ARENA_X + ARENA_W * 0.5f + 1.5f, ARENA_Y + 34f, 0xAA000000, 24f, Fonts.BOLD);
            nvg.drawCenteredText(vg, String.valueOf(flappyScore), ARENA_X + ARENA_W * 0.5f, ARENA_Y + 32.5f, 0xFFFFFFFF, 24f, Fonts.BOLD);
        }

        ScissorHelper.INSTANCE.resetScissor(vg, clip);

        if (!flappyStarted) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0x5808090D, 10f);
            nvg.drawCenteredText(vg, ru ? "Нажмите ПРОБЕЛ или ЛКМ для старта" : "Press SPACE or Click to Fly",
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + ARENA_H * 0.5f, 0xFFFFFFFF, 13.5f, Fonts.BOLD);
        } else if (flappyGameOver) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0xB809090D, 10f);
            nvg.drawCenteredText(vg, ru ? "СТОЛКНОВЕНИЕ!" : "CRASHED!", ARENA_X + ARENA_W * 0.5f, ARENA_Y + 122f, 0xFFFF5A68, 17f, Fonts.BOLD);
            nvg.drawCenteredText(vg, (ru ? "Пройдено труб: " : "Cleared: ") + flappyScore + "  •  " + (ru ? "Клик / Пробел" : "Click / Space to retry"),
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 152f, RTConfigTheme.text85(), 11f, Fonts.MEDIUM);
        }
    }

    private void drawSnakeArena(NanoVGHelper nvg, long vg, boolean ru, int acc, int sec) {
        float gridW = SNAKE_COLS * SNAKE_CELL;
        float gridH = SNAKE_ROWS * SNAKE_CELL;
        float offX = ARENA_X + (ARENA_W - gridW) * 0.5f;
        float offY = ARENA_Y + (ARENA_H - gridH) * 0.5f;

        for (int gx = 0; gx <= SNAKE_COLS; gx++) {
            float x = offX + gx * SNAKE_CELL;
            nvg.drawLine(vg, x, offY, x, offY + gridH, 0.7f, 0x10FFFFFF);
        }
        for (int gy = 0; gy <= SNAKE_ROWS; gy++) {
            float y = offY + gy * SNAKE_CELL;
            nvg.drawLine(vg, offX, y, offX + gridW, y, 0.7f, 0x10FFFFFF);
        }

        // Crisp Vector Apple / Golden Apple
        float fx = offX + foodX * SNAKE_CELL + SNAKE_CELL * 0.5f;
        float fy = offY + foodY * SNAKE_CELL + SNAKE_CELL * 0.5f;
        drawVectorApple(nvg, vg, fx, fy, 7.2f, foodGold, 1.0f);

        // Snake segments with head directional eyes
        for (int i = snakeBody.size() - 1; i >= 0; i--) {
            int[] seg = snakeBody.get(i);
            float sx = offX + seg[0] * SNAKE_CELL + 2f;
            float sy = offY + seg[1] * SNAKE_CELL + 2f;
            float sz = SNAKE_CELL - 4f;
            int segCol = (i == 0) ? sec : RTConfigTheme.withAlpha(acc, Math.max(95, 230 - i * 4));
            nvg.drawRoundedRect(vg, sx, sy, sz, sz, segCol, i == 0 ? 5.5f : 4f);
            if (i == 0) {
                float ex1 = sx + (snakeDir == 1 ? sz - 5f : (snakeDir == 3 ? 3f : 4f));
                float ey1 = sy + (snakeDir == 2 ? sz - 5f : (snakeDir == 0 ? 3f : 4f));
                float ex2 = sx + (snakeDir == 1 ? sz - 5f : (snakeDir == 3 ? 3f : sz - 6f));
                float ey2 = sy + (snakeDir == 2 ? sz - 5f : (snakeDir == 0 ? 3f : sz - 6f));
                nvg.drawCircle(vg, ex1 + 1f, ey1 + 1f, 1.8f, 0xFF101018);
                nvg.drawCircle(vg, ex2 + 1f, ey2 + 1f, 1.8f, 0xFF101018);
            }
        }

        if (snakePaused && !snakeGameOver) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0x9909090D, 10f);
            nvg.drawCenteredText(vg, ru ? "ПАУЗА" : "PAUSED", ARENA_X + ARENA_W * 0.5f, ARENA_Y + ARENA_H * 0.5f, 0xFFFFFFFF, 16f, Fonts.BOLD);
        } else if (snakeGameOver) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0xB809090D, 10f);
            nvg.drawCenteredText(vg, ru ? "ИГРА ОКОНЧЕНА" : "GAME OVER", ARENA_X + ARENA_W * 0.5f, ARENA_Y + 122f, 0xFFFF5A68, 17f, Fonts.BOLD);
            nvg.drawCenteredText(vg, (ru ? "Счёт: " : "Score: ") + snakeScore + "  •  " + (ru ? "Нажмите R или Пробел" : "Press R or Space"),
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 152f, RTConfigTheme.text85(), 11f, Fonts.MEDIUM);
        }
    }

    private void drawVectorFlag(NanoVGHelper nvg, long vg, float cx, float cy, float size, float alpha) {
        int a = Math.round(alpha * 255f);
        float h = size * 0.72f;
        nvg.drawRoundedRect(vg, cx - size * 0.24f, cy + h * 0.34f, size * 0.48f, Math.max(2f, size * 0.14f),
                RTConfigTheme.withAlpha(0xFFD6DCE8, a), 1f);
        nvg.drawRect(vg, cx - size * 0.10f, cy - h * 0.42f, Math.max(1.4f, size * 0.10f), h * 0.80f,
                RTConfigTheme.withAlpha(0xFFE6ECF5, a));
        nvg.drawRoundedRect(vg, cx - size * 0.04f, cy - h * 0.42f, size * 0.42f, size * 0.28f,
                RTConfigTheme.withAlpha(0xFFFF465A, a), 1.5f);
    }

    private void drawVectorMine(NanoVGHelper nvg, long vg, float cx, float cy, float r, boolean exploded, float alpha) {
        int a = Math.round(alpha * 255f);
        int bodyCol = exploded ? 0xFFFFEFEF : 0xFF14161F;
        int rimCol = exploded ? 0xFFFF4052 : 0xFF394154;
        nvg.drawLine(vg, cx - r * 1.35f, cy, cx + r * 1.35f, cy, Math.max(1.2f, r * 0.28f), RTConfigTheme.withAlpha(rimCol, a));
        nvg.drawLine(vg, cx, cy - r * 1.35f, cx, cy + r * 1.35f, Math.max(1.2f, r * 0.28f), RTConfigTheme.withAlpha(rimCol, a));
        nvg.drawLine(vg, cx - r * 0.95f, cy - r * 0.95f, cx + r * 0.95f, cy + r * 0.95f, Math.max(1.0f, r * 0.24f), RTConfigTheme.withAlpha(rimCol, a));
        nvg.drawLine(vg, cx + r * 0.95f, cy - r * 0.95f, cx - r * 0.95f, cy + r * 0.95f, Math.max(1.0f, r * 0.24f), RTConfigTheme.withAlpha(rimCol, a));
        nvg.drawCircle(vg, cx, cy, r, RTConfigTheme.withAlpha(rimCol, a));
        nvg.drawCircle(vg, cx, cy, r * 0.84f, RTConfigTheme.withAlpha(bodyCol, a));
        nvg.drawCircle(vg, cx - r * 0.28f, cy - r * 0.28f, r * 0.26f, RTConfigTheme.withAlpha(0xFFFFFFFF, Math.round(alpha * 210f)));
    }

    private void drawMinesweeperArena(NanoVGHelper nvg, long vg, boolean ru, int acc, int sec, int mx, int my) {
        int remainingMines = msMinesTotal - countMinesweeperFlags();
        float hudY = ARENA_Y + 8f;

        // Top Minesweeper HUD bar: Mines remaining | Smiley reset | Timer
        nvg.drawRoundedRect(vg, ARENA_X + 16f, hudY, 94f, 26f, 0xCC0A0B12, 6f);
        drawVectorMine(nvg, vg, ARENA_X + 31f, hudY + 13f, 5.5f, false, 1.0f);
        nvg.drawText(vg, String.format(Locale.US, "%02d", remainingMines), ARENA_X + 46f, hudY + 13.5f,
                remainingMines < 0 ? 0xFFFF5A68 : 0xFFF4F6FA, 11.5f, Fonts.BOLD);

        float smX = ARENA_X + ARENA_W * 0.5f - 16f;
        boolean smHov = inBox(mx, my, smX, hudY, 32f, 26f);
        String face = msWon ? "B)" : (msGameOver ? "X(" : ":)");
        RTConfigStudioWidgets.drawStudioButton(vg, smX, hudY, 32f, 26f, 6f, face, 10.5f, Fonts.BOLD,
                true, smHov, RTConfigStudioWidgets.smoothHover("mg_ms_sm", smHov), msWon, msGameOver);

        nvg.drawRoundedRect(vg, ARENA_X + ARENA_W - 110f, hudY, 94f, 26f, 0xCC0A0B12, 6f);
        nvg.drawText(vg, (ru ? "ВРЕМЯ " : "TIME ") + String.format(Locale.US, "%03d", (int) msTimerAccum),
                ARENA_X + ARENA_W - 100f, hudY + 13.5f, sec, 10.2f, Fonts.BOLD);

        float cell = msCellSize();
        float gx = msGridOriginX();
        float gy = msGridOriginY();
        float gw = msCols * cell;
        float gh = msRows * cell;

        nvg.drawRoundedRect(vg, gx - 5f, gy - 5f, gw + 10f, gh + 10f, 0xCC090B12, 8f);
        nvg.drawHollowRoundRect(vg, gx - 5f, gy - 5f, gw + 10f, gh + 10f, RTConfigTheme.withAlpha(acc, 145), 8f, 1.1f);

        final int[] numCols = {0, 0xFF55A8FF, 0xFF4BE277, 0xFFFF5A68, 0xFF9F7AFF, 0xFFFF8C42, 0xFF36D9F5, 0xFFE6EAF5, 0xFF9AA3B5};

        for (int r = 0; r < msRows; r++) {
            for (int c = 0; c < msCols; c++) {
                float cx = gx + c * cell + 1f;
                float cy = gy + r * cell + 1f;
                float cs = cell - 2f;
                boolean revealed = msRevealed[r][c];
                boolean flagged = msFlagged[r][c];
                boolean isMine = msMines[r][c];
                boolean hovered = inBox(mx, my, cx, cy, cs, cs);

                if ((msGameOver && isMine) || (revealed && !isMine)) {
                    boolean explodedCell = msGameOver && r == msHitR && c == msHitC;
                    int tileBg = explodedCell ? 0xCC992232 : 0xFF141822;
                    nvg.drawRoundedRect(vg, cx, cy, cs, cs, tileBg, 3f);
                    nvg.drawHollowRoundRect(vg, cx, cy, cs, cs, 0x1AFFFFFF, 3f, 0.7f);
                    if (isMine) {
                        drawVectorMine(nvg, vg, cx + cs * 0.5f, cy + cs * 0.5f, cs * 0.30f, explodedCell, 1.0f);
                    } else if (msAdj[r][c] > 0) {
                        int nc = numCols[Math.min(8, msAdj[r][c])];
                        nvg.drawCenteredText(vg, String.valueOf(msAdj[r][c]), cx + cs * 0.5f, cy + cs * 0.53f, nc, cs * 0.54f, Fonts.BOLD);
                    }
                } else {
                    int coverBg = hovered && !msGameOver && !msWon
                            ? RTConfigTheme.blend(0xFF283044, acc, 0.25f)
                            : 0xFF222838;
                    nvg.drawRoundedRect(vg, cx, cy, cs, cs, coverBg, 3.2f);
                    nvg.drawHollowRoundRect(vg, cx, cy, cs, cs,
                            hovered && !msGameOver && !msWon ? RTConfigTheme.withAlpha(acc, 180) : 0x26FFFFFF, 3.2f, 0.9f);
                    if (flagged) {
                        drawVectorFlag(nvg, vg, cx + cs * 0.5f, cy + cs * 0.5f, cs * 0.72f, 1.0f);
                        if (msGameOver && !isMine) {
                            nvg.drawLine(vg, cx + 3f, cy + 3f, cx + cs - 3f, cy + cs - 3f, 1.6f, 0xFFFF465A);
                            nvg.drawLine(vg, cx + cs - 3f, cy + 3f, cx + 3f, cy + cs - 3f, 1.6f, 0xFFFF465A);
                        }
                    }
                }
            }
        }

        if (msWon || msGameOver) {
            nvg.drawRoundedRect(vg, ARENA_X + ARENA_W * 0.5f - 140f, gy + gh - 34f, 280f, 26f, 0xD80A0C14, 7f);
            String msg = msWon
                    ? ((ru ? "ПОБЕДА! " : "CLEARED! ") + ((int) Math.ceil(msTimerAccum)) + "s  •  R")
                    : (ru ? "ВЗРЫВ! Нажмите :) или R" : "BOOM! Click :) or press R");
            nvg.drawCenteredText(vg, msg, ARENA_X + ARENA_W * 0.5f, gy + gh - 20.5f,
                    msWon ? 0xFF4BE277 : 0xFFFF5A68, 10.2f, Fonts.BOLD);
        }
    }

    private void drawLeaderboardOverlay(NanoVGHelper nvg, long vg, boolean ru, RTConfigMinigameManager.MinigameStats stats, int acc, int sec) {
        nvg.drawText(vg, ru ? "Рекорды" : "Leaderboard",
                ARENA_X + 18f, ARENA_Y + 22f, RTConfigTheme.text100(), 12.5f, Fonts.SEMIBOLD);

        RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + ARENA_W - 104f, ARENA_Y + 12f, 90f, 22f, 6f,
                ru ? "Назад" : "Back", 9.0f, Fonts.SEMIBOLD, true, false, 0f, true, false);

        String[] titles = ru
                ? new String[]{"Тетрис", "Пинг-Понг", "Flappy", "Змейка", "Сапёр"}
                : new String[]{"Tetris", "Ping-Pong", "Flappy", "Snake", "Minesweeper"};
        String[] vals = {
                String.valueOf(stats.bestTetris),
                stats.pongWins + "W / " + stats.pongLosses + "L",
                String.valueOf(Math.max(stats.bestFlappy, stats.bestDash)),
                String.valueOf(stats.bestSnake),
                stats.bestMinesweeperSec > 0 ? (stats.bestMinesweeperSec + "s") : "--"
        };
        for (int i = 0; i < 5; i++) {
            float cx = ARENA_X + 16f + i * 118f;
            RTConfigStudioWidgets.drawStudioCard(vg, cx, ARENA_Y + 42f, 112f, 52f, 8f, RTConfigTheme.controlNormal(), RTConfigTheme.controlBorder());
            nvg.drawText(vg, titles[i], cx + 9f, ARENA_Y + 57f, RTConfigTheme.text70(), 8.8f, Fonts.MEDIUM);
            nvg.drawText(vg, vals[i], cx + 9f, ARENA_Y + 78f, i % 2 == 0 ? acc : sec, 13.0f, Fonts.BOLD);
        }

        nvg.drawText(vg, ru ? "Лучшие забеги:" : "Top Recorded Runs:",
                ARENA_X + 18f, ARENA_Y + 114f, RTConfigTheme.text85(), 10.2f, Fonts.SEMIBOLD);

        List<RTConfigMinigameManager.LeaderboardEntry> list = stats.leaderboard;
        if (list == null || list.isEmpty()) {
            nvg.drawCenteredText(vg, ru ? "Пока нет сыгранных партий — сыграйте в любую игру!"
                    : "No recorded runs yet — finish a round in any game!",
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 210f, RTConfigTheme.text60(), 11f, Fonts.MEDIUM);
        } else {
            for (int i = 0; i < Math.min(7, list.size()); i++) {
                RTConfigMinigameManager.LeaderboardEntry e = list.get(i);
                float ry = ARENA_Y + 124f + i * 25f;
                RTConfigStudioWidgets.drawStudioCard(vg, ARENA_X + 18f, ry, ARENA_W - 36f, 22f, 5.5f,
                        i == 0 ? RTConfigTheme.blend(RTConfigTheme.controlNormal(), acc, 0.22f) : RTConfigTheme.controlNormal(),
                        RTConfigTheme.controlBorder());
                nvg.drawText(vg, "#" + (i + 1), ARENA_X + 28f, ry + 11.5f, i == 0 ? sec : RTConfigTheme.text70(), 9.5f, Fonts.BOLD);
                nvg.drawText(vg, e.game, ARENA_X + 64f, ry + 11.5f, RTConfigTheme.text100(), 9.6f, Fonts.SEMIBOLD);
                nvg.drawText(vg, e.detail != null ? e.detail : "", ARENA_X + 210f, ry + 11.5f, RTConfigTheme.text60(), 9.0f, Fonts.REGULAR);
                nvg.drawText(vg, String.format(Locale.US, "%d pts", e.score), ARENA_X + ARENA_W - 102f, ry + 11.5f, acc, 9.6f, Fonts.BOLD);
            }
        }
    }

    private void drawThemesOverlay(NanoVGHelper nvg, long vg, boolean ru, int acc, int sec, int mx, int my) {
        nvg.drawText(vg, ru ? "Тема аркады:" : "Arcade Theme:",
                ARENA_X + 18f, ARENA_Y + 22f, RTConfigTheme.text100(), 12.2f, Fonts.SEMIBOLD);

        String[] names = ru
                ? new String[]{"Активная", "Cyber Neon", "Retro", "Crimson", "Amber Dusk", "Своя"}
                : new String[]{"Active Theme", "Cyber Neon", "Retro", "Crimson", "Amber Dusk", "Custom"};
        int[] prevBg = {RTConfigTheme.bgCard(), 0xFF0C0918, 0xFF1A2818, 0xFF170B10, 0xFF151023, resolveThemeBg()};
        int[] prevAc = {RTConfigTheme.accent(), 0xFF00E8FF, 0xFF8BAC0F, 0xFFFF3A5C, 0xFFFF7A45, resolveThemeAccent()};
        int[] prevSc = {RTConfigTheme.accentLight(), 0xFFFF3EB5, 0xFFBBCF32, 0xFFFFBA38, 0xFFFFD148, resolveThemeSecondary()};

        for (int i = 0; i < 6; i++) {
            int col = i % 3;
            int row = i / 3;
            float cx = ARENA_X + 18f + col * 196f;
            float cy = ARENA_Y + 48f + row * 72f;
            boolean sel = RTConfigTweaksConfig.minigameThemePreset == i;
            boolean hov = inBox(mx, my, cx, cy, 184f, 62f);
            RTConfigStudioWidgets.drawStudioCard(vg, cx, cy, 184f, 62f, 8f,
                    sel ? RTConfigTheme.blend(RTConfigTheme.controlNormal(), prevAc[i], 0.25f) : (hov ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal()),
                    sel ? prevAc[i] : RTConfigTheme.controlBorder());
            nvg.drawText(vg, names[i], cx + 10f, cy + 16f, RTConfigTheme.text100(), 10.0f, Fonts.SEMIBOLD);
            nvg.drawRoundedRect(vg, cx + 10f, cy + 30f, 36f, 18f, prevBg[i] | 0xFF000000, 4f);
            nvg.drawRoundedRect(vg, cx + 52f, cy + 30f, 36f, 18f, prevAc[i] | 0xFF000000, 4f);
            nvg.drawRoundedRect(vg, cx + 94f, cy + 30f, 36f, 18f, prevSc[i] | 0xFF000000, 4f);
            nvg.drawHollowRoundRect(vg, cx + 10f, cy + 30f, 36f, 18f, 0x55FFFFFF, 4f, 0.8f);
        }

        nvg.drawText(vg, ru ? "Свои цвета (нажмите, чтобы открыть палитру):" : "Custom Palette (click swatch to edit):",
                ARENA_X + 18f, ARENA_Y + 204f, RTConfigTheme.text85(), 10.0f, Fonts.SEMIBOLD);
        String[] swNames = ru ? new String[]{"Фон арены", "Основной элемент", "Подсветка / Вторичный"}
                : new String[]{"Arena Background", "Primary Element", "Highlight / Secondary"};
        int[] swCols = {
                RTConfigTweaksConfig.minigameCustomBgColor != null ? RTConfigTweaksConfig.minigameCustomBgColor.getRGB() | 0xFF000000 : 0xFF101119,
                RTConfigTweaksConfig.minigameCustomAccentColor != null ? RTConfigTweaksConfig.minigameCustomAccentColor.getRGB() | 0xFF000000 : acc,
                RTConfigTweaksConfig.minigameCustomSecondaryColor != null ? RTConfigTweaksConfig.minigameCustomSecondaryColor.getRGB() | 0xFF000000 : sec
        };
        float swY = ARENA_Y + 216f;
        for (int s = 0; s < 3; s++) {
            float sx = ARENA_X + 18f + s * 196f;
            boolean hov = inBox(mx, my, sx, swY, 184f, 44f);
            RTConfigStudioWidgets.drawStudioCard(vg, sx, swY, 184f, 44f, 8f,
                    hov ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal(), RTConfigTheme.controlBorder());
            nvg.drawRoundedRect(vg, sx + 10f, swY + 10f, 24f, 24f, swCols[s], 5f);
            nvg.drawHollowRoundRect(vg, sx + 10f, swY + 10f, 24f, 24f, 0xAAFFFFFF, 5f, 1f);
            nvg.drawText(vg, swNames[s], sx + 42f, swY + 22f, RTConfigTheme.text90(), 9.2f, Fonts.MEDIUM);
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
