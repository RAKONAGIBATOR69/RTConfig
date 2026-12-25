package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.internal.config.RTConfigTweaksConfig;
import cc.polyfrost.oneconfig.internal.gui.RTConfigMinigameGui;
import cc.polyfrost.oneconfig.internal.gui.RTConfigStudioWidgets;
import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.internal.theme.RTConfigTheme;
import cc.polyfrost.oneconfig.utils.Notifications;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runtime controller for the RTConfig Arcade Mini-Game:
 * - Detects Bedwars pre-game waiting lobbies & countdowns (Scoreboard + BossBar + Chat)
 * - Offers a clean prompt pill and optional auto-open while waiting for the match
 * - Auto-closes cleanly when the Bedwars match starts so players never AFK
 * - Persists high scores in OneConfig/rtconfig_minigame.json
 */
public final class RTConfigMinigameManager {
    public static final RTConfigMinigameManager INSTANCE = new RTConfigMinigameManager();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern COUNTDOWN_SEC_PATTERN = Pattern.compile("(\\d+)\\s*(?:s|sec|сек|с\\b)", Pattern.CASE_INSENSITIVE);

    public static final class LeaderboardEntry {
        public String game = "Tetris";
        public int score = 0;
        public String detail = "";
        public long timestampMs = 0L;
    }

    public static final class MinigameStats {
        public int bestTetris = 0;
        public int bestPongStreak = 0;
        public int pongWins = 0;
        public int pongLosses = 0;
        public int bestFlappy = 0;
        public int bestSnake = 0;
        public int bestDash = 0;
        public int bestMinesweeperSec = 0;
        public int minesweeperWins = 0;
        public int totalPlayed = 0;
        public java.util.List<LeaderboardEntry> leaderboard = new java.util.ArrayList<>();
    }

    private MinigameStats stats = new MinigameStats();
    private boolean initialized = false;
    private boolean openKeyWasDown = false;
    private int scanTickCounter = 0;

    private volatile boolean inBedwarsWaitingLobby = false;
    private volatile String lobbyStatusHint = "";
    private long lastLobbyChatHintMs = 0L;
    private boolean autoOpenedForCurrentLobby = false;
    private String lastLobbyKey = "";

    private RTConfigMinigameManager() {
    }

    public void init() {
        if (initialized) return;
        initialized = true;
        loadStats();
        MinecraftForge.EVENT_BUS.register(this);
    }

    public MinigameStats getStats() {
        if (stats.leaderboard == null) {
            stats.leaderboard = new java.util.ArrayList<>();
        }
        return stats;
    }

    public boolean isInBedwarsWaitingLobby() {
        return inBedwarsWaitingLobby;
    }

    public String getLobbyStatusHint() {
        return lobbyStatusHint;
    }

