package novadb.execution;

import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.index.Index;
import novadb.index.IndexType;
import novadb.log.UndoLog;
import novadb.optimizer.TableStateView;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.ReadView;
import novadb.transaction.TransactionId;
import lombok.NonNull;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Insert æŽ¥å—ä¸€äº›å…ƒç»„ï¼Œå¹¶å‡†å¤‡å°†ä»–ä»¬æ’å…¥åˆ°é¡µä¸­ï¼Œæ›´ç¡®åˆ‡çš„è¯´ï¼ŒInsert å°†åšå¦‚ä¸‹äº‹æƒ…ï¼š
 * <ol>
 *     <li>å®Œå¤‡è¿™äº›å…ƒç»„ï¼Œè¿™åŒ…æ‹¬è®¾ç½®æœ‰æ•ˆä½ä¸ºçœŸï¼Œè®¾ç½®æœ€åŽä¿®æ”¹çš„äº‹åŠ¡ ID ä¸ºå½“å‰äº‹åŠ¡</li>
 *     <li>
 *         èŽ·å–è¡¨é”ï¼Œåˆ¤æ–­å¾…æ’å…¥å”¯ä¸€ç´¢å¼•é”®æ˜¯å¦é‡å¤ï¼Œå¦‚æžœé‡å¤åˆ™æŠ›å‡ºå¼‚å¸¸ï¼Œè¯·æ³¨æ„ï¼Œ<strong>å·²ç»æ’å…¥çš„è®°å½•ä¸ä¼šå–æ¶ˆ</strong>ï¼Œ
 *         ç”±äºŽå­˜åœ¨è¢«é€»è¾‘åˆ é™¤çš„è®°å½•ä»¥åŠå…¶ä»–äº‹åŠ¡å¹¶å‘ï¼Œå…·ä½“åˆ¤æ–­è§„åˆ™å¦‚ä¸‹ï¼š
 *          <ul>
 *              <li>ä½¿ç”¨ç´¢å¼•æœç´¢ç­‰å€¼æ¡ä»¶çš„è®°å½• ID åˆ—è¡¨ï¼Œå¦‚æžœå­˜åœ¨ä»»æ„ä¸€ä¸ªè¡Œè®°å½•è¢«å…¶ä»–äº‹åŠ¡é”å®šï¼Œåˆ™è®¤ä¸ºå·²æœ‰è®°å½•ï¼ŒæŠ›å‡ºå¼‚å¸¸</li>
 *              <li>å¦åˆ™ï¼ŒéåŽ†è¡Œè®°å½•ï¼Œå¦‚æžœå­˜åœ¨è®°å½•ï¼Œå…¶äº‹åŠ¡ ID å¯¹æœ¬äº‹åŠ¡ä¸å¯è§(ä½¿ç”¨å½“å‰è¯»)ï¼Œåˆ™è®¤ä¸ºå·²æœ‰è®°å½•ï¼ŒæŠ›å‡ºå¼‚å¸¸</li>
 *              <li>å¦åˆ™ï¼Œå¦‚æžœå­˜åœ¨è®°å½•æœ‰æ•ˆä½ä¸ºçœŸï¼Œåˆ™è®¤ä¸ºå·²æœ‰è®°å½•ï¼ŒæŠ›å‡ºå¼‚å¸¸</li>
 *              <li>å¦åˆ™ï¼Œå¯ä»¥å®‰å…¨çš„æ’å…¥</li>
 *          </ul>
 *     </li>
 *     <li>å‘ {@link novadb.storage.HeapPageManager} ç”³è¯·ä¸€ä¸ª {@link novadb.storage.RecordId}ï¼Œå¯¹è¡Œè®°å½• ID ä¸Šé”ï¼Œé”ç»ä¸ä¼šå µå¡ž</li>
 *     <li>äº§ç”Ÿ {@link novadb.log.UndoLog}ï¼Œå¹¶è®¾ç½®è®°å½•çš„ä¸Šä¸€ä¸ªç‰ˆæœ¬</li>
 *     <li>å‘é¡µé¢æ’å…¥å…ƒç»„</li>
 *     <li>è°ƒç”¨ {@link novadb.log.LogBuffer} åˆ›å»º {@link novadb.log.InsertRedoLog}ï¼Œå°†é¡µé¢å¼„è„å¹¶æ”¾å…¥ flushLst ä¸­</li>
 *     <li>ä¸ºè®°å½•æ¯ä¸€ä¸ªåŒ…å«ç´¢å¼•çš„å­—æ®µå»ºç«‹ç´¢å¼•</li>
 *     <li>åŠ¨æ€ç»´æŠ¤ç›´æ–¹å›¾ï¼Œç›´æ–¹å›¾å…è®¸ä¸€å®šçš„è¯¯å·®ï¼Œä¸ç®¡æ˜¯å¦å›žæ»šï¼Œéƒ½æ‰§è¡Œæ’å…¥</li>
 *     <li>é‡Šæ”¾è¡¨é”</li>
 *     <li><strong>Insert å°†åœ¨ {@link #open()} æ—¶å®Œæˆä¸€åˆ‡æ“ä½œ</strong>ï¼Œåœ¨ {@link #next()} æ—¶ï¼Œä»…è¿”å›žä¸€è¡Œè®°å½•å½±å“çš„è¡Œæ•°ï¼Œå¤šæ¬¡è°ƒç”¨å°†è¿”å›ž null </li>
 * </ol>
 *
 * @Author happysnaker
 * @Date 2022/12/4
 * @Email happysnaker@foxmail.com
 */
public class Insert extends AbstractOpIterator {

    final static Map<String, ReentrantLock> tableLock = new ConcurrentHashMap<>();

    /**
     * èŽ·å–é”ï¼Œç”±äºŽä¸€æ¬¡æ“ä½œå°†é‡Šæ”¾é”ï¼Œå› æ­¤è¿™é‡Œæ˜¯åŸºäºŽçº¿ç¨‹çš„è€Œä¸æ˜¯åŸºäºŽäº‹åŠ¡çš„é”ï¼Œä¸€æ¬¡æ“ä½œæ€»æ˜¯å•çº¿ç¨‹çš„
     *
     * @param tableName
     * @return
     */
    protected static ReentrantLock getLock(String tableName) {
        if (!tableLock.containsKey(tableName)) {
            synchronized (tableLock) {
                tableLock.putIfAbsent(tableName, new ReentrantLock());
            }
        }
        return tableLock.get(tableName);
    }

    OpIterator child;

    TransactionId tid;

    int rowsAffected;

    ReadView readView;

    public Insert(@NonNull OpIterator child, @NonNull TransactionId tid) {
        this.child = child;
        this.tid = tid;
        this.readView = ReadView.createReadView(tid, ReadView.READ_COMMIT);
    }

    private void assertUnique(TableDesc td, Record record) throws DbException, IOException {
        for (int i = 0; i < td.numFields(); i++) {
            Set<IndexType> set = IndexType.intToIndexSet(td.getIndexType(i));
            for (IndexType indexType : set) {
                if (indexType != IndexType.BTREE && indexType != IndexType.HASH) {
                    continue;
                }
                Index index = indexType == IndexType.BTREE ? Database.getCatalog().getIndex(td.getTableName(), i, IndexType.BTREE)
                        : Database.getCatalog().getIndex(td.getTableName(), i, IndexType.HASH);

                boolean unique = (indexType == IndexType.BTREE && set.contains(IndexType.BTREE_UNIQUE)) ||
                        (indexType == IndexType.HASH && set.contains(IndexType.HASH_UNIQUE));
                if (unique) {
                    List<RecordId> search = index.search(tid, Predicate.Op.EQUALS, record.getField(i));

                    boolean hasRecord = false;
                    for (RecordId recordId : search) {
                        TransactionId holdLock = Database.getLockTable().holdLock(recordId);
                        if (holdLock != null && !holdLock.equals(tid)) {
                            hasRecord = true;
                            break;
                        }

                        Record r = ((HeapPage) Database.getBufferPool()
                                .getPage(tid, recordId.getPid(), Permissions.READ_ONLY)).readRecord(recordId);
                        if (!readView.isVisible(r)) {
                            hasRecord = true;
                            break;
                        }

                        if (r.isValid()) {
                            hasRecord = true;
                            break;
                        }
                    }

                    if (hasRecord) {
                        throw new DbException("Duplicated insert val " + record.getField(i));
                    }
                }
            }
        }
    }

    private void doCreateIndex(TableDesc td, Record record) throws DbException, IOException {
        for (int i = 0; i < td.numFields(); i++) {
            Set<IndexType> set = IndexType.intToIndexSet(td.getIndexType(i));
            for (IndexType indexType : set) {
                if (indexType != IndexType.BTREE && indexType != IndexType.HASH) {
                    continue;
                }
                Index index = indexType == IndexType.BTREE ? Database.getCatalog().getIndex(td.getTableName(), i, IndexType.BTREE)
                        : Database.getCatalog().getIndex(td.getTableName(), i, IndexType.HASH);

                index.insert(tid, record.getField(i), record.getRecordId());
            }
        }
    }

    private void doInsert(Record record) throws IOException, DbException {
        // step1
        record.setValid(true);
        record.setLastModify(tid);

        // step2
        getLock(child.getTableDesc().getTableName()).lock();
        try {
            assertUnique(child.getTableDesc(), record);

            // step3
            HeapPageManager pm = (HeapPageManager) Database.getCatalog().getPageManager(child.getTableDesc().getTableName());
            RecordId malloc = pm.malloc();
            record.setRecordId(malloc);
            Database.getLockTable().lock(tid, malloc);

            // step4
            long s = System.currentTimeMillis();
            UndoLog undoLog = Database.getLogBuffer().createInsertUndoLog(tid, record);
            record.setLogPointer(undoLog.getId());
            System.out.println(System.currentTimeMillis() - s);

            // step5
            HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, malloc.getPid(), Permissions.READ_ONLY);
            page.insertRecord(malloc, record);

            // step6

            assert record.getRecordId() != null;
            Database.getLogBuffer().createInsertRedoLog(tid, record);


            // step7
            s = System.currentTimeMillis();
            doCreateIndex(child.getTableDesc(), record);
            System.out.println(System.currentTimeMillis() - s);

            // step8
            TableStateView.getInstance().insertRecord(child.getTableDesc().getTableName(), record);
        } finally {
            // step9
            getLock(child.getTableDesc().getTableName()).unlock();
        }
    }


    @Override
    protected void openOpIterator() throws DbException {
        child.open();

        for (Record record : child.getRecordAr()) {
            try {
                doInsert(record);
            } catch (DbException | IOException e) {
                throw new DbException(e);
            }
            rowsAffected++;
        }
        assert rowsAffected > 0; // ä¸å…è®¸æ’å…¥ç©ºè¡Œ
    }

    @Override
    protected void closeOpIterator() throws DbException {
        child.close();
    }

    @Override
    protected Record fetchNext() throws DbException {
        if (rowsAffected < 0) {
            return null;
        }
        Record record = new Record(getTableDesc());
        record.setField(0, new IntField(rowsAffected));
        rowsAffected = -rowsAffected;
        return record;
    }

    @Override
    public void rewind() throws DbException {
        child.rewind();
        rowsAffected = Math.abs(rowsAffected);
    }

    @Override
    public TableDesc getTableDesc() {
        return new TableDesc(new String[]{"rowsAffected"}, new Type[]{Type.INT_TYPE});
    }
}

