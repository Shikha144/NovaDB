package novadb.transaction;

import novadb.common.Database;
import novadb.storage.Record;
import lombok.Getter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @param trxList    æ´»è·ƒäº‹åŠ¡åˆ—è¡¨
 * @param upLimitId  æ´»è·ƒçš„äº‹åŠ¡åˆ—è¡¨ä¸­æœ€å°çš„äº‹åŠ¡ ID
 * @param lowLimitId å°šæœªåˆ†é…çš„ä¸‹ä¸€ä¸ªäº‹åŠ¡ ID
 * @param currentId  ç”³è¯· ReadView çš„äº‹åŠ¡ ID
 * @Author happysnaker
 * @Date 2022/12/3
 * @Email happysnaker@foxmail.com
 */
public record ReadView(@Getter Set<TransactionId> trxList, @Getter TransactionId upLimitId,
                       @Getter TransactionId lowLimitId, @Getter TransactionId currentId) {

    /**
     * åˆ¤æ–­è®°å½•æ˜¯å¦å¯¹æ­¤è¯»è§†å›¾å¯è§
     * @param record è®°å½•
     * @return çœŸåˆ™å¯è§
     */
    public boolean isVisible(Record record) {
        // è¶…çº§äº‹åŠ¡ï¼Œæ°¸è¿œå¯è§
        if (currentId.getXid() < 0) {
            return true;
        }

        TransactionId x = record.getLastModify();
        if (x == null) {
            throw new IllegalArgumentException("æ­¤è®°å½•çš„äº‹åŠ¡ ID ä¸ºç©º");
        }
        // å½“å‰äº‹åŠ¡ä¿®æ”¹ï¼Œè‚¯å®šå¯è§
        if (x.equals(currentId)) {
            return true;
        }
        // x åœ¨äº‹åŠ¡å¼€å§‹åŽåˆ†é…ï¼Œè¿™å¯¹äº‹åŠ¡ä¸å¯è§
        else if (x.getXid() >= lowLimitId().getXid()) {
            return false;
        }
        // x æ¯”æ´»è·ƒäº‹åŠ¡æ›´æ–°ï¼Œè¯´æ˜Žå·²æäº¤ï¼Œå¯è§
        else if (x.getXid() < upLimitId.getXid()) {
            return true;
        }
        // å¦åˆ™çœ‹çœ‹ x æ˜¯å¦è¿˜æœªæäº¤
        else {
            return !trxList().contains(x);
        }
    }


    public static final int READ_COMMIT = 1;

    public static final int READ_REPEAT = 2;

    /**
     * å½“å‰å†…å­˜ä¸­çš„ç‰ˆæœ¬å¿«ç…§ï¼Œä»¥è®¿é—®é¡ºåºæŽ’åº
     */
    static final Map<TransactionId, ReadView> readViewMap = new LinkedHashMap<>(16, 0.75f, true);


    /**
     * äº‹åŠ¡å®Œæˆæ—¶éœ€è¦ç§»é™¤
     *
     * @param tid
     */
    public synchronized static void release(TransactionId tid) {
        readViewMap.remove(tid);
    }

    /**
     * é™æ€æ–¹æ³•ï¼ŒèŽ·å–è¯»è§†å›¾ï¼Œè¿™åº”è¯¥ç”±æ‰€æœ‰è¿ç®—ç¬¦çš„æºå¤´ {@link novadb.execution.BTreeSeqScan} è°ƒç”¨ <P>
     * <p>
     * æ­¤æ–¹æ³•ä¼šæ ¹æ®éš”ç¦»çº§åˆ«ä¸åŒä½¿ç”¨ä¸åŒçš„é€»è¾‘ï¼š
     * <ul>
     *     <li>å¯¹äºŽè¯»å·²æäº¤ï¼Œæ­¤æ–¹æ³•æ€»æ˜¯ä¼šåˆ›å»ºæœ€æ–°çš„ç‰ˆæœ¬å¿«ç…§</li>
     *     <li>å¯¹äºŽå¯é‡å¤è¯»ï¼Œæ­¤æ–¹æ³•æ€»æ˜¯ä¼šè¿”å›žç¬¬ä¸€æ¬¡ä¸ºäº‹åŠ¡åˆ›å»ºçš„ç‰ˆæœ¬å¿«ç…§</li>
     * </ul>
     *
     * @param tid   è°ƒç”¨äº‹åŠ¡
     * @param level éš”ç¦»çº§åˆ«ï¼Œ{@link #READ_COMMIT}ã€{@link #READ_REPEAT}
     * @return åˆé€‚çš„ç‰ˆæœ¬å¿«ç…§
     */
    public static synchronized ReadView createReadView(TransactionId tid, int level) {
        if (level != READ_COMMIT && level != READ_REPEAT) {
            throw new IllegalArgumentException("ä¸æ”¯æŒçš„éš”ç¦»çº§åˆ« " + level);
        }
        ReadView rv = readViewMap.get(tid);
        if (rv != null && level == READ_REPEAT) {
            return rv;
        }

        long limitId = Database.getTransactionManager().getLowLimitId();
        Set<TransactionId> set = Database.getTransactionManager().getActiveTransactions();
        rv = new ReadView(
                set.stream().filter(p -> p.getXid() < limitId).collect(Collectors.toSet()),
                set.isEmpty() ? new TransactionId(-1) :
                        set.stream().sorted((a, b) -> (int) (a.getXid() - b.getXid())).iterator().next(),
                new TransactionId(limitId),
                tid
        );
        readViewMap.put(tid, rv);
        return rv;
    }

    /**
     * èŽ·å–æœ€æ—©åˆ›å»ºå¹¶ä¸”å°šæœªå›žæ”¶çš„è¯»è§†å›¾ï¼Œä¾› {@link novadb.log.Purge} çº¿ç¨‹ä½¿ç”¨
     */
    public synchronized ReadView getEarliestReadView() {
        if (readViewMap.isEmpty()) {
            return null;
        }
        ReadView rv = null;
        for (Map.Entry<TransactionId, ReadView> it : readViewMap.entrySet()) {
            rv = it.getValue();
        }
        return rv;
    }
}