    public static void playSound(String soundName, float pitch) {
        if (!RTConfigTweaksConfig.minigameSoundsEnabled) return;
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.getSoundHandler() != null && soundName != null && !soundName.isEmpty()) {
                mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation(soundName), pitch));
            }
        } catch (Throwable ignored) {
        }
    }

    public void recordGameScore(int gameMode, int score) {
        recordGameScore(gameMode, score, "");
    }

    public synchronized void recordGameScore(int gameMode, int score, String detail) {
        stats.totalPlayed++;
        String gameName;
        if (gameMode == 0) {
            gameName = "Tetris";
            if (score > stats.bestTetris) stats.bestTetris = score;
        } else if (gameMode == 1) {
            gameName = "Ping-Pong";
            if (score > stats.bestPongStreak) stats.bestPongStreak = score;
        } else if (gameMode == 2) {
            gameName = "Flappy Bird";
            if (score > stats.bestFlappy) stats.bestFlappy = score;
            if (score > stats.bestDash) stats.bestDash = score;
        } else {
            gameName = "Snake";
            if (score > stats.bestSnake) stats.bestSnake = score;
        }

        if (score > 0) {
            if (stats.leaderboard == null) stats.leaderboard = new java.util.ArrayList<>();
            LeaderboardEntry entry = new LeaderboardEntry();
            entry.game = gameName;
            entry.score = score;
            entry.detail = detail == null ? "" : detail;
            entry.timestampMs = System.currentTimeMillis();
            stats.leaderboard.add(entry);
            java.util.Collections.sort(stats.leaderboard, (a, b) -> Integer.compare(b.score, a.score));
            while (stats.leaderboard.size() > 16) {
                stats.leaderboard.remove(stats.leaderboard.size() - 1);
            }
        }
        saveStats();
    }

    public synchronized void recordPongMatch(boolean playerWon, int pointsScored, String vsLabel) {
        stats.totalPlayed++;
        if (playerWon) {
            stats.pongWins++;
            stats.bestPongStreak++;
        } else {
            stats.pongLosses++;
            stats.bestPongStreak = 0;
        }
        if (pointsScored > 0) {
            if (stats.leaderboard == null) stats.leaderboard = new java.util.ArrayList<>();
            LeaderboardEntry entry = new LeaderboardEntry();
            entry.game = "Ping-Pong";
            entry.score = pointsScored;
            entry.detail = (playerWon ? "WIN " : "LOSS ") + (vsLabel == null ? "" : vsLabel);
            entry.timestampMs = System.currentTimeMillis();
            stats.leaderboard.add(entry);
            java.util.Collections.sort(stats.leaderboard, (a, b) -> Integer.compare(b.score, a.score));
            while (stats.leaderboard.size() > 16) {
                stats.leaderboard.remove(stats.leaderboard.size() - 1);
            }
        }
        saveStats();
    }

    public synchronized void recordMinesweeperWin(int elapsedSec, int difficulty) {
        stats.totalPlayed++;
        stats.minesweeperWins++;
        int cleanSec = Math.max(1, elapsedSec);
        if (stats.bestMinesweeperSec <= 0 || cleanSec < stats.bestMinesweeperSec) {
            stats.bestMinesweeperSec = cleanSec;
        }
        String diffLbl = difficulty == 0 ? "9x9" : (difficulty == 2 ? "22x12" : "16x10");
        int basePts = difficulty == 0 ? 400 : (difficulty == 2 ? 1400 : 850);
        int computedScore = Math.max(100, basePts - cleanSec * 3);
        if (stats.leaderboard == null) stats.leaderboard = new java.util.ArrayList<>();
        LeaderboardEntry entry = new LeaderboardEntry();
        entry.game = "Minesweeper";
        entry.score = computedScore;
        entry.detail = diffLbl + " (" + cleanSec + "s)";
        entry.timestampMs = System.currentTimeMillis();
        stats.leaderboard.add(entry);
        java.util.Collections.sort(stats.leaderboard, (a, b) -> Integer.compare(b.score, a.score));
        while (stats.leaderboard.size() > 16) {
            stats.leaderboard.remove(stats.leaderboard.size() - 1);
        }
        saveStats();
    }

    public synchronized void recordMinesweeperLoss() {
        stats.totalPlayed++;
        saveStats();
    }

    public void openMinigameGui() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        mc.displayGuiScreen(new RTConfigMinigameGui(mc.currentScreen));
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) {
            resetLobbyState();
            openKeyWasDown = false;
            return;
        }

        if (!RTConfigTweaksConfig.isMinigameActive()) {
            openKeyWasDown = false;
            inBedwarsWaitingLobby = false;
            return;
        }

        boolean keyDown = RTConfigTweaks.isBindPressed(RTConfigTweaksConfig.minigameOpenKeyBind);
        if (keyDown && !openKeyWasDown) {
            if (mc.currentScreen instanceof RTConfigMinigameGui) {
                mc.displayGuiScreen(null);
            } else if (mc.currentScreen == null) {
                mc.displayGuiScreen(new RTConfigMinigameGui(null));
            }
        }
        openKeyWasDown = keyDown;

        scanTickCounter++;
        if (scanTickCounter >= 8) {
            scanTickCounter = 0;
            scanBedwarsLobbyState(mc);
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (event == null || event.message == null) return;
        if (!RTConfigTweaksConfig.isMinigameActive() || !RTConfigTweaksConfig.minigameLobbyDetect) return;
        String clean = stripFormatting(event.message.getUnformattedText());
        if (clean.isEmpty()) return;
        String low = clean.toLowerCase(Locale.ENGLISH);

        if (isMatchStartedText(low)) {
            onMatchStartedDetected();
            return;
        }

        if (isWaitingLobbyText(low) && !low.contains(":")) {
            lastLobbyChatHintMs = System.currentTimeMillis();
            Matcher m = COUNTDOWN_SEC_PATTERN.matcher(low);
            if (m.find()) {
                lobbyStatusHint = m.group(1) + "s";
            }
            if (!inBedwarsWaitingLobby) {
                enterWaitingLobby();
            }
        }
    }

    @SubscribeEvent
    public void onOverlayPost(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        if (!inBedwarsWaitingLobby) return;
        if (!RTConfigTweaksConfig.isMinigameActive() || !RTConfigTweaksConfig.minigameLobbyDetect || !RTConfigTweaksConfig.minigameLobbyPrompt) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.currentScreen != null || mc.gameSettings.showDebugInfo) {
            return;
        }

        ScaledResolution res = event.resolution;
        FontRenderer fr = mc.fontRendererObj;
        if (res == null || fr == null) return;

        boolean ru = RTConfigI18n.isRussian();
        String keyName = RTConfigTweaks.formatKeyCode(getPrimaryOpenKeyCode());
        String timerPart = (lobbyStatusHint != null && !lobbyStatusHint.isEmpty()) ? (" (" + lobbyStatusHint + ")") : "";
        String text = ru
                ? ("Bedwars ожидание" + timerPart + "  •  [" + keyName + "] Мини-игра")
                : ("Bedwars Waiting" + timerPart + "  •  [" + keyName + "] Mini-Game");

        int tw = fr.getStringWidth(text);
        float pillW = tw + 22f;
        float pillH = 18f;
        float x = (res.getScaledWidth() - pillW) * 0.5f;
        float y = (BossStatus.bossName != null && BossStatus.statusBarTime > 0) ? 32f : 12f;

        int acc = RTConfigTheme.accent();
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        RTConfigStudioWidgets.drawRoundedRect(x, y, pillW, pillH, 6f, RTConfigTheme.withAlpha(RTConfigTheme.bgMain(), 215));
        RTConfigStudioWidgets.drawHollowRoundedRect(x, y, pillW, pillH, 6f, 0.9f, RTConfigTheme.withAlpha(acc, 200));
        RTConfigStudioWidgets.drawRoundedRect(x + 6f, y + 6f, 5f, 6f, 2f, acc);
        fr.drawStringWithShadow(text, x + 15f, y + 5f, 0xFFF4F6FA);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    private void scanBedwarsLobbyState(Minecraft mc) {
        if (!RTConfigTweaksConfig.minigameLobbyDetect) {
            inBedwarsWaitingLobby = false;
            return;
        }

        boolean detectedWaiting = false;
        boolean detectedStarted = false;
        String hint = "";
        StringBuilder sig = new StringBuilder();

        // 1. Check Scoreboard Sidebar
        try {
            Scoreboard sb = mc.theWorld.getScoreboard();
            ScoreObjective sidebar = sb != null ? sb.getObjectiveInDisplaySlot(1) : null;
            if (sidebar != null) {
                String title = stripFormatting(sidebar.getDisplayName()).toLowerCase(Locale.ENGLISH);
                boolean isBwTitle = title.contains("bed") || title.contains("бедварс") || title.contains("bedwars") || title.contains("bw");
                sig.append(title);

                Collection<Score> scores = sb.getSortedScores(sidebar);
                boolean hasWaitLine = false;
                boolean hasStartedTeamLine = false;
                for (Score sc : scores) {
                    if (sc == null || sc.getPlayerName() == null || sc.getPlayerName().startsWith("#")) continue;
                    ScorePlayerTeam team = sb.getPlayersTeam(sc.getPlayerName());
                    String line = stripFormatting(ScorePlayerTeam.formatPlayerName(team, sc.getPlayerName())).toLowerCase(Locale.ENGLISH);
                    if (line.isEmpty()) continue;

                    if (isWaitingLobbyText(line)) {
                        hasWaitLine = true;
                        Matcher m = COUNTDOWN_SEC_PATTERN.matcher(line);
                        if (m.find()) {
                            hint = m.group(1) + "s";
                        }
                    }
                    if (line.contains("bed gone") || line.contains("emerald") || line.contains("diamond")
                            || line.contains("изумруд") || line.contains("алмаз") || line.contains("кровать сломана")) {
                        hasStartedTeamLine = true;
                    }
                }
                if (isBwTitle && hasWaitLine && !hasStartedTeamLine) {
                    detectedWaiting = true;
                } else if (isBwTitle && hasStartedTeamLine) {
                    detectedStarted = true;
                }
            }
        } catch (Throwable ignored) {
        }

        // 2. Check BossBar text (common on RU Bedwars servers)
        try {
            if (!detectedStarted && BossStatus.statusBarTime > 0 && BossStatus.bossName != null) {
                String boss = stripFormatting(BossStatus.bossName).toLowerCase(Locale.ENGLISH);
                if (isWaitingLobbyText(boss)) {
                    detectedWaiting = true;
                    Matcher m = COUNTDOWN_SEC_PATTERN.matcher(boss);
                    if (m.find()) {
                        hint = m.group(1) + "s";
                    }
                } else if (isMatchStartedText(boss)) {
                    detectedStarted = true;
                }
            }
        } catch (Throwable ignored) {
        }

        // 3. Fallback to recent chat hint for 8 seconds if no scoreboard conflict
        if (!detectedWaiting && !detectedStarted && System.currentTimeMillis() - lastLobbyChatHintMs < 8000L) {
            detectedWaiting = true;
            if (hint.isEmpty()) hint = lobbyStatusHint;
        }

        if (detectedStarted) {
            onMatchStartedDetected();
            return;
        }

        if (detectedWaiting) {
            lobbyStatusHint = hint;
            String curKey = sig.toString();
            if (!inBedwarsWaitingLobby || (!curKey.isEmpty() && !curKey.equals(lastLobbyKey))) {
                lastLobbyKey = curKey;
                enterWaitingLobby();
            }
        } else {
            if (inBedwarsWaitingLobby) {
                inBedwarsWaitingLobby = false;
                lobbyStatusHint = "";
                autoOpenedForCurrentLobby = false;
            }
        }
    }

    private void enterWaitingLobby() {
        inBedwarsWaitingLobby = true;
        Minecraft mc = Minecraft.getMinecraft();
        if (RTConfigTweaksConfig.minigameAutoOpenInLobby && !autoOpenedForCurrentLobby && mc != null && mc.currentScreen == null) {
            autoOpenedForCurrentLobby = true;
            mc.displayGuiScreen(new RTConfigMinigameGui(null));
        }
    }

    private void onMatchStartedDetected() {
        boolean wasWaiting = inBedwarsWaitingLobby;
        inBedwarsWaitingLobby = false;
        lobbyStatusHint = "";
        lastLobbyChatHintMs = 0L;
        autoOpenedForCurrentLobby = false;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && RTConfigTweaksConfig.minigameAutoCloseOnStart && mc.currentScreen instanceof RTConfigMinigameGui) {
            mc.displayGuiScreen(null);
            Notifications.INSTANCE.send(
                    RTConfigI18n.isRussian() ? "Bedwars запущен!" : "Bedwars Started!",
                    RTConfigI18n.isRussian() ? "Мини-игра закрыта — удачной игры!" : "Mini-game closed automatically. Good luck!"
            );
        } else if (wasWaiting && RTConfigTweaksConfig.minigameAutoCloseOnStart) {
            Notifications.INSTANCE.send(
                    RTConfigI18n.isRussian() ? "Игра началась" : "Game Started",
                    RTConfigI18n.isRussian() ? "Ожидание Bedwars завершено." : "Bedwars match has begun."
            );
        }
    }

    private void resetLobbyState() {
        inBedwarsWaitingLobby = false;
        lobbyStatusHint = "";
        lastLobbyChatHintMs = 0L;
        autoOpenedForCurrentLobby = false;
        lastLobbyKey = "";
    }

    private static boolean isWaitingLobbyText(String low) {
        return low.contains("waiting")
                || low.contains("starting in")
                || low.contains("the game starts in")
                || low.contains("starts in")
                || low.contains("ожидание")
                || low.contains("начнётся через")
                || low.contains("начнется через")
                || low.contains("старт через")
                || low.contains("до начала")
                || low.contains("игроков:");
    }

    private static boolean isMatchStartedText(String low) {
        return low.contains("the game has started")
                || low.contains("protect your bed")
                || low.contains("destroy enemy beds")
                || low.contains("игра началась")
                || low.contains("защитите свою кровать")
                || low.contains("кровати активированы")
                || low.contains("удачной игры");
    }

    private static int getPrimaryOpenKeyCode() {
        if (RTConfigTweaksConfig.minigameOpenKeyBind == null) return 0;
        java.util.List<Integer> keys = RTConfigTweaksConfig.minigameOpenKeyBind.getKeyBinds();
        return (keys != null && !keys.isEmpty() && keys.get(0) != null) ? keys.get(0) : 0;
    }

    private static String stripFormatting(String s) {
        return s == null ? "" : s.replaceAll("\u00A7.", "").trim();
    }

    private File getStatsFile() {
        Minecraft mc = Minecraft.getMinecraft();
        File base = (mc != null && mc.mcDataDir != null) ? mc.mcDataDir : new File(".");
        File dir = cc.polyfrost.oneconfig.internal.config.RTConfigDirs.getRootDir(base);
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "rtconfig_minigame.json");
    }

    public synchronized void loadStats() {
        File f = getStatsFile();
        if (f.isFile()) {
            try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                MinigameStats loaded = GSON.fromJson(r, MinigameStats.class);
                if (loaded != null) {
                    stats = loaded;
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public synchronized void saveStats() {
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(getStatsFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(stats, w);
        } catch (Throwable ignored) {
        }
    }
}
