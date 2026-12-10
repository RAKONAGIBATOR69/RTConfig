package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.internal.i18n.RTConfigI18n;
import cc.polyfrost.oneconfig.utils.Notifications;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Forge SimpleNetworkWrapper ("rtcfgpong") multiplayer transport for Ping-Pong:
 * - Verifies RTConfig peers via OP_HELLO_REQ / OP_HELLO_ACK presence handshake so only confirmed
 *   RTConfig users appear in the Online MP Invite List.
 * - Supports match invitations, accept/decline, paddle & ball state sync with smooth interpolation.
 * - Cleans up sessions and peer cache safely on server disconnect or opponent exit.
 */
public final class RTConfigMinigameNetwork {
    public static final RTConfigMinigameNetwork INSTANCE = new RTConfigMinigameNetwork();

    public static final byte OP_INVITE = 1;
    public static final byte OP_ACCEPT = 2;
    public static final byte OP_DECLINE = 3;
    public static final byte OP_PADDLE = 4;
    public static final byte OP_STATE = 5;
    public static final byte OP_LEAVE = 6;
    public static final byte OP_HELLO_REQ = 7;
    public static final byte OP_HELLO_ACK = 8;
    public static final byte OP_REMATCH = 9;

    private static final long PEER_TTL_MS = 90_000L;

    private SimpleNetworkWrapper channel;
    private boolean initialized = false;

    // Confirmed RTConfig peers (lowercase name -> lastSeenMs)
    private final Map<String, Long> verifiedPeers = new ConcurrentHashMap<>();
    private volatile long lastPresencePingMs = 0L;

    // Session state
    private volatile boolean mpActive = false;
    private volatile boolean mpIsHost = false;
    private volatile String opponentName = "";
    private volatile String outgoingInviteTarget = "";
    private volatile long outgoingInviteSentMs = 0L;
    private volatile String incomingInviter = "";
    private volatile long incomingInviteMs = 0L;
    private volatile long lastSyncPacketMs = 0L;

    // Guest interpolated view (from Host OP_STATE)
    private volatile float netBallX = 260f;
    private volatile float netBallY = 138f;
    private volatile float netBallVx = 0f;
    private volatile float netBallVy = 0f;
    private volatile float remotePaddleY = 138f;
    private volatile int remoteScore = 0;
    private volatile int localScore = 0;
    private volatile boolean mpMatchOver = false;
    private volatile int mpResetSeq = 0;

    private RTConfigMinigameNetwork() {
    }

    public void init() {
        if (initialized) return;
        initialized = true;
        try {
            channel = NetworkRegistry.INSTANCE.newSimpleChannel("rtcfgpong");
            channel.registerMessage(ServerHandler.class, PongRelayPacket.class, 0, Side.SERVER);
            channel.registerMessage(ClientHandler.class, PongRelayPacket.class, 1, Side.CLIENT);
            MinecraftForge.EVENT_BUS.register(this);
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        verifiedPeers.clear();
        lastPresencePingMs = 0L;
        resetSession();
    }

    public synchronized void resetSession() {
        mpActive = false;
        mpIsHost = false;
        opponentName = "";
        outgoingInviteTarget = "";
        outgoingInviteSentMs = 0L;
        incomingInviter = "";
        incomingInviteMs = 0L;
        lastSyncPacketMs = 0L;
        remoteScore = 0;
        localScore = 0;
        mpMatchOver = false;
    }

    public void requestPeerDiscovery(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && (now - lastPresencePingMs < 4000L)) return;
        lastPresencePingMs = now;
        sendPacket(PongRelayPacket.simple("*", OP_HELLO_REQ));
    }

