package novadb.replication;

import novadb.common.Debug;
import novadb.common.Pair;
import novadb.exception.DbException;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.*;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@ChannelHandler.Sharable
public class RpcClientHandler extends SimpleChannelInboundHandler<RpcMessage> {

    private final Bootstrap b;
    private final EventLoopGroup group;
    private static final AtomicLong counter = new AtomicLong(0);

    private static volatile RpcClientHandler handler;

    /**
     * å­˜å‚¨ä¿¡é“å¤ç”¨
     */
    private final static Map<Pair<String, Integer>, Channel> CHANNEL_MAP = new ConcurrentHashMap<>();

    /**
     * å­˜å‚¨å·²å‘é€çš„æ¶ˆæ¯ï¼Œå¹¶æ­£åœ¨ç­‰å¾…å›žå¤çš„æœªæ¥
     */
    private final static Map<Long, CompletableFuture<RpcMessage>> FUTURE_MAP = new ConcurrentHashMap<>();

    /**
     * å•ä¾‹ç±»ï¼ŒèŽ·å–å•ä¾‹å®žä¾‹
     *
     * @param b     å¼•å¯¼ç¨‹åº
     * @param group é€šé“
     * @return æ­¤ç±»
     */
    public static RpcClientHandler getInstance(Bootstrap b, EventLoopGroup group) {
        if (handler == null) {
            synchronized (RpcClientHandler.class) {
                if (handler == null) {
                    handler = new RpcClientHandler(b, group);
                    return handler;
                }
            }
        }
        return handler;
    }

    public static RpcClientHandler getRpcClientHandler() {
        return handler;
    }

    private RpcClientHandler(Bootstrap b, EventLoopGroup group) {
        this.b = b;
        this.group = group;
    }

    /**
     * æ–­å¼€ä¸€åˆ‡è¿žæŽ¥ï¼Œå…³é—­é€šé“
     */
    public void stop() {
        if (group != null) {
            group.shutdownGracefully();
        }
        if (CHANNEL_MAP != null) {
            for (Channel value : CHANNEL_MAP.values()) {
                if (value != null && value.isOpen()) {
                    try {
                        Channel channel = value.closeFuture().sync().channel();
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }
            }
        }
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        super.channelActive(ctx);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        super.channelInactive(ctx);
    }


    @Override
    protected void channelRead0(ChannelHandlerContext ctx, RpcMessage msg) throws Exception {
        Debug.log("Rpc client receive msg " + msg + " from " + ctx.channel().remoteAddress());
        if (FUTURE_MAP.containsKey(msg.getId())) {
            FUTURE_MAP.get(msg.getId()).complete(msg);
            FUTURE_MAP.remove(msg.getId());
        }
    }


    private ChannelFuture connect(String host, int port) {
        return b.connect(host, port);
    }

    /**
     * è¿žæŽ¥æœåŠ¡å™¨å¹¶å‘é€æ¶ˆæ¯ï¼Œæ­¤æ–¹æ³•ä¼šè‡ªåŠ¨ä¿å­˜ä¸ŽæœåŠ¡å™¨çš„ Channel å¹¶å¤ç”¨
     *
     * @param host åŸŸå
     * @param port æ–­å¼€
     * @param body æ¶ˆæ¯ä¸»ä½“
     * @param type æ¶ˆæ¯ç±»åž‹
     * @return è¿”å›žä¸€ä¸ªæœªæ¥ï¼Œå®¢æˆ·ç«¯å¯åœ¨æ­¤æœªæ¥ä¸Šç­‰å¾…è¿”å›žå€¼
     * @throws DbException å¦‚æžœé€šé“æ–­å¼€è¿žæŽ¥
     */
    public CompletableFuture<RpcMessage> connectAndWrite(String host, int port, Object body, int type) throws InterruptedException, DbException {
        var pair = Pair.create(host, port);
        Channel channel;
        if ((channel = CHANNEL_MAP.getOrDefault(pair, null)) != null) {
            if (channel.isActive() && channel.isOpen()) {
                RpcMessage message = RpcMessage.builder()
                        .messageType(type)
                        .body(body)
                        .id(counter.getAndIncrement())
                        .build();
                FUTURE_MAP.put(message.getId(), new CompletableFuture<>());
                try {
                    Debug.log("Rpc client write msg " + message + " to " + channel.remoteAddress());
                    channel.writeAndFlush(message).sync();
                } catch (InterruptedException ignore) {
                    // å¿½ç•¥æŽ‰çº¿ç¨‹è¢«ä¸­æ–­çš„äº‹å®žï¼Œä»–å¿…é¡»åšå®Œå·²ç»å†³å®šçš„äº‹æƒ…
                }
                return FUTURE_MAP.get(message.getId());
            } else {
                CHANNEL_MAP.remove(pair);
            }
        }
        ChannelFuture connect = connect(host, port);
        try {
            connect.sync(); // åŒæ­¥ç­‰å¾…å»ºç«‹è¿žæŽ¥
        } catch (InterruptedException ignore) {
            // å¿½ç•¥æŽ‰çº¿ç¨‹è¢«ä¸­æ–­çš„äº‹å®žï¼Œä»–å¿…é¡»åšå®Œå·²ç»å†³å®šçš„äº‹æƒ…
        } catch (Exception e) {
            connect.cancel(true);
            throw new RuntimeException(e);
        }

        CHANNEL_MAP.put(pair, connect.channel());
        return connectAndWrite(host, port, body, type);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        cause.printStackTrace();
    }
}

