package novadb.log;

import novadb.common.Database;
import novadb.common.Debug;
import novadb.transaction.TransactionId;
import novadb.transaction.TransactionManager;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * @Author happysnaker
 * @Date 2022/11/30
 * @Email happysnaker@foxmail.com
 */
public class Recovery {

    /**
     * æ¢å¤ä¾‹ç¨‹
     */
    public static void recovery() throws Exception {
        Debug.log("Run recovery...");
        Set<TransactionId> set = new HashSet<>();

        // é‡åšæ‰€æœ‰é¡µ LSN å°äºŽ redo LSN çš„é¡µï¼Œç”± redoIfNecessary é©±åŠ¨
        Iterator<RedoLog> it = Database.getLogBuffer().iterator();
        while (it.hasNext()) {
            RedoLog next = it.next();
            next.redoIfNecessary();
            set.add(next.xid());
        }


        // å›žæ»šæ‰€æœ‰æœªæäº¤çš„äº‹åŠ¡
        TransactionManager tm = Database.getTransactionManager();
        for (TransactionId tid : tm.getActiveTransactions()) {
            Debug.log("Rollback uncommitted xid " + tid);
            tm.rollbackByRecovery(tid);

            // äº¤ç”±é‡åšæ—¥å¿—è¿›è¡Œé‡åšï¼Œä»–å¿…é¡»é‡åšä»»ä½•é¡µé¢ï¼Œå› æ­¤ LSN è¢«è®¾ç½®ä¸ºæ— ç©·
            AbortRedoLog redoLog = new AbortRedoLog(tid);
            redoLog.setLsn(Long.MAX_VALUE);
            redoLog.redoIfNecessary();
            set.add(tid);
        }

        // é‡Šæ”¾æ‰€æœ‰é”
        for (TransactionId tid : set) {
            Database.getBufferPool().transactionReleaseLock(tid);
        }

        // æ‰§è¡Œä¸€æ¬¡æ¨¡ç³Šæ£€æŸ¥ç‚¹æŽ¨è¿›
        Database.getCheckPoint().fuzzleCheckPoint();
    }
}

