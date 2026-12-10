package novadb.transport;


import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;

import static novadb.common.Database.PHANTOM_NUMBER;
import static novadb.common.Database.VERSION;


/**
 * @author Happysnaker
 * @description
 * @date 2022/3/1
 * @email happysnaker@foxmail.com
 */
public class Encoder extends MessageToByteEncoder {


    @Override
    protected void encode(ChannelHandlerContext ctx, Object msg, ByteBuf out) throws Exception {
        // Java é»˜è®¤åºåˆ—åŒ–æ–¹å¼
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        ObjectOutputStream stream = new ObjectOutputStream(byteArrayOutputStream);
        stream.writeObject(msg);
        byte[] bytes = byteArrayOutputStream.toByteArray();
        int len = bytes.length;

        // å¹»æ•° 2 å­—èŠ‚
        out.writeShort(PHANTOM_NUMBER);

        // ç‰ˆæœ¬ 1 å­—èŠ‚
        out.writeByte(VERSION);

        // æ¶ˆæ¯ä½“é•¿åº¦ 4 å­—èŠ‚
        out.writeInt(len);

        // ä¸€å­—èŠ‚åç åŠ æ³•æ ¡éªŒå’Œ
        byte checkSum = 0;
        checkSum = InverseAddition.inverseSummation(checkSum, PHANTOM_NUMBER);
        checkSum = InverseAddition.inverseSummation(checkSum, VERSION);
        checkSum = InverseAddition.inverseSummation(checkSum, len);
        checkSum = (byte) ~checkSum;
        out.writeByte(checkSum);

        // åºåˆ—åŒ–åŽçš„æ¶ˆæ¯
        out.writeBytes(bytes);
    }
}

