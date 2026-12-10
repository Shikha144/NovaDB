package novadb.log;

import novadb.common.*;
import novadb.exception.DbException;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.TransactionId;
import lombok.Getter;
import lombok.NonNull;

import java.io.IOException;
import java.text.ParseException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * æ—¥å¿—é›†ä¸­ç¼“å­˜ï¼Œå¹¶æŒä¹…åŒ–
 * <P><B>åˆ›å»ºçš„ä»»ä½• Log å­˜å‚¨çš„æ•°æ®éƒ½åº”è¯¥æ˜¯ä¸å¯å˜çš„å¯¹è±¡ï¼Œè¿™åº”è¯¥ç”±å¯¹åº”çš„ Log ä¿è¯ï¼Œæ­¤ç±»å¯ä¸åšä»»ä½•ä¿è¯</B></P>
 *
 * @Author happysnaker
 * @Date 2022/11/30
 * @Email happysnaker@foxmail.com
 */
public class LogBuffer {

    public static final int HEAD_SIZE = 24;

    /**
     * å½“æ£€æŸ¥ç‚¹æŽ¨è¿›å¤šå°‘å­—èŠ‚æ—¶æˆªæ–­æ—¥å¿—
     */
    public static int TRUNCATE_HOLDER = 0;

    private final DbFile dbFile;

