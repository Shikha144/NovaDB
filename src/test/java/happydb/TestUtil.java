package novadb;

import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.execution.BTreeSeqScan;
import novadb.execution.OpIterator;
import novadb.index.btree.BTreeIndex;
import novadb.index.IndexType;
import novadb.log.UndoLog;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.TransactionId;
import lombok.Data;
import org.junit.Assert;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.function.Function;

/**
 * @Author happysnaker
 * @Date 2022/11/15
 * @Email happysnaker@foxmail.com
 */
public class TestUtil {

    public static boolean checkExhausted(OpIterator it)
            throws DbException {

        if (it.hasNext()) return false;

        try {
            Record t = it.next();
            System.out.println("Got unexpected tuple: " + t);
            return false;
        } catch (NoSuchElementException e) {
            return true;
        }
    }

    @Data
    public static abstract class TestRunnable {
        public volatile boolean done = false;

        public abstract void run() throws Exception;
    }

    /**
     * è°ƒåº¦å¤šä¸ªä»»åŠ¡åŒæ—¶è¿è¡Œ
     *
     * @param tasks         ä»»åŠ¡åˆ—è¡¨
     * @param timeoutMillis æœ€å¤šç­‰å¾…æ—¶é—´ï¼Œå¯ä»¥è®¾ç½®ä¸ºæ— æ•ˆå¤§è¡¨ç¤ºæ— é™ç­‰å¾…
     * @throws IllegalStateException å¦‚æžœè¶…æ—¶åŽæ£€æµ‹åˆ°çº¿ç¨‹ä»»åŠ¡æœªå®Œæˆåˆ™æŠ›å‡º
     */
    public static void runManyThread(List<TestRunnable> tasks, long timeoutMillis) throws IllegalStateException {
        long startTime = System.currentTimeMillis();
        CountDownLatch cdl = new CountDownLatch(tasks.size());
        List<Thread> threads = new ArrayList<>();
        for (TestRunnable task : tasks) {
            Thread thread = new Thread(() -> {
                cdl.countDown();
                try {
                    cdl.await();
                    task.run();
                } catch (Exception e) {
                    e.printStackTrace();
                    throw new RuntimeException(e);
                }
            });
            thread.start();
            threads.add(thread);
        }
        for (Thread thread : threads) {
            try {
                thread.join(timeoutMillis + startTime - System.currentTimeMillis() + 300L);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }

            if (System.currentTimeMillis() - startTime >= timeoutMillis) {
                break;
            }
        }

        for (TestRunnable task : tasks) {
            if (!task.isDone()) {
                for (Thread thread : threads) {
                    if (thread.isAlive()) {
                        thread.interrupt();
                    }
                }
                throw new IllegalStateException("çº¿ç¨‹ä»»åŠ¡æœªå®Œæˆ");
            }
        }
    }


    /**
     * <P> åˆ›å»ºä¸€ä¸ªç”¨äºŽæµ‹è¯•çš„è¡¨æ¨¡å¼ï¼Œå‰ numsInt çš„å­—æ®µç±»åž‹ä¸º intï¼Œç„¶åŽæ˜¯ doubleï¼Œæœ€åŽæ˜¯ string</P>
     * <p>å­—æ®µçš„åç§°è¢«è®¾ç½®ä¸ºä»–çš„ä¸‹æ ‡ï¼Œä¹Ÿå¯ä»¥ç”±å‚æ•° Func æŒ‡å®š</p>
     * <P>ç´¢å¼•å­—æ®µè¢«è®¾ç½®ä¸º ç”±å‚æ•° indexF å†³å®šï¼Œå®ƒæŽ¥å—ä¸‹æ ‡å¹¶è¿”å›žå­—æ®µç´¢å¼•ç±»åž‹</P>
     */
    public static TableDesc createTableDesc(int numsInt, int numsDouble, int numsString, String tableName,
                                            Function<Integer, Integer> indexF, Function<Integer, String> nameF) {
        int n = numsInt + numsDouble + numsString;
        Type[] types = new Type[n];
        String[] names = new String[n];
        int[] indexes = new int[n];
        for (int i = 0; i < n; i++) {
            if (i < numsInt) {
                types[i] = Type.INT_TYPE;
            } else if (i < numsInt + numsDouble) {
                types[i] = Type.DOUBLE_TYPE;
            } else {
                types[i] = Type.STRING_TYPE;
            }

            names[i] = String.valueOf(i);
            if (nameF != null) {
                names[i] = nameF.apply(i);
            }
            indexes[i] = indexF == null ? 0 : indexF.apply(i);
        }
        return new TableDesc(tableName, names, types, indexes);
    }

