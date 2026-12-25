package cc.polyfrost.oneconfig.internal;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.util.CharsetUtil;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Queue;

/**
 * Pure Netty 4.0.23.Final compatible proxy tunnel handler for Minecraft 1.8.9.
 * Supports SOCKS5 (no-auth + RFC 1929 user/pass), SOCKS4 (IPv4), and HTTP CONNECT.
 * Buffers early outbound writes and defers channelActive until tunnel handshake succeeds.
 */
public class RTConfigProxyHandler extends ChannelDuplexHandler {
    private enum State {
        INIT,
        SOCKS5_GREETING,
        SOCKS5_AUTH,
        SOCKS5_CONNECT,
        SOCKS4_CONNECT,
        HTTP_CONNECT,
        CONNECTED,
        FAILED
    }

    private final RTConfigProxyManager.ProxyEntry proxy;
    private final String targetHost;
    private final int targetPort;

    private State state = State.INIT;
    private ByteBuf readBuf;
    private final Queue<PendingWrite> pendingWrites = new ArrayDeque<>();
    private boolean tunnelActiveFired = false;

    private static final class PendingWrite {
        final Object msg;
        final ChannelPromise promise;

        PendingWrite(Object msg, ChannelPromise promise) {
            this.msg = msg;
            this.promise = promise;
        }
    }

    public RTConfigProxyHandler(RTConfigProxyManager.ProxyEntry proxy, String targetHost, int targetPort) {
        this.proxy = proxy;
        this.targetHost = targetHost;
        this.targetPort = targetPort;
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) {
        readBuf = Unpooled.buffer(256);
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) {
        if (readBuf != null) {
            readBuf.release();
            readBuf = null;
        }
        clearPendingWrites(null);
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        // Hold downstream channelActive until the proxy tunnel is fully established
        try {
            switch (proxy.type) {
                case SOCKS5:
                    sendSocks5Greeting(ctx);
                    break;
                case SOCKS4:
                    sendSocks4Connect(ctx);
                    break;
                case HTTP:
                default:
                    sendHttpConnect(ctx);
                    break;
            }
        } catch (Throwable t) {
            failHandshake(ctx, t);
        }
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        if (state == State.CONNECTED) {
            ctx.write(msg, promise);
            return;
        }
        if (state == State.FAILED) {
            promise.tryFailure(new IllegalStateException("Proxy handshake failed"));
            if (msg instanceof ByteBuf) {
                ((ByteBuf) msg).release();
            }
            return;
        }
        pendingWrites.add(new PendingWrite(msg, promise));
    }