    /**
     * Returns online players on the same server who have responded to the RTConfig handshake.
     */
    public List<String> getOnlineOtherPlayers() {
        requestPeerDiscovery(false);
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return Collections.emptyList();
        NetHandlerPlayClient handler = mc.getNetHandler();
        if (handler == null) return Collections.emptyList();

        long now = System.currentTimeMillis();
        String self = mc.thePlayer.getName();
        List<String> out = new ArrayList<>();
        for (NetworkPlayerInfo info : handler.getPlayerInfoMap()) {
            if (info == null || info.getGameProfile() == null) continue;
            String name = info.getGameProfile().getName();
            if (name == null || name.isEmpty()) continue;
            if (self != null && self.equalsIgnoreCase(name)) continue;
            Long seenAt = verifiedPeers.get(name.toLowerCase(Locale.ENGLISH));
            if (seenAt != null && (now - seenAt) <= PEER_TTL_MS && !out.contains(name)) {
                out.add(name);
            }
        }
        Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public void sendInvite(String targetName) {
        if (targetName == null || targetName.trim().isEmpty()) return;
        outgoingInviteTarget = targetName.trim();
        outgoingInviteSentMs = System.currentTimeMillis();
        sendPacket(PongRelayPacket.simple(outgoingInviteTarget, OP_INVITE));
        Notifications.INSTANCE.send(
                "Ping-Pong MP",
                RTConfigI18n.isRussian()
                        ? ("Приглашение отправлено игроку " + outgoingInviteTarget)
                        : ("Match invite sent to " + outgoingInviteTarget)
        );
    }

    public void acceptIncomingInvite() {
        String inv = incomingInviter;
        if (inv == null || inv.isEmpty()) return;
        incomingInviter = "";
        incomingInviteMs = 0L;
        mpIsHost = false;
        mpActive = true;
        opponentName = inv;
        localScore = 0;
        remoteScore = 0;
        mpMatchOver = false;
        mpResetSeq++;
        lastSyncPacketMs = System.currentTimeMillis();
        sendPacket(PongRelayPacket.simple(inv, OP_ACCEPT));
    }

    public void declineIncomingInvite() {
        String inv = incomingInviter;
        incomingInviter = "";
        incomingInviteMs = 0L;
        if (inv != null && !inv.isEmpty()) {
            sendPacket(PongRelayPacket.simple(inv, OP_DECLINE));
        }
    }

    public void leaveMatch() {
        String opp = opponentName;
        boolean wasActive = mpActive;
        resetSession();
        if (wasActive && opp != null && !opp.isEmpty()) {
            sendPacket(PongRelayPacket.simple(opp, OP_LEAVE));
        }
    }

    public void sendGuestPaddle(float paddleY) {
        if (!mpActive || mpIsHost || opponentName.isEmpty()) return;
        PongRelayPacket pkt = new PongRelayPacket();
        pkt.targetPlayer = opponentName;
        pkt.opType = OP_PADDLE;
        pkt.f1 = paddleY;
        sendPacket(pkt);
    }

    public void requestRematch() {
        if (!mpActive || opponentName.isEmpty()) return;
        if (mpIsHost) {
            localScore = 0;
            remoteScore = 0;
            mpMatchOver = false;
            mpResetSeq++;
            sendPacket(PongRelayPacket.simple(opponentName, OP_REMATCH));
        } else {
            sendPacket(PongRelayPacket.simple(opponentName, OP_REMATCH));
        }
    }

    public void sendHostState(float ballX, float ballY, float ballVx, float ballVy, float hostPaddleY,
                              int hostScore, int guestScore, boolean matchOver) {
        if (!mpActive || !mpIsHost || opponentName.isEmpty()) return;
        PongRelayPacket pkt = new PongRelayPacket();
        pkt.targetPlayer = opponentName;
        pkt.opType = OP_STATE;
        pkt.f1 = ballX;
        pkt.f2 = ballY;
        pkt.f3 = ballVx;
        pkt.f4 = ballVy;
        pkt.f5 = hostPaddleY;
        pkt.i1 = hostScore;
        pkt.i2 = guestScore;
        pkt.b1 = matchOver;
        sendPacket(pkt);
    }

    private void sendPacket(PongRelayPacket pkt) {
        if (channel == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.getNetHandler() == null) return;
        try {
            pkt.senderName = mc.thePlayer != null ? mc.thePlayer.getName() : "";
            channel.sendToServer(pkt);
        } catch (Throwable ignored) {
        }
    }

    void handleIncoming(PongRelayPacket pkt) {
        if (pkt == null) return;
        long now = System.currentTimeMillis();
        String sender = pkt.senderName == null ? "" : pkt.senderName.trim();
        if (!sender.isEmpty()) {
            verifiedPeers.put(sender.toLowerCase(Locale.ENGLISH), now);
        }

        switch (pkt.opType) {
            case OP_HELLO_REQ:
                if (!sender.isEmpty()) {
                    sendPacket(PongRelayPacket.simple(sender, OP_HELLO_ACK));
                }
                break;
            case OP_HELLO_ACK:
                // Peer recorded above in verifiedPeers
                break;
            case OP_INVITE:
                if (!sender.isEmpty()) {
                    incomingInviter = sender;
                    incomingInviteMs = now;
                    RTConfigMinigameManager.playSound("random.orb", 1.25f);
                    Notifications.INSTANCE.send(
                            "Ping-Pong MP",
                            RTConfigI18n.isRussian()
                                    ? (sender + " приглашает в Пинг-Понг! Откройте Аркаду.")
                                    : (sender + " invited you to Ping-Pong! Open Arcade to accept.")
                    );
                }
                break;
            case OP_ACCEPT:
                if (!sender.isEmpty()) {
                    outgoingInviteTarget = "";
                    mpIsHost = true;
                    mpActive = true;
                    opponentName = sender;
                    localScore = 0;
                    remoteScore = 0;
                    mpMatchOver = false;
                    mpResetSeq++;
                    lastSyncPacketMs = now;
                    RTConfigMinigameManager.playSound("random.levelup", 1.15f);
                    Notifications.INSTANCE.send(
                            "Ping-Pong MP",
                            RTConfigI18n.isRussian()
                                    ? (sender + " принял приглашение!")
                                    : (sender + " accepted your challenge!")
                    );
                }
                break;
            case OP_DECLINE:
                if (sender.equalsIgnoreCase(outgoingInviteTarget)) {
                    outgoingInviteTarget = "";
                    Notifications.INSTANCE.send(
                            "Ping-Pong MP",
                            RTConfigI18n.isRussian()
                                    ? (sender + " отклонил приглашение.")
                                    : (sender + " declined your invite.")
                    );
                }
                break;
            case OP_PADDLE:
                if (mpActive && mpIsHost && sender.equalsIgnoreCase(opponentName)) {
                    remotePaddleY = pkt.f1;
                    lastSyncPacketMs = now;
                }
                break;
            case OP_STATE:
                if (mpActive && !mpIsHost && sender.equalsIgnoreCase(opponentName)) {
                    netBallX = pkt.f1;
                    netBallY = pkt.f2;
                    netBallVx = pkt.f3;
                    netBallVy = pkt.f4;
                    remotePaddleY = pkt.f5;
                    remoteScore = pkt.i1;
                    localScore = pkt.i2;
                    mpMatchOver = pkt.b1;
                    lastSyncPacketMs = now;
                }
                break;
            case OP_LEAVE:
                if (mpActive && sender.equalsIgnoreCase(opponentName)) {
                    resetSession();
                    Notifications.INSTANCE.send(
                            "Ping-Pong MP",
                            RTConfigI18n.isRussian()
                                    ? (sender + " вышел из матча.")
                                    : (sender + " left the match.")
                    );
                }
                break;
            case OP_REMATCH:
                if (mpActive && sender.equalsIgnoreCase(opponentName)) {
                    localScore = 0;
                    remoteScore = 0;
                    mpMatchOver = false;
                    mpResetSeq++;
                    lastSyncPacketMs = now;
                    RTConfigMinigameManager.playSound("random.orb", 1.2f);
                    if (mpIsHost) {
                        sendPacket(PongRelayPacket.simple(opponentName, OP_REMATCH));
                    }
                }
                break;
            default:
                break;
        }
    }

    public boolean isMpActive() {
        return mpActive;
    }

    public boolean isMpHost() {
        return mpIsHost;
    }

    public String getOpponentName() {
        return opponentName;
    }

    public String getOutgoingInviteTarget() {
        if (System.currentTimeMillis() - outgoingInviteSentMs > 25000L) {
            outgoingInviteTarget = "";
        }
        return outgoingInviteTarget;
    }

    public String getIncomingInviter() {
        if (!incomingInviter.isEmpty() && System.currentTimeMillis() - incomingInviteMs > 30000L) {
            incomingInviter = "";
        }
        return incomingInviter;
    }

    public long getLastSyncPacketMs() {
        return lastSyncPacketMs;
    }

    public float getNetBallX() {
        return netBallX;
    }

    public float getNetBallY() {
        return netBallY;
    }

    public float getNetBallVx() {
        return netBallVx;
    }

    public float getNetBallVy() {
        return netBallVy;
    }

    public float getRemotePaddleY() {
        return remotePaddleY;
    }

    public int getRemoteScore() {
        return remoteScore;
    }

    public int getLocalScore() {
        return localScore;
    }

    public boolean isMpMatchOver() {
        return mpMatchOver;
    }

    public int getMpResetSeq() {
        return mpResetSeq;
    }

    public static final class PongRelayPacket implements IMessage {
        public String targetPlayer = "";
        public String senderName = "";
        public byte opType = 0;
        public float f1, f2, f3, f4, f5;
        public int i1, i2;
        public boolean b1;

        public PongRelayPacket() {
        }

        public static PongRelayPacket simple(String target, byte op) {
            PongRelayPacket p = new PongRelayPacket();
            p.targetPlayer = target == null ? "" : target;
            p.opType = op;
            return p;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            targetPlayer = ByteBufUtils.readUTF8String(buf);
            senderName = ByteBufUtils.readUTF8String(buf);
            opType = buf.readByte();
            f1 = buf.readFloat();
            f2 = buf.readFloat();
            f3 = buf.readFloat();
            f4 = buf.readFloat();
            f5 = buf.readFloat();
            i1 = buf.readInt();
            i2 = buf.readInt();
            b1 = buf.readBoolean();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, targetPlayer == null ? "" : targetPlayer);
            ByteBufUtils.writeUTF8String(buf, senderName == null ? "" : senderName);
            buf.writeByte(opType);
            buf.writeFloat(f1);
            buf.writeFloat(f2);
            buf.writeFloat(f3);
            buf.writeFloat(f4);
            buf.writeFloat(f5);
            buf.writeInt(i1);
            buf.writeInt(i2);
            buf.writeBoolean(b1);
        }
    }

