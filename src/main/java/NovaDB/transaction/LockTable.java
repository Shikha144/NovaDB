package novadb.transaction;

import novadb.exception.DeadLockException;
import novadb.storage.RecordId;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * æ­¤ç±»æ˜¯ Db ä¸­è¡Œè®°å½•é”èŽ·å–ä¸Žé‡Šæ”¾çš„å…¥å£
 *
 * @Author happysnaker
 * @Date 2022/12/3
 * @Email happysnaker@foxmail.com
 */
public class LockTable {
    /**
     * è¡¨ç¤ºäº‹åŠ¡æŒæœ‰é‚£äº›é”
     */
    private final Map<TransactionId, Set<RecordLock>> transactionHoldMap = new ConcurrentHashMap<>();
    /**
     * è¡¨ç¤ºè¡Œè®°å½•è¢«å“ªä¸ªäº‹åŠ¡æ‰€å æœ‰
     */
    private final Map<RecordId, TransactionId> lockTable = new ConcurrentHashMap<>();
    /**
     * äº‹åŠ¡æ­£åœ¨ç­‰å¾…å“ªäº›è®°å½•
     */
    private final Map<TransactionId, RecordId> waitTable = new ConcurrentHashMap<>();


    /**
     * åˆ¤æ–­å½“å‰å›¾ä¸­æ˜¯å¦å­˜åœ¨æ­»é”
     * <P>ç”±äºŽè¦èŽ·å–å½“å‰å›¾çš„ä¸€è‡´æ€§å¿«ç…§ï¼Œå› æ­¤éœ€è¦åŠ é”</P>
     *
     * @return æ˜¯å¦å«æœ‰æ­»é”
     */
    private synchronized boolean hasDeadLock() {
        // ç”Ÿæˆç­‰å¾…å›¾ï¼Œè¾¹ x-> y è¡¨ç¤ºäº‹åŠ¡ x æ­£åœ¨ç­‰å¾…äº‹åŠ¡ y
        // æ‹“æ‰‘æŽ’åºæ£€æµ‹çŽ¯
        Map<TransactionId, Set<TransactionId>> graph = new HashMap<>();
        Map<TransactionId, Integer> degree = new HashMap<>(); // å…¥åº¦
        for (Map.Entry<TransactionId, RecordId> it : waitTable.entrySet()) {
            TransactionId hold = lockTable.get(it.getValue());
            if (hold != null) {
                graph.putIfAbsent(it.getKey(), new HashSet<>());
                graph.putIfAbsent(hold, new HashSet<>());       // è®© graph å­˜å‚¨æ‰€æœ‰çš„èŠ‚ç‚¹
                graph.get(it.getKey()).add(hold);
                degree.put(hold, degree.getOrDefault(hold, 0) + 1);
            }
        }

        // å­˜å‚¨æ‰€æœ‰å…¥åº¦ä¸º 0 çš„èŠ‚ç‚¹
        Deque<TransactionId> stk = new ArrayDeque<>();
        for (TransactionId tid : graph.keySet()) {
            if (degree.getOrDefault(tid, 0) == 0) {
                stk.push(tid);
            }
        }
        int count = 0;
        while (!stk.isEmpty()) {
            TransactionId pop = stk.pop();
            count++;
            for (TransactionId y : graph.get(pop)) {
                degree.put(y, degree.getOrDefault(y, 0) - 1);
                if (degree.get(y) == 0) {
                    stk.push(y);
                }
            }
        }
        return count != graph.size();
    }

    /**
     * äº‹åŠ¡å°è¯•åœ¨è¡Œè®°å½•ä¸ŠèŽ·å–ä¸€ä¸ªé”
     *
     * @param recordId è¡Œè®°å½•
     * @throws DeadLockException å¦‚æžœæ£€æµ‹åˆ°æ­»é”
     */
    public void lock(TransactionId tid, RecordId recordId) throws DeadLockException {
        RecordLock lock = RecordLock.getInstance(recordId, tid);
        if (lock.tryLock(tid)) {
            transactionHoldMap.putIfAbsent(tid, new HashSet<>());
            transactionHoldMap.get(tid).add(lock);
            lockTable.put(recordId, tid);
            return;
        }

        waitTable.put(tid, recordId);
        if (hasDeadLock()) {
            // æ­»é”å‘ç”Ÿ
            waitTable.remove(tid);
            RecordLock.free(recordId, tid);
            throw new DeadLockException(tid + " try lock " + recordId + ", but deadlock happen.");
        }

        // å µå¡žèŽ·å–é”
        lock.lock(tid);

        // èŽ·å–é”æˆåŠŸ
        waitTable.remove(tid);
        transactionHoldMap.putIfAbsent(tid, new HashSet<>());
        transactionHoldMap.get(tid).add(lock);
        lockTable.put(recordId, tid);
    }


    /**
     * äº‹åŠ¡ç»“æŸæ—¶éœ€è¦é‡Šæ”¾æ‰€æœ‰çš„è¡Œè®°å½•é”
     *
     * @param tid äº‹åŠ¡
     */
    public void releaseAll(TransactionId tid) {
        for (var lock : new HashSet<>(transactionHoldMap.getOrDefault(tid, new HashSet<>()))) {
            lock.unLock(tid);
            transactionHoldMap.get(tid).remove(lock);
            lockTable.remove(lock.getRecordId());
            RecordLock.free(lock.getRecordId(), tid);
        }
    }

    /**
     * äº‹åŠ¡é‡Šæ”¾æŸä¸ªè®°å½•ä¸Šçš„é”ï¼Œè¿™æ˜¯ä¸ªå±é™©çš„æ“ä½œ
     * @param tid äº‹åŠ¡
     * @param recordId è®°å½•
     * @throws IllegalMonitorStateException å¦‚æžœæœªæŒæœ‰é”
     */
    public void unsafeUnLock(TransactionId tid, RecordId recordId) throws IllegalMonitorStateException {
        var lock = RecordLock.getInstance(recordId, tid);
        if (lock.holdLock(tid)) {
            throw new IllegalMonitorStateException();
        }
        lock.unLock(tid);
        transactionHoldMap.get(tid).remove(lock);
        lockTable.remove(lock.getRecordId());
        RecordLock.free(lock.getRecordId(), tid);
    }

    /**
     * äº‹åŠ¡æ˜¯å¦æŒæœ‰é”
     */
    public boolean holdLock(TransactionId tid, RecordId recordId) {
        return RecordLock.getInstance(recordId, tid).holdLock(tid);
    }


    /**
     * è¡Œè®°å½•è¢«è°é”å®š
     * @param recordId è®°å½•
     * @return é”å®šçš„äº‹åŠ¡ï¼Œå¯èƒ½ null
     */
    public TransactionId holdLock(RecordId recordId) {
        return lockTable.get(recordId);
    }
}

