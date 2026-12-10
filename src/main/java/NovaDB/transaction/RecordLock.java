package novadb.transaction;

import novadb.storage.RecordId;
import lombok.Getter;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * è¡Œè®°å½•é”
 *
 * @Author happysnaker
 * @Date 2022/12/3
 * @Email happysnaker@foxmail.com
 */
public class RecordLock {


    private final static Map<RecordId, RecordLock> recordLockPool = new HashMap<>();
    private final static Map<RecordId, Set<TransactionId>> referenceMap = new HashMap<>();
    public static final int POOL_SIZE_HOLDER = 1000;

    /**
     * {@link RecordLock} æ˜¯ä¸€ä¸ªå¯å˜çš„å¯¹è±¡ï¼Œæˆ‘ä»¬ç»ä¸èƒ½åœ¨å¯å˜å¯¹è±¡ä¸ŠåŠ é”ï¼Œæ­¤æ–¹æ³•å°† recordId æ˜ å°„åˆ°æ± ä¸­ä¸å¯å˜çš„å¯¹è±¡ä¸­ï¼Œ
     * è¿™æ˜¯èŽ·å– {@link RecordLock} çš„å”¯ä¸€å…¥å£ã€‚
     * <p>
     * ä¸ºäº†é˜²æ­¢æ± æ— é™åˆ¶çš„å¢žé•¿ï¼Œå½“æ± çš„å¤§å°è¶…è¿‡ä¸€å®šé™åˆ¶æ—¶ï¼Œæˆ‘ä»¬å°†é‡Šæ”¾é‚£äº›æ²¡æœ‰äº‹åŠ¡å¼•ç”¨çš„å¯¹è±¡ï¼Œè°ƒç”¨æ­¤æ–¹æ³•ä¼šå¢žåŠ å¯¹ {@link RecordLock} çš„å¼•ç”¨è®¡æ•°
     * <p>
     * ä½¿ç”¨æ± åŒ–æŠ€æœ¯æœ‰è®¸å¤šå¥½å¤„ï¼Œä¾‹å¦‚å¯ä»¥ç¡®ä¿äº‹åŠ¡å¼•ç”¨çš„æ˜¯åŒä¸€ä¸ªå¯¹è±¡ã€ä¾‹å¦‚å¯ä»¥é¿å…é¢‘ç¹åˆ›å»ºé”å¯¹è±¡
     *
     * @param recordId æƒ³è¦èŽ·å–çš„è¡Œè®°å½•é”å¯¹è±¡
     * @param tid å¾…å¼•ç”¨çš„äº‹åŠ¡
     * @return è¡Œè®°å½•é”å¯¹è±¡
     */
    public static RecordLock getInstance(RecordId recordId, TransactionId tid) {
        synchronized (RecordLock.recordLockPool) {
            RecordLock lock = recordLockPool.get(recordId);
            if (lock != null) {
                referenceMap.putIfAbsent(recordId, new HashSet<>());
                referenceMap.get(recordId).add(tid);
                return lock;
            }

            lock = new RecordLock(recordId);

            if (recordLockPool.size() >= POOL_SIZE_HOLDER) {
                for (RecordId rid : new HashSet<>(recordLockPool.keySet())) {
                    if (referenceMap.get(rid) == null || referenceMap.get(rid).isEmpty()) {
                        recordLockPool.remove(rid);
                    }
                }
            }

            recordLockPool.put(recordId, lock);
            referenceMap.putIfAbsent(recordId, new HashSet<>());
            referenceMap.get(recordId).add(tid);
            return lock;
        }
    }

    /**
     * é‡Šæ”¾äº‹åŠ¡å¯¹{@link RecordLock}çš„å¼•ç”¨ï¼Œä»¥ä¾¿ä»–ä»¬å¯ä»¥è¢«å›žæ”¶ï¼Œæ­¤æ–¹æ³•ä»…åœ¨æ£€æµ‹åˆ°æ­»é”æˆ–äº‹åŠ¡å®Œæˆæ—¶è°ƒç”¨
     */
    public static void free(RecordId rid, TransactionId tid) {
        synchronized (recordLockPool) {
            if (!referenceMap.getOrDefault(rid, new HashSet<>()).contains(tid)) {
                throw new IllegalMonitorStateException();
            }
            referenceMap.getOrDefault(rid, new HashSet<>()).remove(tid);
        }
    }

    @Getter
    private final RecordId recordId;

    private RecordLock(RecordId recordId) {
        this.recordId = recordId;
    }

    private volatile TransactionId owner = null;


    /**
     * åˆ¤æ–­ç»™å®šäº‹åŠ¡æ˜¯å¦æŒæœ‰é”
     *
     * @param tid äº‹åŠ¡
     */
    public boolean holdLock(TransactionId tid) {
        try {
            return owner != null && owner.equals(tid);
        } catch (NullPointerException e) {
            return false;
        }
    }

    /**
     * äº‹åŠ¡å°è¯•èŽ·å–é”ï¼ŒèŽ·å–å¤±è´¥æ—¶è¿”å›žè€Œä¸æ˜¯å µå¡žï¼Œ<b>åŒä¸€ä¸ªäº‹åŠ¡åº”è¯¥è¦ä¸²è¡Œè°ƒç”¨</b>
     *
     * @param tid äº‹åŠ¡
     * @return çœŸèŽ·å–æˆåŠŸï¼Œå‡èŽ·å–å¤±è´¥
     */
    public boolean tryLock(TransactionId tid) {
        if (holdLock(tid)) {
            return true;
        }
        synchronized (this) {
            if (owner == null) {
                owner = tid;
                return true;
            }
            return false;
        }
    }

    /**
     * äº‹åŠ¡èŽ·å–é”ï¼Œè¿™ä¼šå¯¼è‡´å µå¡žï¼Œ<b>åŒä¸€ä¸ªäº‹åŠ¡åº”è¯¥è¦ä¸²è¡Œè°ƒç”¨</b>
     *
     * @param tid
     */
    public void lock(TransactionId tid) {
        if (holdLock(tid)) {
            return;
        }
        synchronized (this) {
            while (owner != null) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            owner = tid;
        }
    }


    /**
     * äº‹åŠ¡é‡Šæ”¾é”ï¼Œè¿™åº”è¯¥è¦åœ¨äº‹åŠ¡ç»“æŸæ—¶è°ƒç”¨
     *
     * @param tid äº‹åŠ¡
     * @throws IllegalMonitorStateException å¦‚æžœäº‹åŠ¡æœªæŒæœ‰é”
     */
    public void unLock(TransactionId tid) throws IllegalMonitorStateException {
        if (!holdLock(tid)) {
            throw new IllegalMonitorStateException();
        }
        synchronized (this) {
            owner = null;
            notifyAll();
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RecordLock that)) return false;

        return getRecordId().equals(that.getRecordId());
    }

    @Override
    public int hashCode() {
        return getRecordId().hashCode();
    }

    public static void clear() {
        recordLockPool.clear();
        referenceMap.clear();
    }
}

