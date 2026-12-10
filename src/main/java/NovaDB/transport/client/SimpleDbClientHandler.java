package novadb.transport.client;



import novadb.SqlMessage;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/**
 * æ­¤å¤„ç†ç¨‹åºç”¨ä»¥å¤„ç†ä¸Žæ³¨å†Œä¸­å¿ƒé€šä¿¡
 * @author Happysnaker
 * @description
 * @date 2022/3/2
 * @email happysnaker@foxmail.com
 */
@ChannelHandler.Sharable
public class SimpleDbClientHandler extends SimpleChannelInboundHandler<SqlMessage> {
    private SimpleDbClientHandler(){
    };

    static CompletableFuture<SqlMessage> response;

    /**
     * å•ä¾‹ç±»
     * @return
     */
    public static SimpleDbClientHandler getInstance() {
        return INSTANCE;
    }

    static SimpleDbClientHandler INSTANCE = new SimpleDbClientHandler();

    private ChannelHandlerContext ctx;


    public Channel getChannel() {
        return ctx.channel();
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        this.ctx = ctx;
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        super.channelInactive(ctx);
    }

    /**
     * å¤ç”¨é€šé“å‘é€æ¶ˆæ¯ï¼Œå®¢æˆ·ç«¯ä¸Žæ•°æ®åº“çš„é€šä¿¡æ€»æ˜¯å¤ç”¨æ­¤è¿žæŽ¥
     * <p>å½“è¿žæŽ¥æ–­å¼€æ—¶ï¼Œæ­¤æ–¹æ³•ä¼šè‡ªåŠ¨å°è¯•é‡æ–°è¿žæŽ¥</p>
     * @param message
     * @throws InterruptedException
     */
    public SqlMessage sendMessage(SqlMessage message) throws InterruptedException, ExecutionException {
        if (!ctx.channel().isOpen() || !ctx.channel().isActive()) {
            SocketAddress address = new InetSocketAddress(2048);
            ctx.channel().connect(address).sync();
        }
        // åŒä¸€ä¸ªå®¢æˆ·ç«¯æ€»æ˜¯ä¼šä¸²è¡Œå‘èµ·é€šä¿¡ï¼Œè¿™é‡Œç”¨ä¸€ä¸ª CompletableFuture åŒæ­¥æŽ¥å—æ¶ˆæ¯
        response = new CompletableFuture<>();
        ctx.channel().writeAndFlush(message).sync();
        return response.get();
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        super.exceptionCaught(ctx, cause);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, SqlMessage msg) {
        response.complete(msg);
    }


    public void close()  {
        try {
            ctx.channel().close().sync();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}