    public static TableDesc createTableDesc(int numsInt, int numsDouble, int numsString, String tableName,
                                            Function<Integer, Integer> indexF) {
        return createTableDesc(numsInt, numsDouble, numsString, tableName, indexF, null);
    }

    public static TableDesc createTableDesc(int numsInt, int numsDouble, int numsString, String tableName) {
        return createTableDesc(numsInt, numsDouble, numsString, tableName,  null);
    }

    /**
     * <P> åˆ›å»ºä¸€ä¸ªç”¨äºŽæµ‹è¯•çš„è®°å½•ï¼Œå‰ numsInt çš„å­—æ®µç±»åž‹ä¸º intï¼Œç„¶åŽæ˜¯ doubleï¼Œæœ€åŽæ˜¯ string</P>
     * <p>è®°å½•çš„å­—æ®µå€¼éšæœºè®¾ç½®ï¼Œæœ‰æ•ˆä½è®¾ç½®ä¸º trueï¼Œå…¶ä½™éšè—å­—æ®µä¸ºé»˜è®¤å€¼</p>
     */
    public static Record createRecord(int numsInt, int numsDouble, int numsString, String tableName) {
        Record record = new Record(createTableDesc(numsInt, numsDouble, numsString, tableName, null));
        IntField[] i1 = (IntField[]) randomArray(numsInt, 0);
        DoubleField[] i2 = (DoubleField[]) randomArray(numsDouble, 1);
        StringField[] i3 = (StringField[]) randomArray(numsString, 2);
        int i = 0;
        for (IntField intField : i1) {
            record.setField(i++, intField);
        }
        for (DoubleField doubleField : i2) {
            record.setField(i++, doubleField);
        }
        for (StringField stringField : i3) {
            record.setField(i++, stringField);
        }
        record.setValid(true);
        return record;
    }


    /**
     * åˆ›å»ºä¸€äº›ç”±éšæœºå…ƒç´ ç»„æˆçš„æ•°ç»„
     *
     * @param nums æ•°ç»„é•¿åº¦
     * @param type æ•°ç»„ç±»åž‹ï¼Œ0ã€1ã€2 æ˜¯ Intfield[]ã€Doublefield[]ã€Stringfield[]
     * @return æ•°ç»„
     */
    public static Object randomArray(int nums, int type) {
        Random random = new Random();
        return switch (type) {
            case 0 -> {
                IntField[] ans = new IntField[nums];
                for (int i = 0; i < nums; i++) {
                    ans[i] = new IntField(random.nextInt());
                }
                yield ans;
            }
            case 1 -> {
                DoubleField[] ans = new DoubleField[nums];
                for (int i = 0; i < nums; i++) {
                    ans[i] = new DoubleField(random.nextDouble());
                }
                yield ans;
            }
            case 2 -> {
                StringField[] ans = new StringField[nums];
                for (int i = 0; i < nums; i++) {
                    ans[i] = new StringField(UUID.randomUUID().toString());
                }
                yield ans;
            }
            default -> throw new IllegalStateException("Unexpected value: " + type);
        };
    }


    public static void assertRecordEquals(Record record1, Record record2, boolean compareHidden) {
        if (record1 == null && record2 == null)
            return;
        assert record1 != null && record2 != null;
        Assert.assertEquals(record1.getNumFields(), record2.getNumFields());
        for (int i = 0; i < record1.getNumFields(); i++) {
            Assert.assertEquals(record1.getField(i), record2.getField(i));
        }
        if (compareHidden) {
            Assert.assertEquals(record1.isValid(), record2.isValid());
            Assert.assertEquals(record1.getLogPointer(), record2.getLogPointer());
        }
    }


