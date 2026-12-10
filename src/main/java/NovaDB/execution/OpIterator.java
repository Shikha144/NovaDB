package novadb.execution;

import novadb.exception.DbException;
import novadb.storage.Record;
import novadb.storage.TableDesc;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * HelloDb ä¸­çš„è¿ç®—ç¬¦ï¼ŒæŽ¥å—ä¸€äº›è¿ç®—ç¬¦ä½œä¸ºè¾“å‡ºï¼Œå¹¶å°†å®ƒä»¬è¿‡æ»¤æˆ–è½¬æ¢ä¸ºå¦ä¸€ä¸ªè¿ç®—ç¬¦ï¼Œ<strong>è¿ç®—ç¬¦åªæœ‰åœ¨æ‰“å¼€åŽæ‰ä¼šå¼€å§‹å·¥ä½œ</strong>ï¼Œ
 * è¿™æ„å‘³ç€å¯ä»¥æå‰æž„é€ è¿ç®—ç¬¦è€Œä¸å¿…æ‹…å¿ƒä»–ä»¬æå‰å¼€å§‹å·¥ä½œ
 *
 * <P><strong>æ‰€æœ‰è¿ç®—ç¬¦éƒ½ä¸æ˜¯çº¿ç¨‹å®‰å…¨çš„</strong>ï¼Œç»è¿ç®—ç¬¦è®¡ç®—è¾“å‡ºçš„è¿ç®—ç¬¦å…ƒæ•°æ®ä¸ŽåŽŸå…ˆçš„è¾“å…¥å¯èƒ½ä¸ä¸€è‡´ï¼Œæ¨¡å¼ä¹Ÿå¯èƒ½å‘ç”Ÿæ”¹å˜</P>
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public interface OpIterator extends Serializable {
    /**
     * æ‰“å¼€è¿­ä»£å™¨ã€‚è¿™å¿…é¡»åœ¨ä»»ä½•å…¶ä»–æ–¹æ³•ä¹‹å‰è°ƒç”¨ã€‚
     *
     * @throws DbException å½“æ‰“å¼€è®¿é—®æ•°æ®åº“æ—¶å‡ºçŽ°é—®é¢˜ã€‚
     */
    void open() throws DbException;

    /**
     * å¦‚æžœè¿­ä»£å™¨æœ‰æ›´å¤šè®°å½•ï¼Œåˆ™è¿”å›ž trueã€‚
     *
     * @return true å¦‚æžœè¿­ä»£å™¨æœ‰æ›´å¤šè®°å½•ã€‚
     * @throws IllegalStateException å¦‚æžœè¿­ä»£å™¨è¿˜æ²¡æœ‰æ‰“å¼€
     */
    boolean hasNext() throws DbException;

    /**
     * ä»Žè¿ç®—ç¬¦è¿”å›žä¸‹ä¸€æ¡è®°å½•ï¼ˆé€šå¸¸é€šè¿‡ä»Žå­è¿ç®—ç¬¦æˆ–è®¿é—®æ–¹æ³•è¯»å–æ¥å®žçŽ°ï¼‰ã€‚
     *
     * @return è¿­ä»£ä¸­çš„ä¸‹ä¸€ä¸ªè®°å½•ã€‚
     * @throws NoSuchElementException å¦‚æžœæ²¡æœ‰æ›´å¤šè®°å½•ã€‚
     * @throws IllegalStateException  å¦‚æžœè¿­ä»£å™¨è¿˜æ²¡æœ‰æ‰“å¼€
     */
    Record next() throws DbException, NoSuchElementException;

    /**
     * å°†è¿­ä»£å™¨é‡ç½®ä¸ºå¼€å§‹ã€‚
     *
     * @throws DbException           å½“ä¸æ”¯æŒå€’å¸¦æ—¶ã€‚
     * @throws IllegalStateException å¦‚æžœè¿­ä»£å™¨è¿˜æ²¡æœ‰æ‰“å¼€
     */
    void rewind() throws DbException;

    /**
     * è¿”å›žä¸Žæ­¤ OpIterator å…³è”çš„ TableDescã€‚
     * <P>ä¾‹å¦‚è¿žæŽ¥æ“ä½œåº”è¯¥è¿”å›žä¸¤è¡¨è¿žæŽ¥çš„è¡¨æ¨¡å¼</P>
     * @return ä¸Žæ­¤ OpIterator å…³è”çš„ TableDesc
     */
    TableDesc getTableDesc();

    /**
     * å…³é—­è¿­ä»£å™¨ã€‚å½“è¿­ä»£å™¨å…³é—­æ—¶ï¼Œè°ƒç”¨ next()ã€hasNext() æˆ– rewind() åº”è¯¥å› æŠ›å‡º IllegalStateException è€Œå¤±è´¥ã€‚
     * <br><strong>è¯·æ³¨æ„ï¼Œå½“æ‰‹åŠ¨è°ƒç”¨è¿­ä»£å™¨å…³é—­æ—¶ï¼Œå†æ¬¡æ‰“å¼€è¿­ä»£å™¨å¯èƒ½æ— æ³•è¢«ä¿è¯è¿­ä»£å™¨çš„æ­£å¸¸å·¥ä½œï¼Œ
     * æ¢å¥è¯è¯´ï¼Œå½“æ­¤æ–¹æ³•è¢«è°ƒç”¨æ—¶ï¼Œæ„å‘³ç€æ­¤å¯¹è±¡çš„ç”Ÿå‘½åº”è¯¥èµ°åˆ°å°½å¤´</strong>
     */
    void close() throws DbException;

    /**
     * è°ƒç”¨æ­¤è¿­ä»£å™¨ï¼Œå¹¶è°ƒç”¨è¿­ä»£å™¨éåŽ†å…ƒç»„ï¼Œå¹¶å°è£…ä¸ºæ•°ç»„è¿”å›ž
     *<p><strong>æ­¤æ–¹æ³•ä¸ä¼šè°ƒç”¨ open å’Œ close æ–¹æ³•ï¼Œå­ç±»å¿…é¡»ä¿è¯è¿­ä»£å™¨çš„æ‰“å¼€ä¸Žå…³é—­</strong></p>
     * <P>æ­¤æ–¹æ³•ä¸ä¼šé‡ç½®è¿­ä»£å™¨ï¼Œ<strong>å®ƒå°†ä»Žå½“å‰ä½ç½®å¼€å§‹éåŽ†</strong></P>
     * @return ç”±æ­¤è¿­ä»£å™¨éåŽ†å¾—åˆ°çš„æ‰€æœ‰å…ƒç»„æ•°ç»„
     */
    default Record[] getRecordAr() throws  DbException {
        List<Record> Records = new ArrayList<>();
        while (this.hasNext()) {
            Records.add(this.next());
        }
        return Records.toArray(new Record[0]);
    }
}


