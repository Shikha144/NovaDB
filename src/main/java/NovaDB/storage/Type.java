package novadb.storage;

import novadb.common.ByteArray;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.Serializable;
import java.text.ParseException;

/**
 * è¡¨ç¤º HelloDB ä¸­ç±»åž‹çš„ç±»ã€‚ç±»åž‹æ˜¯æ­¤ç±»å®šä¹‰çš„é™æ€å¯¹è±¡ï¼Œä»»ä½•ä¸€ç§ç±»åž‹éƒ½æ˜¯å®šé•¿çš„
 *
 * @Author happysnaker
 * @Date 2022/11/16
 * @Email happysnaker@foxmail.com
 */

public enum Type implements Serializable {
    INT_TYPE() {
        @Override
        public int getLen() {
            return 4;
        }

        @Override
        public Field parse(ByteArray byteAr) throws ParseException {
            return new IntField(byteAr.readInt());
        }
    }, DOUBLE_TYPE {
        @Override
        public int getLen() {
            return 8;
        }

        @Override
        public Field parse(ByteArray byteAr) throws ParseException {
            return new DoubleField(byteAr.readDouble());
        }
    }, STRING_TYPE() {
        @Override
        public int getLen() {
            return STRING_LEN + 4;
        }

        @Override
        public Field parse(ByteArray byteAr) throws ParseException {
            int len = 0;
            ByteArray data = byteAr.readByteArray(getLen());
            try {
                len = data.readInt();
            } catch (Exception e) {
                e.printStackTrace();
            }
            assert len <= STRING_LEN;
            return new StringField(data.readString(len));
        }
    };

    public static final int STRING_LEN = 256;


    /**
     * @return å­˜å‚¨è¿™ç§ç±»åž‹çš„å­—æ®µæ‰€éœ€çš„å­—èŠ‚æ•°ã€‚
     */
    public abstract int getLen();

    /**
     * ä»Žå­—èŠ‚æ•°ç»„å½“å‰è¯»å–ç‚¹è§£æžå­—æ®µï¼Œè¿™ä¼šå¯¼è‡´è¯»å–ç‚¹å‘åŽç§»åŠ¨ {@link #getLen()} ä¸ªé•¿åº¦
     *
     * @param byteAr å­—èŠ‚æ•°ç»„
     * @return è§£æžå‡ºçš„å­—æ®µ
     * @throws ParseException
     */
    public abstract Field parse(ByteArray byteAr) throws ParseException;
}