    public static void assertTableDescEquals(TableDesc t1, TableDesc t2,
                                             boolean compareFieldName, boolean compareIndexType, boolean compareTableName) {
        Assert.assertEquals(t1.numFields(), t2.numFields());
        for (int i = 0; i < t1.numFields(); i++) {
            Assert.assertEquals(t1.getFieldType(i), t2.getFieldType(i));

            if (compareFieldName) {
                Assert.assertEquals(t1.getFieldName(i), t2.getFieldName(i));
            }
            if (compareIndexType) {
                Assert.assertEquals(t1.getIndexType(i), t2.getIndexType(i));
            }
            if (compareTableName) {
                Assert.assertEquals(t1.getTableName(), t2.getTableName());
            }
        }
    }

    /**
     * åˆ›å»ºä¸€ä¸ªæ‰€æœ‰åˆ—éƒ½æ˜¯ INT å¹¶ä¸”å…ƒç´ ç›¸ç­‰çš„è®°å½•
     */
    public static Record createRecord(int cols, int val, String table) {
        Record record = createRecord(cols, 0, 0, table);
        for (int i = 0; i < cols; i++) {
            record.setField(i, new IntField(val));
        }
        return record;
    }

    /**
     * åˆ›å»ºä¸€ä¸ªè¡¨ï¼Œæ’å…¥è¡Œè®°å½•å¹¶æž„å»ºç´¢å¼•ï¼Œå®ƒå…·æœ‰ cols åˆ—ï¼Œæ¯ä¸€åˆ—éƒ½æ˜¯ int ç±»åž‹ï¼Œç¬¬ 0 åˆ—ä½œä¸ºä¸»é”®ï¼Œå­—æ®µåä¸ºå®ƒçš„ä¸‹æ ‡ã€‚
     * <P>æ‰€æœ‰çš„åˆ—çš„å€¼ä»Ž startVal å¼€å§‹è‡ªå¢ž delta</P>
     * <P>äº‹åŠ¡è®¾ç½®ä¸º 0</P>
     */
    public static TableDesc createAndInsert(int cols, int rows, int startVal, int delta, String tableName,
                                            Function<Record, Record> f) throws Exception {
        TableDesc td = createTableDesc(cols, 0, 0, tableName,
                i -> i == 0 ? IndexType.indexSetToInt(Set.of(IndexType.PRIMARY_KEY, IndexType.BTREE, IndexType.BTREE_UNIQUE)) : 0);
        Database.getCatalog().createTable(td);

        HeapPageManager pm = (HeapPageManager) Database.getCatalog().getPageManager(tableName);
        BufferPool bufferPool = Database.getBufferPool();
        BTreeIndex index = (BTreeIndex) Database.getCatalog().getIndex(tableName, 0, IndexType.BTREE);
        for (int i = 0; i < rows; i++) {
            Record record = createRecord(cols, i * delta + startVal, tableName);
            if (f != null) {
                record = f.apply(record);
            }

            RecordId malloc = pm.malloc();

            HeapPage page = (HeapPage) bufferPool.getPage(new TransactionId(0), malloc.getPid(), Permissions.READ_ONLY);
            page.insertRecord(malloc, record);

            index.insert(new TransactionId(0), record.getField(0), malloc);
        }
        return td;
    }

