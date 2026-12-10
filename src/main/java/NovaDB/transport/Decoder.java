package novadb.transport;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;

import java.io.ByteArrayInputStream;
import java.io.ObjectInputStream;
import java.util.List;

import static novadb.common.Database.PHANTOM_NUMBER;

/**
 * @author Happysnaker
 * @description
 * @date 2022/3/1
 * @email happysnaker@foxmail.com
 */
public class Decoder extends ByteToMessageDecoder {

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws Exception {
        synchronized (Decoder.class) {
            // å¹»æ•° 2 å­—èŠ‚ï¼Œ ç‰ˆæœ¬ 1 å­—èŠ‚ï¼Œé•¿åº¦ 4 å­—èŠ‚ï¼Œæ ¡éªŒå’Œ 1 å­—èŠ‚ï¼Œé¦–éƒ¨ 8 å­—èŠ‚
            if (in.readableBytes() > 8) {
                short p = in.readShort();
                // å¦‚æžœå¹»æ•°ç›¸ç­‰åˆ™è¿›ä¸€æ­¥è¯»å–ï¼Œå¦‚æžœä¸ç­‰è¯´æ˜Žè¿™æ˜¯åžƒåœ¾ä¿¡æ¯ï¼Œç›´æŽ¥ä¸¢å¼ƒ
                if (p == PHANTOM_NUMBER) {
                    // ç‰ˆæœ¬
                    byte version = in.readByte();
                    int len = in.readInt();

                    // 1 å­—èŠ‚æ ¡éªŒå’Œ
                    byte checkSum = in.readByte();
                    checkSum = InverseAddition.inverseSummation(checkSum, PHANTOM_NUMBER);
                    checkSum = InverseAddition.inverseSummation(checkSum, version);
                    checkSum = InverseAddition.inverseSummation(checkSum, len);
                    checkSum = (byte) ~checkSum;

                    // éªŒè¯é€šè¿‡
                    if (checkSum == 0) {

                        // é˜²æ­¢æ‹†åŒ…å¯¼è‡´æ•°é‡ä¸å¤Ÿ
                        if (in.readableBytes() < len) {
                            in.resetReaderIndex();
                            return;
                        }

                        byte[] bytes = new byte[len];
                        // è¯»å– len ä¸ªå­—èŠ‚ï¼Œé¿å…ç²˜åŒ…é—®é¢˜
                        for (int i = 0; i < len; i++) {
                            bytes[i] = in.readByte();
                        }
                        // Java é»˜è®¤åºåˆ—åŒ–
                        // è¿™é‡Œå¯ä»¥åŸºäºŽç­–ç•¥æ¨¡å¼é‡‡ç”¨å…¶ä»–åºåˆ—åŒ–æ–¹å¼
                        ObjectInputStream inputStream =
                                new ObjectInputStream(new ByteArrayInputStream(bytes));
                        Object o = inputStream.readObject();
                        out.add(o);
                    }
                }
            }
        }
    }
}

