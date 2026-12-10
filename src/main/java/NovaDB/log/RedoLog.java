package novadb.log;

import novadb.common.ByteArray;
import novadb.common.DbSerializable;
import novadb.exception.DbException;
import novadb.storage.PageId;
import novadb.transaction.TransactionId;

import java.text.ParseException;
import java.util.NoSuchElementException;

/**
 * é‡åšæ—¥å¿—æ˜¯æ•°æ®åº“å´©æºƒæ¢å¤çš„å…³é”®
 *
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
public interface RedoLog extends DbSerializable {
    /**
     * å ä½æ—¥å¿—
     */
    byte SPACE_REDO = 0;
    /**
     * ç”±è®°å½•æ’å…¥äº§ç”Ÿçš„é‡åšæ—¥å¿—
     */
    byte INSET_REDO = 1;
    /**
     * ç”± Undo Log æ’å…¥äº§ç”Ÿçš„é‡åšæ—¥å¿—
     */
    byte INSET_UNDO_REDO = 2;
    /**
     * ç”±è®°å½•åˆ é™¤äº§ç”Ÿçš„é‡åšæ—¥å¿—
     */
    byte DELETE_REDO = 3;
    /**
     * ç”±è®°å½•æ›´æ–°äº§ç”Ÿçš„é‡åšæ—¥å¿—
     */
    byte UPDATE_REDO = 4;
    /**
     * æ ‡è¯†ä¸€ä¸ªäº‹åŠ¡å›žæ»š
     */
    byte TRANSACTION_ABORT = 5;

    /**
     * è®¾ç½®æ­¤æ—¥å¿—çš„ LSN
     * @param lsn å¾…è®¾ç½®çš„ LSNï¼Œå¦‚æžœå‚æ•°ç»™å®šçš„ lsn æ²¡æœ‰é¡µåŽŸæ¥çš„å¤§ï¼Œåˆ™ä»€ä¹ˆä¹Ÿä¸åš
     */
    void setLsn(long lsn);

    /**
     * èŽ·å–æ—¥å¿—ä¸Šçš„ LSN
     * @return LSN
     */
    long getLsn();

    /**
     * è¿”å›žæ­¤é‡åšæ—¥å¿—çš„ç±»åž‹
     *
     * @return ç±»åž‹
     */
    byte getType();


    /**
     * è¿”å›žæ­¤é‡åšæ—¥å¿—çš„å¤§å°
     *
     * @return å¤§å°
     */
    int size();


    /**
     * æ ¹æ®æ­¤é‡åšæ—¥å¿—è¿›è¡Œé‡åšï¼Œé‡åšæ˜¯ä¸€æ¬¡å¹‚ç­‰çš„æ“ä½œ
     * <P><strong>å¯¹äºŽé‡åšé¡µé¢ LSN å¤§äºŽç­‰äºŽä»–ä»¬è‡ªèº«çš„é¡µé¢ï¼Œä¸åº”è¯¥é‡åš</strong></P>
     * @throws DbException ä»»ä½•å¼‚å¸¸æŠ›å‡º
     */
    void redoIfNecessary() throws DbException;


    /**
     * è¿”å›žæ­¤é‡åšæ—¥å¿—çš„äº‹åŠ¡ ID
     *
     * @return äº‹åŠ¡
     */
    TransactionId xid();

    /**
     * èŽ·å–å¾…é‡åšæ•°æ®æ‰€å¤„çš„é¡µ ID
     *
     * @return å¾…é‡åšæ•°æ®æ‰€å¤„çš„é¡µ ID
     */
    PageId getPageId();


    /**
     * ä»Žå­—èŠ‚æ•°ç»„è§£æžä¸‹ä¸€ä¸ªé‡åšæ—¥å¿—ï¼Œæ­¤æ–¹æ³•ä¼šå°†è¯»å–ç‚¹æŽ¨åŠ¨ {@link #size()} å­—èŠ‚
     *
     * @param byteArray å­—èŠ‚æ•°ç»„
     * @return é‡åšæ—¥å¿—ï¼Œå¦‚æžœæ˜¯ {@link #SPACE_REDO} ï¼Œåˆ™è¿”å›ž null
     * @throws NoSuchElementException è¯»åˆ°æœ«å°¾
     */
    static RedoLog parse(ByteArray byteArray) throws ParseException {
        if (!byteArray.hasNextInt()) {
            throw new NoSuchElementException();
        }
        byte type = byteArray.readByte(byteArray.getReadPos() + Integer.BYTES);
        return switch (type) {
            case SPACE_REDO -> {
                // æŽ¨è¿›è¯»æŒ‡é’ˆ
                int size = byteArray.readInt();
                byteArray.readByteArray(size);
                yield null;
            }
            case INSET_REDO, INSET_UNDO_REDO -> new InsertRedoLog(byteArray);
            case UPDATE_REDO -> new UpdateRedoLog(byteArray);
            case DELETE_REDO -> new DeleteRedoLog(byteArray);
            case TRANSACTION_ABORT -> new AbortRedoLog(byteArray);
            default -> throw new IllegalStateException("Unexpected value: " + type);
        };
    }
}

