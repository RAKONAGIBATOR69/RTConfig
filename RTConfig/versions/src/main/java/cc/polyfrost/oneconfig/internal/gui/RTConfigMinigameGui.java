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
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * In-game RTConfig Arcade Mini-Game GUI designed for Bedwars waiting lobbies & free play:
 * - 0: Tetris (10x20, Hold [C], Next 3, Ghost piece, DAS/wall-kicks, textured tiles & SFX)
 * - 1: Ping-Pong (vs Bot [Easy/Med/Hard], 2P Local keyboard, and Online MP over Forge channel)
 * - 2: Flappy Bird (textured sprites, wing animation, pipes & parallax sky)
 * - 3: Snake (textured normal/golden apples, wall wrap option, glowing snake)
 * - Built-in Color Theme & Element Customizer + Persistent Leaderboard + Sound Toggle
 */
public class RTConfigMinigameGui extends GuiScreen {
    private static final int PANEL_W = 636;
    private static final int PANEL_H = 446;

    private static final float ARENA_X = 20f;
    private static final float ARENA_Y = 82f;
    private static final float ARENA_W = 596f;
    private static final float ARENA_H = 314f;

    // Snake grid constants (28 x 14 cells -> 20px each = 560x280 centered)
    private static final int SNAKE_COLS = 28;
    private static final int SNAKE_ROWS = 14;
    private static final float SNAKE_CELL = 20f;

    // Tetris constants (10 x 20 grid -> 14px cell = 140x280 centered)
    private static final int TETRIS_COLS = 10;
    private static final int TETRIS_ROWS = 20;
    private static final float TETRIS_CELL = 14f;

    // 7 Tetrominoes [type][rotation][block 0..3][dx, dy]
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

    private static final int[] TETRIS_FALLBACK_COLORS = {
            0xFF36D9F5, 0xFFF6D54A, 0xFFB85CFF, 0xFF4BE277, 0xFFFF5268, 0xFF4A7EFF, 0xFFFF9838
    };

    private final GuiScreen parentScreen;
    private final Random rng = new Random();
    private final RTConfigStudioWidgets.StudioColorPickerState colorPicker = new RTConfigStudioWidgets.StudioColorPickerState();

    private int activeGame = Math.max(0, Math.min(3, RTConfigTweaksConfig.minigameDefaultGame)); // 0=Tetris,1=Pong,2=Flappy,3=Snake
    private boolean viewLeaderboard = false;
    private boolean viewThemes = false;
    private int editingCustomSlot = 0; // 0=bg, 1=accent, 2=secondary
    private long lastFrameMs = System.currentTimeMillis();

    // ---- Game 0: Tetris ----
    private final int[][] tetrisGrid = new int[TETRIS_ROWS][TETRIS_COLS]; // -1 empty, 0..6 type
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
    private float pongPaddleH = 54f;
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

    public RTConfigMinigameGui(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
        RTConfigMinigameTextures.ensureGenerated();
        resetTetris();
        resetPong(false);
        resetFlappy();
        resetSnake();
    }

    @Override
    public void initGui() {
        lastFrameMs = System.currentTimeMillis();
        RTConfigMinigameTextures.ensureGenerated();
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
            default: return RTConfigTheme.withAlpha(RTConfigTheme.bgCard(), 225);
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
                r++; // recheck same row index after shift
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
            pongSubMode = 2;
            resetPong(true);
        }

        boolean moveUpL = Keyboard.isKeyDown(Keyboard.KEY_W) || (pongSubMode != 1 && Keyboard.isKeyDown(Keyboard.KEY_UP));
        boolean moveDnL = Keyboard.isKeyDown(Keyboard.KEY_S) || (pongSubMode != 1 && Keyboard.isKeyDown(Keyboard.KEY_DOWN));
        float paddleSpeed = 275f;

