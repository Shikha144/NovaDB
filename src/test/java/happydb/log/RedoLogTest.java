package novadb.log;

import novadb.TestBase;
import novadb.TestUtil;
import novadb.common.Database;
import novadb.common.Permissions;
import novadb.execution.BTreeSeqScan;
import novadb.index.IndexType;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.TransactionId;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

/**
 * @Author happysnaker
 * @Date 2022/12/1
 * @Email happysnaker@foxmail.com
 */
public class RedoLogTest extends TestBase {
    String undoTableName = "tb" + UndoLogId.UNDO_LOG_TABLE_NAME_SUFFIX;
    TableDesc td;

    Record record1;
    Record record2;

    @Before
    public void setUp() throws Exception {
        td = TestUtil.createSimpleAndInsert(2, "tb", null);

        BTreeSeqScan scan = new BTreeSeqScan(new TransactionId(0), "tb", null, null);
        scan.open();

        record1 = scan.next();
        record2 = scan.next();

        Database.getBufferPool().transactionReleaseLock(new TransactionId(0));
    }


    @Test
    public void testUpdateRedo() throws Exception {
        TransactionId tid = new TransactionId(0);

        Record update = record1.clone();
        update.setField(1, new DoubleField(250));

        // ä¸å†™å…¥é¡µé¢ï¼Œæ¨¡æ‹Ÿé¡µé¢ä¸¢å¤±

        UpdateRedoLog redoLog = Database.getLogBuffer().createUpdateRedoLog(tid, update);
        redoLog.setLsn(Long.MAX_VALUE);
        redoLog.redoIfNecessary();
        BTreeSeqScan scan = new BTreeSeqScan(new TransactionId(0), "tb", null, null);
        scan.open();
        Record[] recordAr = scan.getRecordAr();
        Assert.assertEquals(2, recordAr.length);
        Assert.assertEquals(new DoubleField(250), recordAr[0].getField(1));
    }


    @Test
    public void testDeleteRedo() throws Exception {
        TransactionId tid = new TransactionId(0);

        // ä¸å†™å…¥é¡µé¢ï¼Œæ¨¡æ‹Ÿé¡µé¢ä¸¢å¤±

        DeleteRedoLog redoLog = Database.getLogBuffer().createDeleteRedoLog(tid, record1.getRecordId());
        redoLog.setLsn(Long.MAX_VALUE);
        redoLog.redoIfNecessary();
        BTreeSeqScan scan = new BTreeSeqScan(new TransactionId(0), "tb", null, null);
        scan.open();
        Record[] recordAr = scan.getRecordAr();
        Assert.assertEquals(1, recordAr.length);
        TestUtil.assertRecordEquals(record2, recordAr[0], true);
    }


    @Test
    public void testAbortRedo() throws Exception {
        TransactionId tid = new TransactionId(0);
        LogBuffer logBuffer = Database.getLogBuffer();

        logBuffer.createInsertUndoLog(tid, record1);
        logBuffer.createInsertUndoLog(tid, record2);

        AbortRedoLog redoLog = logBuffer.createAbortRedoLog(tid);
        redoLog.setLsn(Long.MAX_VALUE);
        redoLog.redoIfNecessary();

        BTreeSeqScan scan = new BTreeSeqScan(new TransactionId(0), "tb", null, null);
        scan.open();
        Record[] recordAr = scan.getRecordAr();
        Assert.assertEquals(0, recordAr.length);
    }

    @Test
    public void testInsertRedo() throws Exception {
        TransactionId tid = new TransactionId(0);

        Record insert = record1.clone();
        HeapPageManager pm = (HeapPageManager) Database.getCatalog().getPageManager("tb");
        RecordId malloc = pm.malloc();
        insert.setField(0, new IntField(3));
        insert.setRecordId(malloc);

        // ä¸å†™å…¥é¡µé¢ï¼Œæ¨¡æ‹Ÿé¡µé¢ä¸¢å¤±
        // ç´¢å¼•æ–‡ä»¶åœ¨æ“ä½œå®ŒæˆåŽå°±è¢«åˆ·ç›˜äº†ï¼Œç´¢å¼•æ–‡ä»¶ä¸ä¼šä¸¢å¤±ï¼Œå¦‚æžœä¸¢å¤±çš„è¯ï¼Œäº‹åŠ¡è‚¯å®šæœªæäº¤
        Database.getCatalog().getIndex("tb", 0, IndexType.BTREE)
                .insert(tid, new IntField(3), malloc);

        InsertRedoLog redoLog = Database.getLogBuffer().createInsertRedoLog(tid, insert);
        redoLog.setLsn(Long.MAX_VALUE);
        redoLog.redoIfNecessary();
        BTreeSeqScan scan = new BTreeSeqScan(new TransactionId(0), "tb", null, null);
        scan.open();
        Record[] recordAr = scan.getRecordAr();
        Assert.assertEquals(3, recordAr.length);
        Assert.assertEquals(new IntField(3), recordAr[2].getField(0));
    }
}

