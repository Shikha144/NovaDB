package novadb.transaction;

import novadb.common.ByteArray;
import novadb.common.Database;
import novadb.common.DbFile;
import novadb.exception.DbException;
import novadb.replication.RaftConfig;
import lombok.Getter;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * @Author happysnaker
 * @Date 2022/11/30
 * @Email happysnaker@foxmail.com
 */
public class TransactionManager {
    public static byte ABORT = 0;
    public static byte ACTIVE = 1;
    public static byte COMMITED = 2;

    public static final int HEAD_SIZE = 16;

    AtomicLong xid;

    @Getter
    DbFile dbFile;

    Set<TransactionId> activeSet = ConcurrentHashMap.newKeySet();

    public TransactionManager(DbFile dbFile) {
        this.dbFile = dbFile;

        try {
            if (dbFile.getLength() == 0) {
                dbFile.write(0, ByteArray.allocate(HEAD_SIZE).writeLong(0).writeLong(0));
            }
            xid = new AtomicLong(dbFile.read(0, 8).readLong());
            dbFile.setLength(HEAD_SIZE + xid.get() + 1);

            long activeSize = dbFile.read(8, 8).readLong();
            if (activeSize != 0) {
                for (long i = xid.get(); i > 0; i--) {
                    if (isActive(new TransactionId(i))) {
                        activeSet.add(new TransactionId(i));
                    }
                    if (activeSize == activeSet.size()) {
                        break;
                    }
                }
                if (activeSize != activeSet.size()) {
                    dbFile.write(8, ByteArray.allocate(8).writeLong(activeSet.size()));
                }
            }

        } catch (IOException | DbException e) {
            throw new RuntimeException(e);
        }
    }


    public long getLowLimitId() {
        return xid.get();
    }

    /**
     * å¼€å¯ä¸€ä¸ªäº‹åŠ¡
     *
     * @return è¿”å›žæ–°äº‹åŠ¡ xid
     */
    public synchronized TransactionId begin() throws IOException {
        long x = xid.getAndIncrement();
        ByteArray byteArray = ByteArray.allocate(16)
                .writeLong(x + 1)
                .writeLong(activeSet.size() + 1);

        dbFile.write(0, byteArray);
        dbFile.write(HEAD_SIZE + x, new ByteArray((byte) 1));

        TransactionId tid = new TransactionId(x);
        activeSet.add(tid);
        return tid;
    }

    /**
     * æäº¤ä¸€ä¸ªäº‹åŠ¡
     *
     * @param xid     æäº¤äº‹åŠ¡çš„ xid
     * @param trySync æŒ‡ç¤ºæ­¤æ¬¡æäº¤æ˜¯å¦è¦å°è¯•è¿›è¡Œä¸»ä»ŽåŒæ­¥
     */
    public void commit(TransactionId xid, boolean trySync) throws IOException, DbException {
        if (!isActive(xid)) {
            throw new DbException("Xid is not active.");
        }

        // æ—¥å¿—åˆ·ç›˜
        Database.getLogBuffer().transactionCommit(xid);

        // Raft æ—¥å¿—åŒæ­¥ï¼Œå¦‚æžœå¼€å¯äº† raft æ—¥å¿—åŒæ­¥åˆ™ä¸éœ€è¦å¾€ä¸‹é¢é€»è¾‘èµ°ï¼Œraft ä¼šæœ‰é€»è¾‘è¿›è¡Œæ—¥å¿—æäº¤ï¼Œé¿å…é‡å¤æäº¤
        if (trySync) {
            // å¤±è´¥åˆ™å›žæ»šæ­¤äº‹åŠ¡
            if (!RaftConfig.commit(xid)) {
                rollback(xid);
                throw new DbException("Raft replication failed, please wait some time to ensure the transaction is committed or abort");
            }
            return;
        }

        // é‡Šæ”¾æ‰€æœ‰è¡Œé”
        Database.getLockTable().releaseAll(xid);

        // é‡Šæ”¾é¡µé¢é”
        Database.getBufferPool().transactionReleaseLock(xid);

        // å†™å…¥äº‹åŠ¡æ–‡ä»¶
        dbFile.write(HEAD_SIZE + xid.getXid(), new ByteArray((byte) COMMITED));

        // ç§»é™¤å†…å­˜æ´»è·ƒäº‹åŠ¡
        activeSet.remove(xid);
        dbFile.write(8, ByteArray.allocate(8).writeLong(activeSet.size()));

        // é‡Šæ”¾ç‰ˆæœ¬å¿«ç…§
        ReadView.release(xid);
    }