        if (pongSubMode == 2 && net.isMpActive()) {
            // MP Client: sync guest paddle or host simulation
            if (moveUpL) pongLeftY -= paddleSpeed * dt;
            if (moveDnL) pongLeftY += paddleSpeed * dt;
            if (!moveUpL && !moveDnL && inBox(localX(mcMouseX()), localY(mcMouseY()), ARENA_X, ARENA_Y, ARENA_W, ARENA_H)) {
                float targetY = localMouseY - ARENA_Y;
                pongLeftY += (targetY - pongLeftY) * Math.min(1f, dt * 16f);
            }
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
                // Guest interpolates Host state smoothly!
                pongRightY += (net.getRemotePaddleY() - pongRightY) * Math.min(1f, dt * 18f);
                float ageSec = Math.min(0.15f, Math.max(0f, (System.currentTimeMillis() - net.getLastSyncPacketMs()) / 1000f));
                float extX = ARENA_W - (net.getNetBallX() + net.getNetBallVx() * ageSec); // mirror so guest sees self on left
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

        if (pongSubMode == 2) return; // Lobby view when not in match

        if (moveUpL) pongLeftY -= paddleSpeed * dt;
        if (moveDnL) pongLeftY += paddleSpeed * dt;
        if (pongSubMode == 0 && !moveUpL && !moveDnL && pongStarted) {
            if (localMouseY >= ARENA_Y && localMouseY <= ARENA_Y + ARENA_H) {
                float target = localMouseY - ARENA_Y;
                pongLeftY += (target - pongLeftY) * Math.min(1f, dt * 18f);
            }
        }
        pongLeftY = clampPaddle(pongLeftY);

        if (pongSubMode == 1) {
            // 2P Local right paddle: Up / Down arrows
            if (Keyboard.isKeyDown(Keyboard.KEY_UP)) pongRightY -= paddleSpeed * dt;
            if (Keyboard.isKeyDown(Keyboard.KEY_DOWN)) pongRightY += paddleSpeed * dt;
        } else if (pongStarted && !pongMatchOver) {
            // Bot AI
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
        if (pongTrail.size() > 7) pongTrail.remove(pongTrail.size() - 1);
    }

    private float clampPaddle(float y) {
        float half = pongPaddleH * 0.5f + 4f;
        return Math.max(half, Math.min(ARENA_H - half, y));
    }

    // ==================== Game 2: Flappy Bird Logic ====================
    private void resetFlappy() {
        flappyPipes.clear();
        flappyBirdY = ARENA_H * 0.46f;
        flappyBirdVel = 0f;
        flappyScore = 0;
        flappyStarted = false;
        flappyGameOver = false;
        flappyRecorded = false;
        flappySpawnTimer = 0.55f;
        flappyWingTimer = 0f;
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
        if (!flappyStarted || flappyGameOver) return;
        flappyGroundScroll = (flappyGroundScroll + 160f * dt) % 32f;
        flappyBirdVel += 670f * dt;
        flappyBirdY += flappyBirdVel * dt;

        float birdX = 128f;
        float birdR = 10f;
        if (flappyBirdY - birdR < 0f || flappyBirdY + birdR > ARENA_H - 12f) {
            endFlappy();
            return;
        }

        float speed = 165f + Math.min(95f, flappyScore * 2.5f);
        flappySpawnTimer += dt;
        float spawnInterval = Math.max(1.02f, 1.52f - flappyScore * 0.012f);
        if (flappySpawnTimer >= spawnInterval) {
            flappySpawnTimer = 0f;
            float gapH = Math.max(80f, 108f - flappyScore * 0.6f);
            float minCenter = gapH * 0.5f + 22f;
            float maxCenter = (ARENA_H - 12f) - gapH * 0.5f - 22f;
            float gapY = minCenter + rng.nextFloat() * Math.max(10f, maxCenter - minCenter);
            flappyPipes.add(new FlappyPipe(ARENA_W + 24f, gapY, gapH));
        }

        float pipeW = 38f;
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
            if (p.x + pipeW < -24f) flappyPipes.remove(i);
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
        if (mouseButton != 0) return;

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

        // Game Tabs (y=48, 4 tabs)
        float tabW = 104f;
        for (int i = 0; i < 4; i++) {
            float tx = 20f + i * (tabW + 6f);
            if (inBox(mx, my, tx, 48, tabW, 24)) {
                activeGame = i;
                viewLeaderboard = false;
                viewThemes = false;
                RTConfigTweaksConfig.minigameDefaultGame = i;
                RTConfigTweaksConfig.getInstance().save();
                RTConfigMinigameManager.playSound("gui.button.press", 1.1f);
                return;
            }
        }

        // Theme Customizer clicks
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

        // Bottom bar (y = PANEL_H - 36)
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

        // Per-game bottom controls
        if (activeGame == 0) {
            if (inBox(mx, my, 134, btnY, 124, 22)) {
                RTConfigTweaksConfig.minigameTetrisGhost = !RTConfigTweaksConfig.minigameTetrisGhost;
                RTConfigTweaksConfig.getInstance().save();
                return;
            }
        } else if (activeGame == 1) {
            for (int m = 0; m < 3; m++) {
                float px = 134f + m * 76f;
                if (inBox(mx, my, px, btnY, 72f, 22f)) {
                    pongSubMode = m;
                    if (m != 2 && RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
                        RTConfigMinigameNetwork.INSTANCE.leaveMatch();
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
        } else if (activeGame == 3) {
            if (inBox(mx, my, 134, btnY, 152, 22)) {
                RTConfigTweaksConfig.minigameSnakeWrapWalls = !RTConfigTweaksConfig.minigameSnakeWrapWalls;
                RTConfigTweaksConfig.getInstance().save();
                return;
            }
        }

        // Arena Clicks
        if (inBox(mx, my, ARENA_X, ARENA_Y, ARENA_W, ARENA_H)) {
            if (activeGame == 1) {
                if (pongSubMode == 2 && !RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
                    handlePongMpLobbyClick(mx, my);
                } else if (!pongStarted || pongMatchOver) {
                    resetPong(true);
                }
            } else if (activeGame == 2) {
                flapFlappy();
            }
        }
    }

    private void handlePongMpLobbyClick(int mx, int my) {
        RTConfigMinigameNetwork net = RTConfigMinigameNetwork.INSTANCE;
        String inviter = net.getIncomingInviter();
        if (!inviter.isEmpty()) {
            if (inBox(mx, my, ARENA_X + 160, ARENA_Y + 38, 100, 22)) {
                net.acceptIncomingInvite();
                return;
            }
            if (inBox(mx, my, ARENA_X + 270, ARENA_Y + 38, 100, 22)) {
                net.declineIncomingInvite();
                return;
            }
        }
        List<String> players = net.getOnlineOtherPlayers();
        float listTop = ARENA_Y + 78f;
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
            float cx = ARENA_X + 18f + col * 190f;
            float cy = ARENA_Y + 48f + row * 72f;
            if (inBox(mx, my, cx, cy, 178f, 62f)) {
                RTConfigTweaksConfig.minigameThemePreset = i;
                RTConfigTweaksConfig.getInstance().save();
                RTConfigMinigameManager.playSound("gui.button.press", 1.2f);
                return;
            }
        }

        // Custom 3 color swatches at bottom of theme panel
        float swY = ARENA_Y + 216f;
        for (int s = 0; s < 3; s++) {
            float sx = ARENA_X + 18f + s * 190f;
            if (inBox(mx, my, sx, swY, 178f, 44f)) {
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
        else if (activeGame == 1) resetPong(pongSubMode != 2);
        else if (activeGame == 2) resetFlappy();
        else resetSnake();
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
            mc.displayGuiScreen(parentScreen);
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

        final boolean ru = RTConfigI18n.isRussian();
        final float scale = uiScale();
        final float txOrigin = RTConfigStudioWidgets.computeStudioOriginX(this.width, PANEL_W, scale);
        final float tyOrigin = RTConfigStudioWidgets.computeStudioOriginY(this.height, PANEL_H, scale);
        final int mx = RTConfigStudioWidgets.toStudioMouse(mouseX, txOrigin, scale);
        final int my = RTConfigStudioWidgets.toStudioMouse(mouseY, tyOrigin, scale);

        if (!viewLeaderboard && !viewThemes) {
            if (activeGame == 0) stepTetris(dt);
            else if (activeGame == 1) stepPong(dt, my);
            else if (activeGame == 2) stepFlappy(dt);
            else stepSnake(dt);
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

            nvg.drawRoundedRect(vg, 0, 0, PANEL_W, PANEL_H, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 246), 14f);
            nvg.drawHollowRoundRect(vg, 0.5f, 0.5f, PANEL_W - 1f, PANEL_H - 1f, RTConfigTheme.withAlpha(RTConfigTheme.controlBorder(), 165), 14f, 1f);

            // Header
            nvg.drawSvg(vg, SVGs.BOX, 18f, 15f, 16f, 16f, themeAcc);
            nvg.drawText(vg, ru ? "RTConfig Аркада" : "RTConfig Arcade", 40f, 23f, RTConfigTheme.text100(), 13.5f, Fonts.SEMIBOLD);

            // Lobby badge OR Incoming Invite Pill
            String inviter = RTConfigMinigameNetwork.INSTANCE.getIncomingInviter();
            if (!inviter.isEmpty()) {
                nvg.drawText(vg, inviter + ":", 132f, 23f, 0xFF4BE277, 9.2f, Fonts.SEMIBOLD);
                RTConfigStudioWidgets.drawStudioButton(vg, 170f, 12f, 62f, 22f, 6f,
                        ru ? "Принять" : "Accept", 8.8f, Fonts.SEMIBOLD, true, inBox(mx, my, 170, 12, 62, 22),
                        0.4f, true, false);
                RTConfigStudioWidgets.drawStudioButton(vg, 236f, 12f, 62f, 22f, 6f,
                        ru ? "Откл." : "Decline", 8.8f, Fonts.SEMIBOLD, true, inBox(mx, my, 236, 12, 62, 22),
                        0.4f, false, true);
            } else {
                String badgeText = inLobby
                        ? (ru ? ("BEDWARS" + (lobbyHint.isEmpty() ? "" : " • " + lobbyHint)) : ("BEDWARS" + (lobbyHint.isEmpty() ? "" : " • " + lobbyHint)))
                        : (ru ? "СВОБОДНАЯ ИГРА" : "FREE PLAY");
                int badgeCol = inLobby ? 0xFFF5A623 : RTConfigTheme.text60();
                nvg.drawRoundedRect(vg, 152f, 13f, 132f, 20f, RTConfigTheme.withAlpha(badgeCol, 28), 6f);
                nvg.drawCenteredText(vg, badgeText, 218f, 23.5f, badgeCol, 8.6f, Fonts.SEMIBOLD);
            }

            // Header Action Buttons: SFX | Themes | Top | Close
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

            // 4 Game Tabs
            String[] tabLabels = ru
                    ? new String[]{"Тетрис", "Пинг-Понг", "Flappy Bird", "Змейка"}
                    : new String[]{"Tetris", "Ping-Pong", "Flappy Bird", "Snake"};
            float tabW = 104f;
            for (int i = 0; i < 4; i++) {
                float tx = 20f + i * (tabW + 6f);
                boolean hov = inBox(mx, my, tx, 48, tabW, 24);
                RTConfigStudioWidgets.drawStudioButton(vg, tx, 48, tabW, 24, 6f, tabLabels[i], 9.8f, Fonts.SEMIBOLD,
                        true, hov, RTConfigStudioWidgets.smoothHover("mg_tab_" + i, hov),
                        !viewLeaderboard && !viewThemes && activeGame == i, false);
            }

            // Score & Best header readout
            int curScore = activeGame == 0 ? tetrisScore
                    : (activeGame == 1 ? pongLeftScore * 100 : (activeGame == 2 ? flappyScore : snakeScore));
            int bestScore = activeGame == 0 ? Math.max(stats.bestTetris, tetrisScore)
                    : (activeGame == 1 ? stats.pongWins
                    : (activeGame == 2 ? Math.max(Math.max(stats.bestFlappy, stats.bestDash), flappyScore)
                    : Math.max(stats.bestSnake, snakeScore)));
            String scoreStr = activeGame == 1
                    ? ((ru ? "Побед: " : "Wins: ") + stats.pongWins + "  •  " + (ru ? "Серия: " : "Streak: ") + stats.bestPongStreak)
                    : ((ru ? "Счёт: " : "Score: ") + curScore + "   •   " + (ru ? "Рекорд: " : "Best: ") + bestScore);
            nvg.drawText(vg, scoreStr, 464f, 60.5f, RTConfigTheme.text85(), 9.6f, Fonts.SEMIBOLD);

            // Arena Shell
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, themeBg, 10f);
            nvg.drawHollowRoundRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H,
                    RTConfigTheme.withAlpha(themeAcc, 130), 10f, 1.15f);

            if (viewThemes) {
                drawThemesOverlay(nvg, vg, ru, themeAcc, themeSec, mx, my);
            } else if (viewLeaderboard) {
                drawLeaderboardOverlay(nvg, vg, ru, stats, themeAcc, themeSec);
            } else {
                if (activeGame == 0) drawTetrisArena(nvg, vg, ru, themeAcc, themeSec);
                else if (activeGame == 1) drawPongArena(nvg, vg, ru, themeAcc, themeSec, mx, my);
                else if (activeGame == 2) drawFlappyArena(nvg, vg, ru, themeAcc, themeSec);
                else drawSnakeArena(nvg, vg, ru, themeAcc, themeSec);
            }

            // Bottom Control Bar
            int btnY = PANEL_H - 36;
            boolean restartHov = inBox(mx, my, 20, btnY, 106, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, 20, btnY, 106, 22, 6f, ru ? "Заново (R)" : "Restart (R)", 9.6f, Fonts.SEMIBOLD,
                    true, restartHov, RTConfigStudioWidgets.smoothHover("mg_rst", restartHov), false, false);

            if (activeGame == 0) {
                boolean ghHov = inBox(mx, my, 134, btnY, 124, 22);
                RTConfigStudioWidgets.drawStudioButton(vg, 134, btnY, 124, 22, 6f,
                        (ru ? "Тень фигуры: " : "Ghost: ") + (RTConfigTweaksConfig.minigameTetrisGhost ? "ON" : "OFF"),
                        9.0f, Fonts.SEMIBOLD, true, ghHov, RTConfigStudioWidgets.smoothHover("mg_gh", ghHov),
                        RTConfigTweaksConfig.minigameTetrisGhost, false);
                nvg.drawText(vg, ru ? "A/D двигать • W поворот • Space сброс • C карман" : "A/D move • W rotate • Space drop • C hold",
                        266f, btnY + 11.5f, RTConfigTheme.text60(), 8.8f, Fonts.MEDIUM);
            } else if (activeGame == 1) {
                String[] modeLbls = ru ? new String[]{"vs Бот", "2 Игрока", "Онлайн MP"} : new String[]{"vs Bot", "2P Local", "Online MP"};
                for (int m = 0; m < 3; m++) {
                    float px = 134f + m * 76f;
                    boolean mh = inBox(mx, my, px, btnY, 72f, 22f);
                    RTConfigStudioWidgets.drawStudioButton(vg, px, btnY, 72f, 22f, 6f, modeLbls[m], 9.0f, Fonts.SEMIBOLD,
                            true, mh, RTConfigStudioWidgets.smoothHover("mg_pm_" + m, mh), pongSubMode == m, false);
                }
                if (pongSubMode == 0) {
                    String[] diffs = ru ? new String[]{"Лёгкий", "Средний", "Сложный"} : new String[]{"Easy", "Medium", "Hard"};
                    String dStr = (ru ? "Бот: " : "Bot: ") + diffs[Math.max(0, Math.min(2, RTConfigTweaksConfig.minigamePongDifficulty))];
                    boolean dh = inBox(mx, my, 370, btnY, 118, 22);
                    RTConfigStudioWidgets.drawStudioButton(vg, 370, btnY, 118, 22, 6f, dStr, 9.0f, Fonts.SEMIBOLD,
                            true, dh, RTConfigStudioWidgets.smoothHover("mg_pd", dh), false, false);
                } else if (pongSubMode == 1) {
                    nvg.drawText(vg, "P1: W / S   •   P2: ↑ / ↓", 372f, btnY + 11.5f, RTConfigTheme.text70(), 9.2f, Fonts.SEMIBOLD);
                } else if (RTConfigMinigameNetwork.INSTANCE.isMpActive()) {
                    boolean lvh = inBox(mx, my, 370, btnY, 118, 22);
                    RTConfigStudioWidgets.drawStudioButton(vg, 370, btnY, 118, 22, 6f,
                            ru ? "Выйти из MP" : "Leave Match", 9.0f, Fonts.SEMIBOLD, true, lvh,
                            RTConfigStudioWidgets.smoothHover("mg_plv", lvh), false, true);
                }
            } else if (activeGame == 2) {
                nvg.drawText(vg, ru ? "Пробел / ЛКМ / W — взмах крыльями" : "Space / LMB / W to Flap", 142f, btnY + 11.5f, RTConfigTheme.text70(), 9.5f, Fonts.MEDIUM);
            } else {
                boolean wrapHov = inBox(mx, my, 134, btnY, 152, 22);
                String wrapTxt = (ru ? "Сквозь стены: " : "Wrap Walls: ") + (RTConfigTweaksConfig.minigameSnakeWrapWalls ? (ru ? "ВКЛ" : "ON") : (ru ? "ВЫКЛ" : "OFF"));
                RTConfigStudioWidgets.drawStudioButton(vg, 134, btnY, 152, 22, 6f, wrapTxt, 9.0f, Fonts.SEMIBOLD,
                        true, wrapHov, RTConfigStudioWidgets.smoothHover("mg_wrap", wrapHov), RTConfigTweaksConfig.minigameSnakeWrapWalls, false);
                nvg.drawText(vg, "WASD / ↑↓←→ • P " + (ru ? "Пауза" : "Pause"), 296f, btnY + 11.5f, RTConfigTheme.text60(), 9.0f, Fonts.MEDIUM);
            }

            boolean retHov = inBox(mx, my, PANEL_W - 114, btnY, 94, 22);
            RTConfigStudioWidgets.drawStudioButton(vg, PANEL_W - 114, btnY, 94, 22, 6f, ru ? "В игру" : "Return", 9.6f, Fonts.SEMIBOLD,
                    true, retHov, RTConfigStudioWidgets.smoothHover("mg_ret", retHov), true, false);

            if (colorPicker.open) {
                colorPicker.draw(vg, mx, my, false);
            }
            nvg.resetTransform(vg);
        });
    }

    // ==================== Sub-Renderers ====================
    private void drawTetrisTile(NanoVGHelper nvg, long vg, int type, float x, float y, float sz, float alpha) {
        String tex = RTConfigMinigameTextures.getPath("tetris_" + (Math.max(0, Math.min(6, type))) + "_v1.png");
        if (tex != null) {
            nvg.drawFileImage(vg, "mg_tet_" + type, tex, x + 0.5f, y + 0.5f, sz - 1f, sz - 1f, 2.5f, alpha, 64);
        } else {
            int c = TETRIS_FALLBACK_COLORS[Math.max(0, Math.min(6, type))];
            nvg.drawRoundedRect(vg, x + 0.6f, y + 0.6f, sz - 1.2f, sz - 1.2f, RTConfigTheme.withAlpha(c, Math.round(alpha * 255)), 2.5f);
        }
    }

    private void drawMiniPieceBox(NanoVGHelper nvg, long vg, float bx, float by, int type) {
        if (type < 0 || type > 6) return;
        int[][] shape = TETROMINOES[type][0];
        float cSz = 11f;
        for (int[] b : shape) {
            drawTetrisTile(nvg, vg, type, bx + b[0] * cSz, by + b[1] * cSz, cSz, 1.0f);
        }
    }

    private void drawTetrisArena(NanoVGHelper nvg, long vg, boolean ru, int acc, int sec) {
        float boardW = TETRIS_COLS * TETRIS_CELL;
        float boardH = TETRIS_ROWS * TETRIS_CELL;
        float bx = ARENA_X + (ARENA_W - boardW) * 0.5f;
        float by = ARENA_Y + (ARENA_H - boardH) * 0.5f;

        // Board well + subtle grid
        nvg.drawRoundedRect(vg, bx - 4f, by - 4f, boardW + 8f, boardH + 8f, 0xCC07070D, 6f);
        nvg.drawHollowRoundRect(vg, bx - 4f, by - 4f, boardW + 8f, boardH + 8f, RTConfigTheme.withAlpha(acc, 180), 6f, 1.2f);
        for (int c = 1; c < TETRIS_COLS; c++) {
            nvg.drawLine(vg, bx + c * TETRIS_CELL, by, bx + c * TETRIS_CELL, by + boardH, 0.6f, 0x10FFFFFF);
        }
        for (int r = 1; r < TETRIS_ROWS; r++) {
            nvg.drawLine(vg, bx, by + r * TETRIS_CELL, bx + boardW, by + r * TETRIS_CELL, 0.6f, 0x10FFFFFF);
        }

        // Left HOLD card
        float leftCardX = bx - 118f;
        RTConfigStudioWidgets.drawStudioCard(vg, leftCardX, by, 100f, 86f, 8f, 0xAA0C0D15, RTConfigTheme.controlBorder());
        nvg.drawText(vg, ru ? "КАРМАН (C)" : "HOLD (C)", leftCardX + 10f, by + 15f, RTConfigTheme.text70(), 8.8f, Fonts.SEMIBOLD);
        if (holdType >= 0) {
            drawMiniPieceBox(nvg, vg, leftCardX + 26f, by + 32f, holdType);
        }

        // Left stats card
        RTConfigStudioWidgets.drawStudioCard(vg, leftCardX, by + 98f, 100f, 108f, 8f, 0xAA0C0D15, RTConfigTheme.controlBorder());
        nvg.drawText(vg, ru ? "УРОВЕНЬ" : "LEVEL", leftCardX + 10f, by + 116f, RTConfigTheme.text60(), 8.5f, Fonts.MEDIUM);
        nvg.drawText(vg, String.valueOf(tetrisLevel), leftCardX + 10f, by + 132f, acc, 15f, Fonts.BOLD);
        nvg.drawText(vg, ru ? "ЛИНИИ" : "LINES", leftCardX + 10f, by + 156f, RTConfigTheme.text60(), 8.5f, Fonts.MEDIUM);
        nvg.drawText(vg, String.valueOf(tetrisLines), leftCardX + 10f, by + 172f, sec, 14f, Fonts.BOLD);

        // Right NEXT card
        float rightCardX = bx + boardW + 18f;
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
                    drawTetrisTile(nvg, vg, t, bx + c * TETRIS_CELL, by + r * TETRIS_CELL, TETRIS_CELL, 1.0f);
                }
            }
        }

        // Ghost piece
        if (!tetrisGameOver && RTConfigTweaksConfig.minigameTetrisGhost) {
            int ghostY = curY;
            while (canPlacePiece(curType, curRot, curX, ghostY + 1)) ghostY++;
            if (ghostY > curY) {
                int[][] shape = TETROMINOES[curType][curRot & 3];
                for (int[] b : shape) {
                    float gx = bx + (curX + b[0]) * TETRIS_CELL;
                    float gy = by + (ghostY + b[1]) * TETRIS_CELL;
                    nvg.drawHollowRoundRect(vg, gx + 1f, gy + 1f, TETRIS_CELL - 2f, TETRIS_CELL - 2f,
                            RTConfigTheme.withAlpha(TETRIS_FALLBACK_COLORS[curType], 165), 2f, 1.1f);
                }
            }
        }

        // Active piece
        if (!tetrisGameOver) {
            int[][] shape = TETROMINOES[curType][curRot & 3];
            for (int[] b : shape) {
                drawTetrisTile(nvg, vg, curType, bx + (curX + b[0]) * TETRIS_CELL, by + (curY + b[1]) * TETRIS_CELL, TETRIS_CELL, 1.0f);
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
            // Online Multiplayer Challenge Lobby
            nvg.drawText(vg, ru ? "Пинг-Понг Онлайн (выберите игрока с RTConfig на сервере):"
                    : "Ping-Pong Online MP (invite any online RTConfig player):",
                    ARENA_X + 18f, ARENA_Y + 20f, RTConfigTheme.text90(), 10.5f, Fonts.SEMIBOLD);

            String inv = net.getIncomingInviter();
            if (!inv.isEmpty()) {
                RTConfigStudioWidgets.drawStudioCard(vg, ARENA_X + 18f, ARENA_Y + 32f, ARENA_W - 36f, 34f, 8f,
                        RTConfigTheme.blend(RTConfigTheme.bgCard(), 0xFF4BE277, 0.22f), 0xFF4BE277);
                nvg.drawText(vg, inv + (ru ? " зовёт играть!" : " challenged you!"), ARENA_X + 30f, ARENA_Y + 50f, 0xFFFFFFFF, 10.2f, Fonts.SEMIBOLD);
                RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + 160f, ARENA_Y + 38f, 100f, 22f, 6f,
                        ru ? "Принять" : "Accept", 9.2f, Fonts.SEMIBOLD, true, inBox(mx, my, ARENA_X + 160, ARENA_Y + 38, 100, 22), 0.5f, true, false);
                RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + 270f, ARENA_Y + 38f, 100f, 22f, 6f,
                        ru ? "Отклонить" : "Decline", 9.2f, Fonts.SEMIBOLD, true, inBox(mx, my, ARENA_X + 270, ARENA_Y + 38, 100, 22), 0.5f, false, true);
            } else {
                String outTarget = net.getOutgoingInviteTarget();
                if (!outTarget.isEmpty()) {
                    nvg.drawText(vg, (ru ? "Ожидаем ответ от " : "Waiting for ") + outTarget + "...",
                            ARENA_X + 18f, ARENA_Y + 50f, sec, 10f, Fonts.MEDIUM);
                } else {
                    nvg.drawText(vg, ru ? "Работает на LAN/Forge-серверах; для игры вдвоём без сервера есть вкладка «2 Игрока»."
                            : "Works over LAN/Forge servers; use '2P Local' anytime without a server plugin.",
                            ARENA_X + 18f, ARENA_Y + 50f, RTConfigTheme.text60(), 9.0f, Fonts.REGULAR);
                }
            }

            List<String> players = net.getOnlineOtherPlayers();
            if (players.isEmpty()) {
                nvg.drawCenteredText(vg, ru ? "Других игроков онлайн сейчас нет" : "No other online players found",
                        ARENA_X + ARENA_W * 0.5f, ARENA_Y + 170f, RTConfigTheme.text60(), 11.5f, Fonts.MEDIUM);
            } else {
                float listTop = ARENA_Y + 78f;
                for (int i = 0; i < 6; i++) {
                    int idx = pongMpRosterScroll + i;
                    if (idx >= players.size()) break;
                    String pName = players.get(idx);
                    float ry = listTop + i * 32f;
                    RTConfigStudioWidgets.drawStudioCard(vg, ARENA_X + 18f, ry, ARENA_W - 36f, 28f, 7f,
                            RTConfigTheme.controlNormal(), RTConfigTheme.controlBorder());
                    nvg.drawText(vg, pName, ARENA_X + 30f, ry + 15f, RTConfigTheme.text100(), 10.2f, Fonts.SEMIBOLD);
                    boolean invH = inBox(mx, my, ARENA_X + ARENA_W - 140f, ry + 3f, 96f, 22f);
                    RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + ARENA_W - 140f, ry + 3f, 96f, 22f, 6f,
                            ru ? "Пригласить" : "Invite", 9.2f, Fonts.SEMIBOLD, true, invH,
                            RTConfigStudioWidgets.smoothHover("mg_pinv_" + i, invH), true, false);
                }
            }
            return;
        }

        // Court divider
        float cx = ARENA_X + ARENA_W * 0.5f;
        for (float dy = 10f; dy < ARENA_H - 12f; dy += 16f) {
            nvg.drawRoundedRect(vg, cx - 1.5f, ARENA_Y + dy, 3f, 9f, RTConfigTheme.withAlpha(0xFFFFFFFF, 45), 1.5f);
        }

        // Player scores
        nvg.drawCenteredText(vg, String.valueOf(pongLeftScore), cx - 44f, ARENA_Y + 34f, acc, 26f, Fonts.BOLD);
        nvg.drawCenteredText(vg, String.valueOf(pongRightScore), cx + 44f, ARENA_Y + 34f, sec, 26f, Fonts.BOLD);
        if (pongSubMode == 2 && net.isMpActive()) {
            nvg.drawCenteredText(vg, "vs " + net.getOpponentName(), cx, ARENA_Y + 14f, RTConfigTheme.text60(), 9.0f, Fonts.MEDIUM);
        }

        // Textured Paddles
        String padTex = RTConfigMinigameTextures.getPath("pong_paddle_v1.png");
        float lpX = ARENA_X + 24f;
        float rpX = ARENA_X + ARENA_W - 24f - pongPaddleW;
        if (padTex != null) {
            nvg.drawFileImage(vg, "mg_ppad_l", padTex, lpX, ARENA_Y + pongLeftY - pongPaddleH * 0.5f, pongPaddleW, pongPaddleH, 4f, 1.0f, 96);
            nvg.drawFileImage(vg, "mg_ppad_r", padTex, rpX, ARENA_Y + pongRightY - pongPaddleH * 0.5f, pongPaddleW, pongPaddleH, 4f, 1.0f, 96);
        }
        nvg.drawHollowRoundRect(vg, lpX, ARENA_Y + pongLeftY - pongPaddleH * 0.5f, pongPaddleW, pongPaddleH, acc, 4f, 1.5f);
        nvg.drawHollowRoundRect(vg, rpX, ARENA_Y + pongRightY - pongPaddleH * 0.5f, pongPaddleW, pongPaddleH, sec, 4f, 1.5f);

        // Motion trail
        for (int i = pongTrail.size() - 1; i >= 0; i--) {
            float[] t = pongTrail.get(i);
            float alpha = Math.max(0.08f, (1f - i / 8f) * 0.35f);
            float tr = 6.5f * (1f - i * 0.09f);
            nvg.drawCircle(vg, ARENA_X + t[0], ARENA_Y + t[1], tr, RTConfigTheme.withAlpha(sec, Math.round(alpha * 255)));
        }

        // Textured Ball
        String ballTex = RTConfigMinigameTextures.getPath("pong_ball_v1.png");
        float bx = ARENA_X + pongBallX;
        float by = ARENA_Y + pongBallY;
        nvg.drawCircle(vg, bx, by, 10f, RTConfigTheme.withAlpha(acc, 60));
        if (ballTex != null) {
            nvg.drawFileImage(vg, "mg_pball", ballTex, bx - 7.5f, by - 7.5f, 15f, 15f, 7.5f, 1.0f, 48);
        } else {
            nvg.drawCircle(vg, bx, by, 7f, 0xFFFFFFFF);
        }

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
        // Parallax sky stars/dots + floor track
        for (int i = 0; i < 8; i++) {
            float px = ARENA_X + ((i * 82f - flappyGroundScroll * 0.6f + ARENA_W * 2f) % ARENA_W);
            float py = ARENA_Y + 26f + (i * 23) % 78;
            nvg.drawCircle(vg, px, py, 2.2f, RTConfigTheme.withAlpha(sec, 70));
        }

        String pipeTex = RTConfigMinigameTextures.getPath("flappy_pipe_v1.png");
        String capTex = RTConfigMinigameTextures.getPath("flappy_cap_v1.png");

        for (FlappyPipe p : flappyPipes) {
            float px = ARENA_X + p.x;
            float gapTop = p.gapY - p.gapH * 0.5f;
            float gapBot = p.gapY + p.gapH * 0.5f;
            if (px + 42f < ARENA_X || px - 4f > ARENA_X + ARENA_W) continue;
            float clampedX = Math.max(ARENA_X + 2f, px);
            float clampedR = Math.min(ARENA_X + ARENA_W - 2f, px + 38f);
            float drawW = clampedR - clampedX;
            if (drawW <= 2f) continue;

            if (gapTop > 2f) {
                if (pipeTex != null) {
                    nvg.drawFileImage(vg, "mg_fpipe", pipeTex, clampedX, ARENA_Y + 2f, drawW, gapTop - 2f, 2f, 1.0f, 128);
                } else {
                    nvg.drawRoundedRect(vg, clampedX, ARENA_Y + 2f, drawW, gapTop - 2f, RTConfigTheme.withAlpha(acc, 200), 4f);
                }
                if (capTex != null && gapTop > 16f && drawW >= 18f) {
                    nvg.drawFileImage(vg, "mg_fcap", capTex, clampedX - 2f, ARENA_Y + gapTop - 14f, drawW + 4f, 14f, 2f, 1.0f, 96);
                }
            }
            float botH = (ARENA_H - 12f) - gapBot;
            if (botH > 2f) {
                if (pipeTex != null) {
                    nvg.drawFileImage(vg, "mg_fpipe", pipeTex, clampedX, ARENA_Y + gapBot, drawW, botH, 2f, 1.0f, 128);
                } else {
                    nvg.drawRoundedRect(vg, clampedX, ARENA_Y + gapBot, drawW, botH, RTConfigTheme.withAlpha(acc, 200), 4f);
                }
                if (capTex != null && botH > 16f && drawW >= 18f) {
                    nvg.drawFileImage(vg, "mg_fcap", capTex, clampedX - 2f, ARENA_Y + gapBot, drawW + 4f, 14f, 2f, 1.0f, 96);
                }
            }
        }

        // Scrolling ground strip
        nvg.drawRoundedRect(vg, ARENA_X + 2f, ARENA_Y + ARENA_H - 12f, ARENA_W - 4f, 10f, RTConfigTheme.withAlpha(acc, 95), 3f);

        // Bird Sprite with wing animation & velocity tilt
        float birdX = ARENA_X + 128f;
        float birdY = ARENA_Y + flappyBirdY;
        boolean wingUp = flappyBirdVel < 40f || ((int) (flappyWingTimer * 8f) % 2 == 0);
        String birdTex = RTConfigMinigameTextures.getPath(wingUp ? "flappy_bird_up_v1.png" : "flappy_bird_down_v1.png");
        if (birdTex != null) {
            float tiltRad = Math.max(-0.45f, Math.min(0.65f, flappyBirdVel / 420f));
            nvg.translate(vg, birdX, birdY);
            nvg.rotate(vg, tiltRad);
            nvg.drawFileImage(vg, wingUp ? "mg_fbird_u" : "mg_fbird_d", birdTex, -15f, -15f, 30f, 30f, 4f, 1.0f, 64);
            nvg.rotate(vg, -tiltRad);
            nvg.translate(vg, -birdX, -birdY);
        } else {
            nvg.drawCircle(vg, birdX, birdY, 11f, sec);
        }

        if (!flappyStarted) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0x7008090D, 10f);
            nvg.drawCenteredText(vg, ru ? "Нажмите ПРОБЕЛ или ЛКМ для старта" : "Press SPACE or Click to Fly",
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + ARENA_H * 0.5f, 0xFFFFFFFF, 13f, Fonts.SEMIBOLD);
        } else if (flappyGameOver) {
            nvg.drawRoundedRect(vg, ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 0xB809090D, 10f);
            nvg.drawCenteredText(vg, ru ? "СТОЛКНОВЕНИЕ!" : "CRASHED!", ARENA_X + ARENA_W * 0.5f, ARENA_Y + 122f, 0xFFFF5A68, 17f, Fonts.BOLD);
            nvg.drawCenteredText(vg, (ru ? "Пройдено труб: " : "Cleared: ") + flappyScore + "  •  " + (ru ? "Клик / Пробел" : "Click / Space to retry"),
                    ARENA_X + ARENA_W * 0.5f, ARENA_Y + 150f, RTConfigTheme.text85(), 11f, Fonts.MEDIUM);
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

        // Textured Apple / Golden Apple
        float fx = offX + foodX * SNAKE_CELL;
        float fy = offY + foodY * SNAKE_CELL;
        String appleTex = RTConfigMinigameTextures.getPath(foodGold ? "snake_gold_v1.png" : "snake_apple_v1.png");
        nvg.drawCircle(vg, fx + SNAKE_CELL * 0.5f, fy + SNAKE_CELL * 0.5f, 9f,
                RTConfigTheme.withAlpha(foodGold ? 0xFFFFC838 : 0xFFE84855, 65));
        if (appleTex != null) {
            nvg.drawFileImage(vg, foodGold ? "mg_agold" : "mg_ared", appleTex, fx + 1f, fy + 1f, SNAKE_CELL - 2f, SNAKE_CELL - 2f, 2f, 1.0f, 64);
        } else {
            nvg.drawCircle(vg, fx + SNAKE_CELL * 0.5f, fy + SNAKE_CELL * 0.5f, 6.2f, foodGold ? 0xFFFFC838 : 0xFFE84855);
        }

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

    private void drawLeaderboardOverlay(NanoVGHelper nvg, long vg, boolean ru, RTConfigMinigameManager.MinigameStats stats, int acc, int sec) {
        nvg.drawText(vg, ru ? "Таблица лидеров и статистика" : "Arcade Leaderboard & Records",
                ARENA_X + 18f, ARENA_Y + 22f, RTConfigTheme.text100(), 12.5f, Fonts.SEMIBOLD);

        RTConfigStudioWidgets.drawStudioButton(vg, ARENA_X + ARENA_W - 104f, ARENA_Y + 12f, 90f, 22f, 6f,
                ru ? "Назад к игре" : "Back to Game", 9.0f, Fonts.SEMIBOLD, true, false, 0f, true, false);

        String[] titles = {"Tetris", "Ping-Pong", "Flappy Bird", "Snake"};
        String[] vals = {
                String.valueOf(stats.bestTetris),
                stats.pongWins + "W / " + stats.pongLosses + "L",
                String.valueOf(Math.max(stats.bestFlappy, stats.bestDash)),
                String.valueOf(stats.bestSnake)
        };
        for (int i = 0; i < 4; i++) {
            float cx = ARENA_X + 18f + i * 141f;
            RTConfigStudioWidgets.drawStudioCard(vg, cx, ARENA_Y + 42f, 133f, 52f, 8f, RTConfigTheme.controlNormal(), RTConfigTheme.controlBorder());
            nvg.drawText(vg, titles[i], cx + 10f, ARENA_Y + 57f, RTConfigTheme.text70(), 9.2f, Fonts.MEDIUM);
            nvg.drawText(vg, vals[i], cx + 10f, ARENA_Y + 78f, i % 2 == 0 ? acc : sec, 14f, Fonts.BOLD);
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
        nvg.drawText(vg, ru ? "Цветовая тема и настройка элементов:" : "Arcade Color Theme & Element Customizer:",
                ARENA_X + 18f, ARENA_Y + 22f, RTConfigTheme.text100(), 12.2f, Fonts.SEMIBOLD);

        String[] names = ru
                ? new String[]{"Тема RTConfig", "Кибер-Неон", "Retro GameBoy", "Багровая Арена", "Закат Аркада", "Своя тема"}
                : new String[]{"RTConfig Theme", "Cyber Neon", "Retro GameBoy", "Crimson Arena", "Sunset Arcade", "Custom Colors"};
        int[] prevBg = {RTConfigTheme.bgCard(), 0xFF0C0918, 0xFF1A2818, 0xFF170B10, 0xFF151023, resolveThemeBg()};
        int[] prevAc = {RTConfigTheme.accent(), 0xFF00E8FF, 0xFF8BAC0F, 0xFFFF3A5C, 0xFFFF7A45, resolveThemeAccent()};
        int[] prevSc = {RTConfigTheme.accentLight(), 0xFFFF3EB5, 0xFFBBCF32, 0xFFFFBA38, 0xFFFFD148, resolveThemeSecondary()};

        for (int i = 0; i < 6; i++) {
            int col = i % 3;
            int row = i / 3;
            float cx = ARENA_X + 18f + col * 190f;
            float cy = ARENA_Y + 48f + row * 72f;
            boolean sel = RTConfigTweaksConfig.minigameThemePreset == i;
            boolean hov = inBox(mx, my, cx, cy, 178f, 62f);
            RTConfigStudioWidgets.drawStudioCard(vg, cx, cy, 178f, 62f, 8f,
                    sel ? RTConfigTheme.blend(RTConfigTheme.controlNormal(), prevAc[i], 0.25f) : (hov ? RTConfigTheme.controlHover() : RTConfigTheme.controlNormal()),
                    sel ? prevAc[i] : RTConfigTheme.controlBorder());
            nvg.drawText(vg, names[i], cx + 10f, cy + 16f, RTConfigTheme.text100(), 10.0f, Fonts.SEMIBOLD);
            nvg.drawRoundedRect(vg, cx + 10f, cy + 30f, 34f, 18f, prevBg[i] | 0xFF000000, 4f);
            nvg.drawRoundedRect(vg, cx + 50f, cy + 30f, 34f, 18f, prevAc[i] | 0xFF000000, 4f);
            nvg.drawRoundedRect(vg, cx + 90f, cy + 30f, 34f, 18f, prevSc[i] | 0xFF000000, 4f);
            nvg.drawHollowRoundRect(vg, cx + 10f, cy + 30f, 34f, 18f, 0x55FFFFFF, 4f, 0.8f);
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
            float sx = ARENA_X + 18f + s * 190f;
            boolean hov = inBox(mx, my, sx, swY, 178f, 44f);
            RTConfigStudioWidgets.drawStudioCard(vg, sx, swY, 178f, 44f, 8f,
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
