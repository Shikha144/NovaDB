package novadb.storage;


import novadb.common.ByteArray;
import novadb.common.DbSerializable;
import novadb.execution.Predicate;

import java.io.Serializable;

/**
 * SimpleDB ä¸­è¡Œè®°å½•å­—æ®µå€¼çš„æŽ¥å£ã€‚
 * @Author happysnaker
 * @Date 2022/11/16
 * @Email happysnaker@foxmail.com
 */
public interface Field extends DbSerializable {
    /**
     * å°†æ­¤å­—æ®µå¯¹è±¡çš„å€¼ä¸Žä¼ å…¥çš„å€¼è¿›è¡Œæ¯”è¾ƒï¼Œ<strong>ä¼ å…¥å­—æ®µå°†ä½œä¸ºå³ä¾§çš„æ“ä½œæ•°</strong>
     * <p>ä¾‹å¦‚æ­¤å­—æ®µå€¼ä¸º 3ï¼Œä¼ å…¥å‚æ•°ä¸º > å’Œ 2ï¼Œé‚£ä¹ˆæ­¤æ–¹æ³•è¿”å›ž 3 > 2ï¼Œå³ true</p>
     * <P><strong>è¯·æ³¨æ„ï¼Œint ä¸Ž double å­—æ®µåº”è¯¥å…·å¤‡å¯æ¯”æ€§</strong></P>
     * @param op æ“ä½œç¬¦
     * @param value ä¸Žæ­¤å­—æ®µè¿›è¡Œæ¯”è¾ƒçš„å€¼ï¼Œæ­¤å€¼ä½œä¸ºæ“ä½œæ•°
     * @return æ¯”è¾ƒç»“æžœæ˜¯å¦ä¸ºçœŸã€‚
     */
    boolean compare(Predicate.Op op, Field value);

    /**
     * è¿”å›žè¯¥å­—æ®µçš„ç±»åž‹ (see {@link Type})
     * @return è¯¥å­—æ®µçš„ç±»åž‹
     */
    Type getType();


    /**
     * èŽ·å–å­—æ®µçš„å€¼
     * @return è¿”å›žå­—æ®µçš„å€¼
     */
    Object getObject();
}
