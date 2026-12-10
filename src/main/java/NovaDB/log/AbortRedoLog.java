package novadb.log;

import novadb.common.*;
import novadb.exception.DbException;
import novadb.execution.BTreeSeqScan;
import novadb.execution.Predicate;
import novadb.parser.InsertParser;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.TransactionId;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
public class AbortRedoLog implements RedoLog{
    /**
     * æ—¥å¿—çš„ LSN
     */
    private long lsn = -1;
    /**
     * å›žæ»šçš„äº‹åŠ¡
     */
    private final TransactionId tid;

    public AbortRedoLog(TransactionId tid) {
        this.tid = tid;
    }


    public AbortRedoLog(ByteArray byteAr) {
        if (byteAr.nextBytes() < size() || byteAr.readInt() != size() - 4) {
            throw new RuntimeException("å­—èŠ‚æ•°ç»„é•¿åº¦ä¸è¶³ä»¥å®¹çº³æ­¤æ—¥å¿—");
        }
        if (byteAr.readByte() != TRANSACTION_ABORT) {
            throw new IllegalStateException("ä¸åˆæ³•çš„ç±»åž‹ï¼Œæ—¥å¿—ç±»åž‹ä¸Žæ­¤ç±»åž‹ä¸ç¬¦åˆ");
        }
        setLsn(byteAr.readLong());
        this.tid = new TransactionId(byteAr.readLong());
    }

    @Override
    public ByteArray serialized() {
        return new ByteList()
                .writeInt(size() - 4)
                .writeByte(getType())
                .writeLong(getLsn())
                .writeLong(xid().getXid());
    }

    @Override
    public byte getType() {
        return TRANSACTION_ABORT;
    }

    @Override
    public int size() {
        return 4 + 1 + 8 + 8;
    }

    /**
     * éåŽ†æ‰€æœ‰è¡¨çš„ undo log pageï¼ŒèŽ·å–äº‹åŠ¡çš„ udno logï¼ŒæŒ‰ç…§ undoLogNo é€†åºéåŽ†ï¼Œè¿›è¡Œå›žæ»šé‡åšï¼ˆå¦‚æžœé¡µçš„ LSN å°äºŽæ­¤æ—¥å¿—çš„ï¼‰
     * @throws DbException
     */
    @Override
    public void redoIfNecessary() throws DbException {
        List<UndoLog> logs = new ArrayList<>();
        for (String tableName : Database.getCatalog().getAllReallyTableName()) {
            UndoLogSuperPage superPage = (UndoLogSuperPage) Database.getBufferPool().getPage(tid, new PageId(
                    tableName + UndoLogId.UNDO_LOG_TABLE_NAME_SUFFIX, 0), Permissions.READ_ONLY);

            // ä¿®å¤ç´¢å¼•å·²ç»æ’å…¥ä½†å…ƒç»„é¡µä¸¢å¤±çš„é—®é¢˜
            if (superPage.transactionOn(tid)) {
                FixRecordMissingScan scan = new FixRecordMissingScan(tid, tableName, null, null);
                scan.open();
                while (scan.hasNext()) {
                    scan.next();
                }
            }
            try {
                logs.addAll(superPage.getTransactionUndoLog(tid));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        logs.sort((a, b) -> b.getUndoLogNo() - a.getUndoLogNo());
        for (UndoLog log : logs) {
            HeapPage hp = (HeapPage) Database.getBufferPool().getPage(tid, log.getRecordId().getPid(), Permissions.READ_ONLY);
            if (hp.getLsn() < this.lsn) {
                log.undo();
                hp.markDirty(true);
            }
        }
    }

    @Override
    public TransactionId xid() {
        return tid;
    }

    @Override
    public PageId getPageId() {
        throw new RuntimeException("AbortRedoLog ä¸æ”¯æŒæ­¤æ“ä½œ");
    }

    @Override
    public void setLsn(long lsn) {
        this.lsn = lsn;
    }

    @Override
    public long getLsn() {
        return lsn;
    }

    /**
     * äº‹åŠ¡çªç„¶å´©æºƒï¼Œundo å¯èƒ½ä¸¢å¤±ï¼Œrecord ä¹Ÿå¯èƒ½ä¸¢å¤±ï¼Œä½†ç´¢å¼•å´å»ºç«‹ï¼Œè¿™æ˜¯æœ¬é¡¹ç›®çš„ç¼ºé™·ï¼Œå› æ­¤éœ€è¦æ‰«æç´¢å¼•ä¸­å­˜åœ¨ä½†æ•°æ®é¡µä¸­ä¸å­˜åœ¨çš„è®°å½•ï¼Œå¹¶é€»è¾‘åˆ é™¤
     * <p>ç”±äºŽä¸»é”®åœ¨ç¬¬ä¸€åˆ—ï¼Œå› æ­¤åªéœ€è¦æ ¹æ®ä¸»é”® B+ æ ‘ç´¢å¼•ä¿®å¤å³å¯</p>
     */
    static class FixRecordMissingScan extends BTreeSeqScan {
        public FixRecordMissingScan(TransactionId tid, String tableName, String tableAlias, Predicate predicate) {
            super(tid, tableName, tableAlias, predicate);
        }

        @Override
        protected Record fetchNext() throws DbException {
            Record record = null;
            while (iterator.hasNext()) {
                RecordId next = iterator.next();
                HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, next.getPid(), Permissions.READ_ONLY);
                try {
                    record = page.readRecord(next);
                } catch (DbException e) {
                    Debug.log("Fix missing record " + next);
                    // å‚è€ƒ recovery è®²è§£ï¼Œä¿®å¤äº‹åŠ¡æœªæäº¤çªç„¶å´©æºƒçš„é—®é¢˜
                    Record deleteRecord = InsertParser.createDefaultRecord(
                            Database.getCatalog().getTableDesc(tableName));
                    deleteRecord.setValid(false);
                    deleteRecord.setLastModify(new TransactionId(-1));
                    page.insertRecord(next, deleteRecord);

                    HeapPageManager pm = (HeapPageManager) Database.getCatalog().getPageManager(tableName);
                    pm.malloc(next);

                    try {
                        // flush
                        pm.writePage(page);
                    } catch (IOException ex) {
                        throw new RuntimeException(ex);
                    }
                }
            }
            return null;
        }
    }
}