    public static final class ServerHandler implements IMessageHandler<PongRelayPacket, IMessage> {
        @Override
        public IMessage onMessage(PongRelayPacket msg, MessageContext ctx) {
            if (msg == null || msg.targetPlayer == null || msg.targetPlayer.isEmpty()) return null;
            final EntityPlayerMP sender = ctx.getServerHandler() != null ? ctx.getServerHandler().playerEntity : null;
            if (sender == null) return null;
            msg.senderName = sender.getName();
            final MinecraftServer server = MinecraftServer.getServer();
            if (server == null || server.getConfigurationManager() == null) return null;

            server.addScheduledTask(() -> {
                if (server.getConfigurationManager() == null) return;
                @SuppressWarnings("unchecked")
                List<EntityPlayerMP> rawPlayers = server.getConfigurationManager().playerEntityList;
                if (rawPlayers == null || rawPlayers.isEmpty()) return;
                List<EntityPlayerMP> players = new ArrayList<>(rawPlayers);

                if ("*".equals(msg.targetPlayer)) {
                    if (RTConfigMinigameNetwork.INSTANCE.channel != null) {
                        for (EntityPlayerMP target : players) {
                            if (target != null && target != sender) {
                                RTConfigMinigameNetwork.INSTANCE.channel.sendTo(msg, target);
                            }
                        }
                    }
                    return;
                }

                for (EntityPlayerMP target : players) {
                    if (target != null && target.getName() != null && target.getName().equalsIgnoreCase(msg.targetPlayer)) {
                        if (RTConfigMinigameNetwork.INSTANCE.channel != null) {
                            RTConfigMinigameNetwork.INSTANCE.channel.sendTo(msg, target);
                        }
                        break;
                    }
                }
            });
            return null;
        }
    }

    public static final class ClientHandler implements IMessageHandler<PongRelayPacket, IMessage> {
        @Override
        public IMessage onMessage(PongRelayPacket msg, MessageContext ctx) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null) {
                mc.addScheduledTask(() -> RTConfigMinigameNetwork.INSTANCE.handleIncoming(msg));
            }
            return null;
        }
    }
}