    /**
     * åˆ›å»ºä¸€ä¸ªç®€å•çš„è¡¨å¹¶æ’å…¥å…ƒç»„ï¼Œæž„å»ºä¸»é”®ç´¢å¼•ï¼Œæ­¤è¡¨åªæœ‰ä¸‰åˆ—ï¼šINTã€DOUBLEã€STRINGï¼Œå…¶ä¸­ INT åˆ—ä¸ºä¸»é”®åˆ—
     * <P>ä»–ä»¬çš„åˆ—åè¢«è®¾ç½®ä¸º x, y, z</P>
     * @param f å¯¹å¾…æ’å…¥ record åº”ç”¨çš„å‡½æ•°ï¼Œrecord ä¸»é”®è¢«è®¾ç½®ä¸ºè¡Œæ•°ä¸‹æ ‡
     * @throws Exception
     */
    public static TableDesc createSimpleAndInsert(int rows, String tableName, Function<Record, Record> f) throws Exception {
        TableDesc td = createTableDesc(1, 1, 1, tableName,
                i -> i == 0 ? IndexType.indexSetToInt(Set.of(IndexType.PRIMARY_KEY, IndexType.BTREE, IndexType.BTREE_UNIQUE)) : 0,
                i -> {
                    if (i == 0)
                        return "x";
                    if (i == 1)
                        return "y";
                    if (i == 2)
                        return "z";
                    return null;
                });
        Database.getCatalog().createTable(td);

        HeapPageManager pm = (HeapPageManager) Database.getCatalog().getPageManager(tableName);
        BufferPool bufferPool = Database.getBufferPool();
        BTreeIndex index = (BTreeIndex) Database.getCatalog().getIndex(tableName, 0, IndexType.BTREE);
        for (int i = 0; i < rows; i++) {
            Record record = createRecord(1, 1, 1, tableName);
            record.setField(0, new IntField(i));
            record.setField(1, new DoubleField(i));
            record.setField(2, new StringField(String.valueOf(i)));
            if (f != null) {
                record = f.apply(record);
            }

            RecordId malloc = pm.malloc();

            HeapPage page = (HeapPage) bufferPool.getPage(new TransactionId(0), malloc.getPid(), Permissions.READ_ONLY);
            page.insertRecord(malloc, record);

            index.insert(new TransactionId(0), record.getField(0), malloc);
        }
        Database.getBufferPool().transactionReleaseLock(new TransactionId(0));
        return td;
    }


    public static Record insertAndRunLog(int val, RecordId recordId, TransactionId tid) throws Exception {
        TableDesc td = Database.getCatalog().getTableDesc(recordId.getPid().getTableName());
        Record record = new Record(td);
        record.setRecordId(recordId);

        record.setField(0, new IntField(val));
        record.setField(1, new DoubleField(val));
        record.setField(2, new StringField("abc"));
        record.setValid(true);
        record.setLastModify(tid);

        HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, recordId.getPid(), Permissions.READ_ONLY);
        page.insertRecord(recordId, record);

        Database.getCatalog().getIndex(recordId.getPid().getTableName(), td.getPrimaryKeyFieldIndex(), IndexType.BTREE)
                .insert(tid, new IntField(val), recordId);

        UndoLog undoLog = Database.getLogBuffer().createInsertUndoLog(tid, record);
        record.setLogPointer(undoLog.getId());

        Database.getLogBuffer().createInsertRedoLog(tid, record);



        return record;
    }

    public static void updateAndRunLog(Record oldRecord, Record newRecord, TransactionId tid) throws DbException {
        UndoLog undoLog = Database.getLogBuffer().createUpdateUndoLog(tid, oldRecord);

        newRecord.setLastModify(tid);
        newRecord.setLogPointer(undoLog.getId());
        HeapPage page = (HeapPage) Database.getBufferPool()
                .getPage(tid, newRecord.getRecordId().getPid(), Permissions.READ_ONLY);
        page.updateRecord(newRecord.getRecordId(), newRecord);

        Database.getLogBuffer().createUpdateRedoLog(tid, newRecord);
    }


    public static void deleteAndRunLog(Record delRecord,  TransactionId tid) throws DbException {
        UndoLog undoLog = Database.getLogBuffer().createDeleteUndoLog(tid, delRecord);

        delRecord.setLastModify(tid);
        delRecord.setLogPointer(undoLog.getId());
        HeapPage page = (HeapPage) Database.getBufferPool()
                .getPage(tid, delRecord.getRecordId().getPid(), Permissions.READ_ONLY);
        page.updateRecord(delRecord.getRecordId(), delRecord);

        Database.getLogBuffer().createDeleteRedoLog(tid, delRecord.getRecordId());
    }


    public static Record[]  getRecordAr(String tb, TransactionId tid) throws DbException {
        BTreeSeqScan scan = new BTreeSeqScan(tid, tb, null, null);
        scan.open();
        return scan.getRecordAr();
    }
}

