package novadb.storage;

import novadb.common.DbSerializable;
import novadb.transaction.TransactionId;

import java.util.List;

/**
 * ç£ç›˜ä¸­çš„æŽ¥å£é¡µé¢
 *
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
public interface Page extends DbSerializable {


    /**
     * èŽ·å–é¡µé¢çš„ ID
     *
     * @return é¡µé¢ ID
     */
    PageId getPageId();

    /**
     * èŽ·å–æ­¤é¡µé¢ä¸Šèƒ½å®¹çº³æœ€å¤šçš„æ¡ç›®æ•°
     *
     * @return æ­¤é¡µé¢ä¸Šèƒ½å®¹çº³æœ€å¤šçš„æ¡ç›®æ•°
     */
    int getMaxNumEntries();

    /**
     * èŽ·å–æ­¤é¡µé¢ä¸Šç©ºé—²çš„æ’æ§½
     * <P>å¦‚æžœå­é¡µé¢æ²¡æœ‰ä½¿ç”¨æ’æ§½æ³•ï¼Œåˆ™è°ƒç”¨æ­¤æ–¹æ³•åº”è¯¥ä¼šæŠ›å‡ºä¸€ä¸ªå¼‚å¸¸</P>
     * @return æ­¤é¡µé¢ä¸Šç©ºé—²æ’æ§½åˆ—è¡¨ï¼Œå¦‚æžœæ²¡æœ‰ï¼Œè¿”å›žç©ºåˆ—è¡¨è€Œä¸æ˜¯ null
     */
    List<Integer> getEmptySlots();

    /**
     * è®¾ç½®é¡µé¢æ˜¯å¦å¼„è„
     *
     * @param dirty è„
     */
    void markDirty(boolean dirty);

    /**
     * @return é¡µé¢æ˜¯å¦ä¸ºè„é¡µ
     */
    boolean isDirty();

    /**
     * @return ç»™å®šçº¿ç¨‹æ˜¯å¦æŒæœ‰è¯»é”
     */
    boolean hasReadLock(TransactionId tid);


    /**
     * @return ç»™å®šçº¿ç¨‹æ˜¯å¦æŒæœ‰å†™é”
     */
    boolean hasWriteLock(TransactionId tid);


    /**
     * ä»¥è¯»è€…æ¨¡å¼é”å®šé¡µé¢ï¼Œè¿™ä¼šå¯¼è‡´å µå¡žï¼Œç›¸åŒäº‹åŠ¡å¤šæ¬¡åŠ é”æ˜¯å¯é‡å…¥çš„ï¼Œ<strong>ä½†äº‹åŠ¡åªå…è®¸é‡Šæ”¾ä¸€æ¬¡é”</strong>
     * <br>å¦‚æžœåŒäº‹åŠ¡æŒæœ‰å†™é”ï¼Œè¿™ä¸ªè¯»é”å°†æ˜¯å¯é‡å…¥çš„
     *
     * @param timeoutMillis è¶…æ—¶æ—¶é—´ï¼Œæ¯«ç§’ï¼Œä¸º 0 æ—¶è¡¨ç¤ºæ— é™å µå¡ž
     * @return è¿”å›žå®ƒåœ¨æŒ‡å®šæ—¶é—´å†…æ˜¯å¦æˆåŠŸèŽ·å–é”
     */
    boolean tryReadLock(TransactionId tid, long timeoutMillis);


    /**
     * ä»¥å†™è€…æ¨¡å¼é”å®šé¡µé¢ï¼Œè¿™ä¼šå¯¼è‡´å µå¡žï¼Œç›¸åŒäº‹åŠ¡å¤šæ¬¡åŠ é”æ˜¯å¯é‡å…¥çš„ï¼Œ<strong>ä½†äº‹åŠ¡åªå…è®¸é‡Šæ”¾ä¸€æ¬¡é”</strong>
     * <br>å¦‚æžœåŒäº‹åŠ¡æŒæœ‰è¯»é”ï¼Œè¿™ä¸ªæ–¹æ³•ä¹Ÿå°†å µå¡ž
     *
     * @param timeoutMillis è¶…æ—¶æ—¶é—´ï¼Œæ¯«ç§’ï¼Œä¸º 0 æ—¶è¡¨ç¤ºæ— çº¿å µå¡ž
     * @return è¿”å›žå®ƒåœ¨æŒ‡å®šæ—¶é—´å†…æ˜¯å¦æˆåŠŸèŽ·å–é”
     */
    boolean tryWriteLock(TransactionId tid, long timeoutMillis);


    /**
     * ä»¥å†™è€…æ¨¡å¼é”å®šé¡µé¢ï¼Œè¿™ä¼šå¯¼è‡´å µå¡žï¼Œç›¸åŒäº‹åŠ¡å¤šæ¬¡åŠ é”æ˜¯å¯é‡å…¥çš„ï¼Œ<strong>ä½†äº‹åŠ¡åªå…è®¸é‡Šæ”¾ä¸€æ¬¡é”</strong>
     * <br>å¦‚æžœåŒäº‹åŠ¡æŒæœ‰è¯»é”ï¼Œè¿™ä¸ªæ–¹æ³•ä¹Ÿå°†å µå¡ž
     */
    void writeLock(TransactionId tid);

    /**
     * ä»¥è¯»è€…æ¨¡å¼é”å®šé¡µé¢ï¼Œè¿™ä¼šå¯¼è‡´å µå¡žï¼Œç›¸åŒäº‹åŠ¡å¤šæ¬¡åŠ é”æ˜¯å¯é‡å…¥çš„ï¼Œ<strong>ä½†äº‹åŠ¡åªå…è®¸é‡Šæ”¾ä¸€æ¬¡é”</strong>
     * <br>å¦‚æžœåŒäº‹åŠ¡æŒæœ‰å†™é”ï¼Œè¿™ä¸ªè¯»é”å°†æ˜¯å¯é‡å…¥çš„ï¼Œäº‹åŠ¡å°†åŒæ—¶æŒæœ‰ä¸¤æŠŠé”
     */
    void readLock(TransactionId tid);


    /**
     * ä»¥è¯»è€…æ¨¡å¼é‡Šæ”¾é¡µé¢
     *
     * @throws IllegalMonitorStateException å¦‚æžœäº‹åŠ¡æ²¡æœ‰æŒæœ‰é”
     */
    void readUnLock(TransactionId tid);


    /**
     * ä»¥å†™è€…æ¨¡å¼é‡Šæ”¾é¡µé¢
     *
     * @throws IllegalMonitorStateException å¦‚æžœäº‹åŠ¡æ²¡æœ‰æŒæœ‰é”
     */
    void writeUnLock(TransactionId tid);
}