    /**
     * å›žæ»šä¸€ä¸ªäº‹åŠ¡
     *
     * @param xid å›žæ»šäº‹åŠ¡çš„ xid
     */
    public void rollback(TransactionId xid) throws IOException, DbException {
        if (!isActive(xid)) {
            throw new DbException("Xid is not active.");
        }

        // æ—¥å¿—åˆ·ç›˜
        Database.getLogBuffer().transactionAbort(xid);

        // é‡Šæ”¾æ‰€æœ‰è¡Œé”
        Database.getLockTable().releaseAll(xid);

        // é‡Šæ”¾é¡µé¢é”
        Database.getBufferPool().transactionReleaseLock(xid);

        // å†™å…¥äº‹åŠ¡æ–‡ä»¶
        dbFile.write(HEAD_SIZE + xid.getXid(), new ByteArray((byte) ABORT));

        // ç§»é™¤å†…å­˜æ´»è·ƒäº‹åŠ¡
        activeSet.remove(xid);
        dbFile.write(8, ByteArray.allocate(8).writeLong(activeSet.size()));

        // é‡Šæ”¾ç‰ˆæœ¬å¿«ç…§
        ReadView.release(xid);
    }


    /**
     * å›žæ»šä¸€ä¸ªäº‹åŠ¡ï¼Œç”±æ¢å¤ä¾‹ç¨‹è°ƒç”¨
     *
     * @param xid å›žæ»šäº‹åŠ¡çš„ xid
     */
    public void rollbackByRecovery(TransactionId xid) throws IOException {
        dbFile.write(HEAD_SIZE + xid.getXid(), new ByteArray((byte) ABORT));

        activeSet.remove(xid);
    }

    /**
     * åˆ¤æ–­ä¸€ä¸ªäº‹åŠ¡æ˜¯å¦å¤„äºŽæ´»è·ƒçŠ¶æ€
     *
     * @param xid äº‹åŠ¡ xid
     * @return
     */
    public boolean isActive(TransactionId xid) throws DbException {
        try {
            return dbFile.read(HEAD_SIZE + xid.getXid(), 1).readByte() == ACTIVE;
        } catch (IOException e) {
            throw new DbException(e);
        }
    }

    /**
     * åˆ¤æ–­ä¸€ä¸ªäº‹åŠ¡æ˜¯å¦å·²æäº¤
     *
     * @param xid äº‹åŠ¡ xid
     * @return
     */
    public boolean isCommitted(TransactionId xid) throws DbException {
        try {
            return dbFile.read(HEAD_SIZE + xid.getXid(), 1).readByte() == COMMITED;
        } catch (IOException e) {
            throw new DbException(e);
        }
    }

    /**
     * åˆ¤æ–­ä¸€ä¸ªäº‹åŠ¡æ˜¯å¦å·²æ”¾å¼ƒ
     *
     * @param xid äº‹åŠ¡ xid
     * @return
     */
    public boolean isAborted(TransactionId xid) throws DbException {
        try {
            return dbFile.read(HEAD_SIZE + xid.getXid(), 1).readByte() == ABORT;
        } catch (IOException e) {
            throw new DbException(e);
        }
    }


    /**
     * èŽ·å–å½“å‰ç³»ç»Ÿä¸­æ´»è·ƒçš„äº‹åŠ¡é›†åˆ
     *
     * @return
     */
    public Set<TransactionId> getActiveTransactions() {
        return new HashSet<>(activeSet);
    }
}