    public LogBuffer(DbFile dbFile) {
        this.dbFile = dbFile;
        ByteArray data;
        try {
            if (dbFile.getLength() == 0) {
                dbFile.write(0, ByteArray.allocate(HEAD_SIZE));
            }
            data = dbFile.read(0, HEAD_SIZE);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        maxLsn = new AtomicLong(data.readLong());
        checkPoint = data.readLong();
        truncate = data.readLong();
    }

    /**
     * å½“å‰æ—¥å¿—å¯ä¾›åˆ†é…çš„æœ€æ–°çš„ LSNï¼ŒLSN åˆ†é…åŽè‡ªå¢žä¸€ä¸ªæ—¥å¿—çš„å¤§å°
     */
    private final AtomicLong maxLsn;

    /**
     * å½“å‰æ—¥å¿—æ–‡ä»¶çš„æ£€æŸ¥ç‚¹ï¼Œç”±æ£€æŸ¥ç‚¹è¿›ç¨‹æŽ¨è¿›
     */
    @Getter
    private volatile long checkPoint;

    /**
     * å½“å‰æ—¥å¿—å·²æˆªæ–­çš„æ€»æ•°
     */
    @Getter
    private volatile long truncate;


    final Map<TransactionId, List<RedoLog>> redoLogMap = new ConcurrentHashMap<>();
    final Map<TransactionId, List<UndoLog>> undoLogMap = new ConcurrentHashMap<>();
    final Set<DataPage> flushSet = new HashSet<>();

    /**
     * èŽ·å–å†™å…¥æˆ–è¯»å–åç§»
     */
    private long getOffset(long lsn) {
        return lsn + HEAD_SIZE - truncate;
    }

    /**
     * å†™å…¥æ—¥å¿—æ–‡ä»¶æŒä¹…åŒ–
     */
    private synchronized void writeRedoLog(RedoLog log) throws IOException {
        if (log.getLsn() < checkPoint) {
            // å½“è¿™äº›æ—¥å¿—è¿˜åœ¨å†…å­˜ä¸­ï¼Œæ£€æŸ¥ç‚¹å‘ç”Ÿäº†ï¼Œå› æ­¤è¿™äº›æ—¥å¿—å¯ä»¥ä¸¢å¼ƒï¼Œå¦åˆ™æ–‡ä»¶è¢«æˆªæ–­ï¼Œåç§»å¯èƒ½è®¡ç®—å‡ºé”™
            return;
        }
        dbFile.write(getOffset(log.getLsn()), log.serialized());
    }

    /**
     * ä¸€äº›é€šç”¨çš„æ–¹æ³•ï¼Œè®¾ç½® LSNï¼Œå†™å…¥å ä½ç¬¦ï¼Œå†™å…¥ MAX_LSNï¼Œå†™å…¥ redoLogMapï¼Œ
     * æ›´æ–°å¯¹åº”é¡µçš„ LSN
     */
    private RedoLog processRedoLog(RedoLog redoLog) throws DbException {
        TransactionId tid = redoLog.xid();
        int size = redoLog.size();
        redoLog.setLsn(maxLsn.getAndAdd(size));
        long newMaxLsn = redoLog.getLsn() + size;
        try {
            synchronized (this) {
                if (maxLsn.get() <= newMaxLsn) {
                    dbFile.write(0, new ByteArray(newMaxLsn));
                }
                if (dbFile.getLength() < getOffset(redoLog.getLsn()) + size) {
                    dbFile.write(getOffset(redoLog.getLsn()), ByteArray.allocate(size));
                }

                // å ä½
                dbFile.write(getOffset(redoLog.getLsn()), ByteArray.allocate(5)
                        .writeInt(size - 4)  // ä¸åŒ…æ‹¬è‡ªèº« 4 å­—èŠ‚
                        .writeByte(RedoLog.SPACE_REDO));
            }
        } catch (IOException e) {
            throw new DbException(e);
        }
        redoLogMap.putIfAbsent(tid, new ArrayList<>());
        redoLogMap.get(tid).add(redoLog);
        if (!(redoLog instanceof AbortRedoLog)) {
            DataPage data = (DataPage) Database.getBufferPool().getPage(
                    redoLog.xid(), redoLog.getPageId(), Permissions.READ_ONLY);
            data.setLsn(redoLog.getLsn());
            data.markDirty(true);
            synchronized (flushSet) {
                flushSet.add(data);
            }
        } else {
            List<UndoLog> undoLogs = undoLogMap.getOrDefault(tid, new ArrayList<>());
            Collections.reverse(undoLogs);
            for (UndoLog undoLog : undoLogs) {
                DataPage data = (DataPage) Database.getBufferPool().getPage(
                        redoLog.xid(), undoLog.getRecordId().getPid(), Permissions.READ_ONLY);
                data.setLsn(redoLog.getLsn());
                data.markDirty(true);
                synchronized (flushSet) {
                    flushSet.add(data);
                }
            }
        }
        return redoLog;
    }

    /**
     * èŽ·å–æŒ‰ç…§ {@link DataPage#getFirstDirtyLsn()} ä»Žå°åˆ°å¤§æŽ’åºåŽçš„è„é¡µåˆ—è¡¨
     */
    public Iterator<Pair<Long, DataPage>> getFlushList() {
        synchronized (flushSet) {
            for (DataPage page : new HashSet<>(flushSet)) {
                // æƒ°æ€§åˆ é™¤
                if (!page.isDirty()) {
                    flushSet.remove(page);
                }
            }

            return flushSet.stream()
                    .map(p -> Pair.create(p.getFirstDirtyLsn(), p))
                    .sorted((p1, p2) -> (int) (p1.getKey() - p2.getKey()))
                    .iterator();
        }
    }

    /**
     * åˆ›å»ºä¸€æ¡å…³äºŽæ’å…¥è¯­å¥çš„é‡åšæ—¥å¿—
     *
     * @param tid    äº‹åŠ¡
     * @param insert {@link Record} æˆ–è€… {@link UndoLog}ï¼Œinsert å¿…é¡»è¦å…·å¤‡ ID
     * @return æ’å…¥é‡åšæ—¥å¿—
     */
    public InsertRedoLog createInsertRedoLog(TransactionId tid, @NonNull DbSerializable insert) throws DbException {
        InsertRedoLog redoLog;
        if (insert instanceof Record record) {
            redoLog = new InsertRedoLog(
                    record.clone(), record.getRecordId().getPid(), record.getRecordId().getRecordNumber(), tid);
        } else if (insert instanceof UndoLog log) {
            redoLog = new InsertRedoLog(log, log.getId().pid(), log.getId().getUndoLogNumber(), tid);
        } else {
            throw new DbException("Insert RedoLog ä»…æ”¯æŒåˆ›å»º Record æˆ– UndoLog");
        }
        return (InsertRedoLog) processRedoLog(redoLog);
    }


    /**
     * åˆ›å»ºä¸€æ¡å…³äºŽæ›´æ–°è¯­å¥çš„é‡åšæ—¥å¿—
     *
     * @param tid    äº‹åŠ¡
     * @param update æ›´æ–°åŽçš„è®°å½•
     * @return æ›´æ–°è¯­å¥çš„é‡åšæ—¥å¿—
     * @throws DbException
     */
    public UpdateRedoLog createUpdateRedoLog(TransactionId tid, @NonNull Record update) throws DbException {
        if (update.getRecordId() == null)
            throw new DbException("RecordId can not be null");
        UpdateRedoLog redoLog = new UpdateRedoLog(update.clone(), update.getRecordId(), tid);
        return (UpdateRedoLog) processRedoLog(redoLog);
    }

    /**
     * åˆ›å»ºä¸€æ¡å…³äºŽåˆ é™¤è¯­å¥çš„é‡åšæ—¥å¿—
     *
     * @param tid    äº‹åŠ¡
     * @param delete å¾…åˆ é™¤çš„è®°å½• ID
     * @return åˆ é™¤è¯­å¥çš„é‡åšæ—¥å¿—
     * @throws DbException
     */
    public DeleteRedoLog createDeleteRedoLog(TransactionId tid, @NonNull RecordId delete) throws DbException {
        return (DeleteRedoLog) processRedoLog(new DeleteRedoLog(delete, tid));
    }

    /**
     * åˆ›å»ºä¸€æ¡å…³äºŽäº‹åŠ¡å–æ¶ˆè¯­å¥çš„é‡åšæ—¥å¿—
     *
     * @param tid äº‹åŠ¡
     * @return äº‹åŠ¡å–æ¶ˆè¯­å¥çš„é‡åšæ—¥å¿—
     * @throws DbException
     */
    public AbortRedoLog createAbortRedoLog(@NonNull TransactionId tid) throws DbException {
        if (tid.getXid() < 0)
            throw new DbException("User xid can not less than zero.");
        return (AbortRedoLog) processRedoLog(new AbortRedoLog(tid));
    }

    /**
     * åˆ›å»º undo çš„é€šç”¨åŠžæ³•
     */
    private UndoLog createUndoLog(TransactionId tid, Record record) throws DbException {
        undoLogMap.putIfAbsent(tid, new ArrayList<>());
        List<UndoLog> undoLogs = undoLogMap.get(tid);
        UndoLog undoLog = new UndoLog(undoLogs.size(), record, record.getRecordId(), tid);

        String undoPageTableName = record.getRecordId().getPid().getTableName() + UndoLogId.UNDO_LOG_TABLE_NAME_SUFFIX;

        UndoLogPageManager pm = (UndoLogPageManager) Database.getCatalog().getPageManager(undoPageTableName);
        UndoLogId malloc = null;
        try {
            malloc = pm.malloc();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        undoLog.setId(malloc);

        UndoLogPage page = (UndoLogPage) Database.getBufferPool().getPage(tid, malloc.pid(), Permissions.READ_ONLY);
        page.insertUndoLog(malloc, undoLog);

        UndoLogSuperPage superPage = (UndoLogSuperPage) Database.getBufferPool().getPage(
                tid, new PageId(undoPageTableName, 0), Permissions.READ_ONLY);
        superPage.markTransactionOn(tid, true);
        superPage.markDirty(true);

        undoLogs.add(undoLog);
        createInsertRedoLog(tid, undoLog);
        return undoLog;
    }

    /**
     * åˆ›å»ºå…³äºŽæ’å…¥çš„ undo logï¼ŒåŒæ—¶åˆ›å»ºå¯¹åº”çš„å…³äºŽ undo çš„ redo log
     *
     * @param tid    äº‹åŠ¡
     * @param insert å·²åˆ†é…ç©ºé—´å¹¶ä¸”å¾…æ’å…¥çš„è®°å½•
     * @return undo log
     */
    public UndoLog createInsertUndoLog(TransactionId tid, @NonNull Record insert) throws DbException {
        if (!insert.isValid())
            throw new DbException("Insert record can not be invalid.");
        Record delete = insert.clone();
        delete.setValid(false);

        return createUndoLog(tid, delete);
    }


    /**
     * åˆ›å»ºå…³äºŽæ›´æ–°çš„ undo logï¼ŒåŒæ—¶åˆ›å»ºå¯¹åº”çš„å…³äºŽ undo çš„ redo log
     *
     * @param tid    äº‹åŠ¡
     * @param update æ›´æ–°å‰çš„è®°å½•
     * @return undo log
     */
    public UndoLog createUpdateUndoLog(TransactionId tid, @NonNull Record update) throws DbException {
        if (!update.isValid())
            throw new DbException("Update record can not be invalid.");

        return createUndoLog(tid, update.clone());
    }


    /**
     * åˆ›å»ºå…³äºŽæ›´æ–°çš„ delete logï¼ŒåŒæ—¶åˆ›å»ºå¯¹åº”çš„å…³äºŽ undo çš„ redo log
     *
     * @param tid    äº‹åŠ¡
     * @param prev åŽŸå…ˆçš„è®°å½•
     * @return undo log
     */
    public UndoLog createDeleteUndoLog(TransactionId tid, @NonNull Record prev) throws DbException {
        Record insert = prev.clone();
        insert.setValid(true);
        return createUndoLog(tid, insert);
    }


    /**
     * äº‹åŠ¡æäº¤æ—¶ï¼Œ<strong>å°† redo log åˆ·ç›˜ï¼Œå¹¶ä¸”å°†äº‹åŠ¡ undo log ä¸Žåˆ é™¤çš„è®°å½•äº¤ç”± {@link Purge} çº¿ç¨‹æ¸…ç†</strong>
     *
     * @param tid äº‹åŠ¡
     * @throws DbException
     */
    public void transactionCommit(TransactionId tid) throws DbException, IOException {
        if (!redoLogMap.containsKey(tid) && !undoLogMap.containsKey(tid)) {
            return;
        }
        for (RedoLog redoLog : redoLogMap.getOrDefault(tid, new ArrayList<>())) {
            if (redoLog instanceof DeleteRedoLog del) {
                Purge.addLogicalDeleteRecord(del.getRecordId());
            }
            writeRedoLog(redoLog);
        }
        for (UndoLog undoLog : undoLogMap.getOrDefault(tid, new ArrayList<>())) {
            Purge.addLogicalDeleteUndoLog(undoLog.getId());
        }
        redoLogMap.remove(tid);
        undoLogMap.remove(tid);
    }

    /**
     * äº‹åŠ¡å–æ¶ˆæ—¶ï¼Œ<strong>é€†åºé‡åš undo logï¼Œç”Ÿæˆ {@link AbortRedoLog} å¹¶åˆ·ç›˜ï¼Œå°†å›žæ»šå¾…åˆ é™¤çš„è®°å½•äº¤ç”± {@link Purge} å¤„ç†</strong>
     * <P>æ¢å¤æ—¶ä¸èƒ½è°ƒç”¨æ­¤æ–¹æ³•è¿›è¡Œå›žæ»šï¼Œæ­¤æ–¹æ³•ä»…é€‚ç”¨äºŽå†…å­˜å›žæ»š</P>
     *
     * @param tid äº‹åŠ¡
     * @throws DbException
     */
    public void transactionAbort(TransactionId tid) throws DbException, IOException {
        List<UndoLog> undoLogs = undoLogMap.getOrDefault(tid, new ArrayList<>());
        Collections.reverse(undoLogs);
        for (UndoLog undoLog : undoLogs) {
            if (!undoLog.getRecord().isValid()) {
                Purge.addLogicalDeleteRecord(undoLog.getRecordId());
            }
            undoLog.undo();
        }
        createAbortRedoLog(tid);
        for (RedoLog redoLog : redoLogMap.getOrDefault(tid, new ArrayList<>())) {
            writeRedoLog(redoLog);
        }
        redoLogMap.remove(tid);
        undoLogMap.remove(tid);
    }

    static PriorityQueue<RedoLog> queue = new PriorityQueue<RedoLog>((a, b) -> (int) (a.getLsn() - b.getLsn()));

    /**
     * æŽ¨è¿›æ£€æŸ¥ç‚¹ï¼Œå¹¶å†³å®šæ˜¯å¦ä¸¢å¼ƒæ£€æŸ¥ç‚¹ä¹‹å‰(ä¸åŒ…æ‹¬)çš„æ•°æ®
     * <P>å¦‚æžœæ£€æŸ¥ç‚¹æŽ¨è¿›å¾ˆå°‘ï¼Œæ­¤æ–¹æ³•ä¸ä¼šæˆªæ–­æ—¥å¿—æ–‡ä»¶ï¼Œå› ä¸ºæˆªæ–­æ˜¯ä¸ªéžå¸¸è€—æ—¶çš„å·¥ä½œ</P>
     *
     * @param ckp æ–°çš„æ£€æŸ¥ç‚¹
     * @see #TRUNCATE_HOLDER
     */
    public synchronized void pushCheckPoint(long ckp) throws IOException {
        long offset = getOffset(ckp);
        long length = dbFile.getLength();
        if (offset <= HEAD_SIZE || length < offset) {
            return;
        }
        this.checkPoint = ckp;

        // éœ€è¦æˆªæ–­çš„é•¿åº¦
        long len = offset - HEAD_SIZE;
        if (len < TRUNCATE_HOLDER) {
            dbFile.write(8, new ByteArray(this.checkPoint));
            return;
        }
        this.truncate += len;
        ByteArray byteAr = new ByteList();
        byteAr.writeLong(maxLsn.get()).writeLong(checkPoint).writeLong(truncate);
        byteAr.writeByteArray(dbFile.read(offset, (int) (length - offset)));

        dbFile.write(0, byteAr);
        dbFile.setLength(byteAr.length());
    }

    /**
     * @return å½“å‰æœ€æ–°çš„LSNï¼ˆæ¯”æ‰€æœ‰æ—¥å¿—éƒ½å¤§ï¼‰
     */
    public long getCurrentLsn() {
        return maxLsn.get();
    }

    /**
     * è¿”å›žä»Žæ£€æŸ¥ç‚¹å¼€å§‹ä¹‹åŽçš„æœ‰æ•ˆçš„æ—¥å¿—è¿­ä»£å™¨
     * <P>æ­¤å‡½æ•°ä»…ä¾›æ¢å¤ä½¿ç”¨ï¼Œä»–ä¸æ˜¯çº¿ç¨‹å®‰å…¨çš„</P>
     *
     * @return è¿­ä»£å™¨
     */
    public Iterator<RedoLog> iterator() throws IOException {
        List<RedoLog> ans = new ArrayList<>();
        long l = checkPoint, r = maxLsn.get();
        if (l >= r) {
            return ans.iterator();
        }
        ByteArray byteAr = dbFile.read(getOffset(l), (int) (r - l));
        while (true) {
            try {
                RedoLog parse = RedoLog.parse(byteAr);
                if (parse != null) {
                    ans.add(parse);
                }
            } catch (ParseException e) {
                throw new RuntimeException(e);
            } catch (NoSuchElementException e) {
                break;
            }
        }

        return ans.iterator();
    }
}