    @Override
    public void flush(ChannelHandlerContext ctx) {
        if (state == State.CONNECTED) {
            ctx.flush();
        }
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (state == State.CONNECTED) {
            ctx.fireChannelRead(msg);
            return;
        }
        if (!(msg instanceof ByteBuf)) {
            ctx.fireChannelRead(msg);
            return;
        }
        ByteBuf in = (ByteBuf) msg;
        try {
            if (readBuf == null) {
                readBuf = Unpooled.buffer(Math.max(256, in.readableBytes()));
            }
            readBuf.writeBytes(in);
        } finally {
            in.release();
        }

        try {
            processHandshake(ctx);
        } catch (Throwable t) {
            failHandshake(ctx, t);
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        if (state != State.CONNECTED && state != State.FAILED) {
            clearPendingWrites(new IllegalStateException("Proxy connection closed during handshake"));
        }
        ctx.fireChannelInactive();
    }

    private void processHandshake(ChannelHandlerContext ctx) {
        switch (state) {
            case SOCKS5_GREETING:
                if (readBuf.readableBytes() < 2) return;
                byte ver = readBuf.readByte();
                byte method = readBuf.readByte();
                if (ver != 0x05) {
                    throw new IllegalStateException("Invalid SOCKS5 version reply: " + (ver & 0xFF));
                }
                if (method == 0x02) {
                    sendSocks5Auth(ctx);
                } else if (method == 0x00) {
                    sendSocks5Connect(ctx);
                } else {
                    throw new IllegalStateException("SOCKS5 rejected auth method: " + (method & 0xFF));
                }
                break;

            case SOCKS5_AUTH:
                if (readBuf.readableBytes() < 2) return;
                readBuf.readByte(); // auth subnegotiation version
                byte status = readBuf.readByte();
                if (status != 0x00) {
                    throw new IllegalStateException("SOCKS5 authentication failed (status " + (status & 0xFF) + ")");
                }
                sendSocks5Connect(ctx);
                break;

            case SOCKS5_CONNECT:
                if (readBuf.readableBytes() < 4) return;
                readBuf.markReaderIndex();
                byte rVer = readBuf.readByte();
                byte rep = readBuf.readByte();
                readBuf.readByte(); // RSV
                byte atyp = readBuf.readByte();
                if (rVer != 0x05 || rep != 0x00) {
                    throw new IllegalStateException("SOCKS5 connect failed (code " + (rep & 0xFF) + ")");
                }
                int addrBytes;
                if (atyp == 0x01) {
                    addrBytes = 4;
                } else if (atyp == 0x04) {
                    addrBytes = 16;
                } else if (atyp == 0x03) {
                    if (readBuf.readableBytes() < 1) {
                        readBuf.resetReaderIndex();
                        return;
                    }
                    addrBytes = readBuf.readUnsignedByte();
                } else {
                    throw new IllegalStateException("SOCKS5 unknown address type: " + (atyp & 0xFF));
                }
                if (readBuf.readableBytes() < addrBytes + 2) {
                    readBuf.resetReaderIndex();
                    return;
                }
                readBuf.skipBytes(addrBytes + 2);
                completeHandshake(ctx);
                break;

            case SOCKS4_CONNECT:
                if (readBuf.readableBytes() < 8) return;
                readBuf.readByte(); // null byte
                byte cd = readBuf.readByte();
                readBuf.skipBytes(6); // dst port + ip
                if (cd != 0x5A) {
                    throw new IllegalStateException("SOCKS4 connect rejected (code " + (cd & 0xFF) + ")");
                }
                completeHandshake(ctx);
                break;

            case HTTP_CONNECT:
                int headerEnd = findDoubleCrlf(readBuf);
                if (headerEnd < 0) {
                    if (readBuf.readableBytes() > 16384) {
                        throw new IllegalStateException("HTTP proxy response header too large");
                    }
                    return;
                }
                byte[] hdr = new byte[headerEnd];
                readBuf.readBytes(hdr);
                readBuf.skipBytes(4); // \r\n\r\n
                String response = new String(hdr, CharsetUtil.ISO_8859_1);
                String firstLine = response.split("\r\n", 2)[0];
                if (!firstLine.contains(" 200")) {
                    throw new IllegalStateException("HTTP CONNECT failed: " + firstLine);
                }
                completeHandshake(ctx);
                break;

            default:
                break;
        }
    }

    private void sendSocks5Greeting(ChannelHandlerContext ctx) {
        boolean hasAuth = hasCredentials();
        ByteBuf buf = ctx.alloc().buffer(hasAuth ? 4 : 3);
        buf.writeByte(0x05);
        if (hasAuth) {
            buf.writeByte(0x02);
            buf.writeByte(0x00);
            buf.writeByte(0x02);
        } else {
            buf.writeByte(0x01);
            buf.writeByte(0x00);
        }
        state = State.SOCKS5_GREETING;
        ctx.writeAndFlush(buf).addListener(ChannelFutureListener.FIRE_EXCEPTION_ON_FAILURE);
    }

    private void sendSocks5Auth(ChannelHandlerContext ctx) {
        byte[] u = safeBytes(proxy.username);
        byte[] p = safeBytes(proxy.password);
        if (u.length > 255 || p.length > 255) {
            throw new IllegalArgumentException("SOCKS5 credentials exceed 255 bytes");
        }
        ByteBuf buf = ctx.alloc().buffer(3 + u.length + p.length);
        buf.writeByte(0x01);
        buf.writeByte(u.length);
        buf.writeBytes(u);
        buf.writeByte(p.length);
        buf.writeBytes(p);
        state = State.SOCKS5_AUTH;
        ctx.writeAndFlush(buf).addListener(ChannelFutureListener.FIRE_EXCEPTION_ON_FAILURE);
    }

    private void sendSocks5Connect(ChannelHandlerContext ctx) {
        byte[] hostBytes = targetHost.getBytes(StandardCharsets.UTF_8);
        if (hostBytes.length > 255) {
            throw new IllegalArgumentException("Target hostname too long for SOCKS5");
        }
        ByteBuf buf = ctx.alloc().buffer(7 + hostBytes.length);
        buf.writeByte(0x05);
        buf.writeByte(0x01); // CONNECT
        buf.writeByte(0x00); // RSV
        buf.writeByte(0x03); // DOMAINNAME (remote DNS through proxy!)
        buf.writeByte(hostBytes.length);
        buf.writeBytes(hostBytes);
        buf.writeShort(targetPort);
        state = State.SOCKS5_CONNECT;
        ctx.writeAndFlush(buf).addListener(ChannelFutureListener.FIRE_EXCEPTION_ON_FAILURE);
    }

    private void sendSocks4Connect(ChannelHandlerContext ctx) {
        byte[] ip = tryParseIpv4(targetHost);
        byte[] user = safeBytes(proxy.username);
        if (ip != null) {
            ByteBuf buf = ctx.alloc().buffer(9 + user.length);
            buf.writeByte(0x04);
            buf.writeByte(0x01); // CONNECT
            buf.writeShort(targetPort);
            buf.writeBytes(ip);
            buf.writeBytes(user);
            buf.writeByte(0x00);
            state = State.SOCKS4_CONNECT;
            ctx.writeAndFlush(buf).addListener(ChannelFutureListener.FIRE_EXCEPTION_ON_FAILURE);
        } else {
            // SOCKS4a domain extension
            byte[] hostBytes = targetHost.getBytes(StandardCharsets.UTF_8);
            ByteBuf buf = ctx.alloc().buffer(10 + user.length + hostBytes.length);
            buf.writeByte(0x04);
            buf.writeByte(0x01);
            buf.writeShort(targetPort);
            buf.writeByte(0x00);
            buf.writeByte(0x00);
            buf.writeByte(0x00);
            buf.writeByte(0x01);
            buf.writeBytes(user);
            buf.writeByte(0x00);
            buf.writeBytes(hostBytes);
            buf.writeByte(0x00);
            state = State.SOCKS4_CONNECT;
            ctx.writeAndFlush(buf).addListener(ChannelFutureListener.FIRE_EXCEPTION_ON_FAILURE);
        }
    }

    private void sendHttpConnect(ChannelHandlerContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("CONNECT ").append(targetHost).append(':').append(targetPort).append(" HTTP/1.1\r\n");
        sb.append("Host: ").append(targetHost).append(':').append(targetPort).append("\r\n");
        sb.append("Proxy-Connection: keep-alive\r\n");
        if (hasCredentials()) {
            String raw = (proxy.username == null ? "" : proxy.username) + ":" + (proxy.password == null ? "" : proxy.password);
            String encoded = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
            sb.append("Proxy-Authorization: Basic ").append(encoded).append("\r\n");
        }
        sb.append("\r\n");
        ByteBuf buf = Unpooled.copiedBuffer(sb.toString(), CharsetUtil.ISO_8859_1);
        state = State.HTTP_CONNECT;
        ctx.writeAndFlush(buf).addListener(ChannelFutureListener.FIRE_EXCEPTION_ON_FAILURE);
    }

    private void completeHandshake(ChannelHandlerContext ctx) {
        state = State.CONNECTED;
        if (!tunnelActiveFired) {
            tunnelActiveFired = true;
            ctx.fireChannelActive();
        }
        while (!pendingWrites.isEmpty()) {
            PendingWrite pw = pendingWrites.poll();
            ctx.write(pw.msg, pw.promise);
        }
        ctx.flush();

        if (readBuf != null && readBuf.isReadable()) {
            ByteBuf leftover = readBuf.readBytes(readBuf.readableBytes());
            ctx.fireChannelRead(leftover);
        }
        if (readBuf != null) {
            readBuf.release();
            readBuf = null;
        }
        ctx.pipeline().remove(this);
    }

    private void failHandshake(ChannelHandlerContext ctx, Throwable cause) {
        if (state == State.FAILED) return;
        state = State.FAILED;
        clearPendingWrites(cause);
        ctx.fireExceptionCaught(cause);
        ctx.close();
    }

    private void clearPendingWrites(Throwable cause) {
        while (!pendingWrites.isEmpty()) {
            PendingWrite pw = pendingWrites.poll();
            if (pw.promise != null && cause != null) {
                pw.promise.tryFailure(cause);
            }
            if (pw.msg instanceof ByteBuf) {
                ((ByteBuf) pw.msg).release();
            }
        }
    }

    private boolean hasCredentials() {
        return proxy.username != null && !proxy.username.trim().isEmpty();
    }

    private static byte[] safeBytes(String s) {
        return s == null ? new byte[0] : s.getBytes(StandardCharsets.UTF_8);
    }

    private static int findDoubleCrlf(ByteBuf buf) {
        int r = buf.readerIndex();
        int w = buf.writerIndex();
        for (int i = r; i <= w - 4; i++) {
            if (buf.getByte(i) == '\r' && buf.getByte(i + 1) == '\n'
                    && buf.getByte(i + 2) == '\r' && buf.getByte(i + 3) == '\n') {
                return i - r;
            }
        }
        return -1;
    }

    private static byte[] tryParseIpv4(String host) {
        if (host == null) return null;
        String[] parts = host.split("\\.");
        if (parts.length != 4) return null;
        byte[] out = new byte[4];
        try {
            for (int i = 0; i < 4; i++) {
                int v = Integer.parseInt(parts[i]);
                if (v < 0 || v > 255) return null;
                out[i] = (byte) v;
            }
            return out;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
