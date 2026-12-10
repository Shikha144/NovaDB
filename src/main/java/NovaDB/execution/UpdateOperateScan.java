package novadb.execution;

import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.index.IndexType;
import novadb.optimizer.LogicalFilterNode;
import novadb.optimizer.LogicalPlan;
import novadb.optimizer.TableState;
import novadb.optimizer.TableStateView;
import novadb.storage.HeapPage;
import novadb.storage.Record;
import novadb.storage.RecordId;
import novadb.storage.TableDesc;
import novadb.transaction.ReadView;
import novadb.transaction.TransactionId;

import java.util.*;

import static novadb.optimizer.LogicalPlan.sortFilters;

/**
 * æ­¤ç±»é’ˆå¯¹æ›´æ–°æ“ä½œï¼ˆUpdate å’Œ Deleteï¼‰è¿›è¡Œè®°å½•æ‰«æ
 * <P>æ­¤ç±»æŽ¥å—æ›´æ–°è¯­å¥çš„ WHERE è¿‡æ»¤å™¨ï¼Œä»¥æœ€ä½³æ–¹å¼èŽ·å–è¡Œè®°å½•ï¼Œæ­¤ç±»å°†å¯¹è¿™äº›è¡Œè®°å½•åŠ é”(æ„å‘³ç€å¯èƒ½ä¼šå µå¡ž)ï¼Œç„¶åŽä½œä¸ºè¿ç®—ç¬¦è¾“å‡ºè¿™äº›è¡Œè®°å½•</P>
 * <P>æ­¤ç±»ä¸Ž {@link BTreeSeqScan} å’Œ {@link LogicalPlan#decideBestSubPlan(Map, Map, String, List, TransactionId)}
 * å…·å¤‡ç±»ä¼¼çš„é€»è¾‘ï¼Œå¯ä»¥å¤ç”¨å¤§å¤šæ•°é€»è¾‘ï¼Œä½†æ˜¯æœ‰ä¸€äº›ç»†å¾®çš„å·®åˆ«</P>
 * <P>æ­¤ç±»ç»ä¸ä¼šä½¿ç”¨ MVCCï¼Œå½“ä¸€ä¸ªäº‹åŠ¡æ­£åœ¨å¯¹ä¸€ä¸ªè¡Œè®°å½•è¿›è¡Œæ›´æ–°æ“ä½œæ—¶ï¼Œ
 * æ­¤ç±»ä¸åº”è¯¥å¯¹å…¶ä¸Šä¸€ä¸ªç‰ˆæœ¬æ“ä½œï¼Œè€Œæ˜¯åº”è¯¥å µå¡žåœ¨è¡Œé”ä¸Šï¼Œç­‰å¾…å…¶ä»–äº‹åŠ¡æ“ä½œå®Œæ¯•</P>
 * <p>æ­¤ç±»å°†è¿‡æ»¤é‚£äº›å¯è§çš„ï¼Œå¹¶ä¸”å·²ç»è¢«åˆ é™¤çš„å…ƒç»„ã€‚æ­¤ç±»å°†ä½¿ç”¨ {@link ReadView#READ_COMMIT} åˆ¤æ–­è®°å½•æ˜¯å¦çœŸæ­£åˆ é™¤</p>
 * <P>ç”±äºŽå µå¡žï¼Œå½“å…¶ä»–äº‹åŠ¡æäº¤åŽï¼Œæœ¬äº‹åŠ¡ç­‰å¾…çš„è¡Œè®°å½•å¯èƒ½ä¸å†ç¬¦åˆè¿‡æ»¤æ¡ä»¶ï¼Œå› æ­¤èŽ·å–é”åŽï¼Œæ­¤ç±»å°†è¿‡æ»¤é‚£äº›ä¸å†ç¬¦åˆæ¡ä»¶çš„è®°å½•ï¼Œå¹¶é‡Šæ”¾é”</P>
 * <P>å½“è°ƒç”¨ {@link #open()} æ—¶ï¼Œæ­¤ç±»ä¼šå¼€å§‹èŽ·å–é”çš„é€»è¾‘ï¼Œä¸€æ—¦æ£€æµ‹åˆ°æ­»é”ï¼Œåˆ™ä¼šæŠ›å‡º {@link novadb.exception.DeadLockException}</P>
 * <P>æ­¤ç±»ä¼šè¿‡æ»¤æŽ‰ä»»ä½•è¢«é€»è¾‘åˆ é™¤çš„è®°å½•ï¼Œä¸€æ—¦è¿‡æ»¤æ“ä½œå‘ç”Ÿï¼Œæ­¤ç±»å°†ç«‹å³é‡Šæ”¾è®°å½•ä¸Šçš„é”</P>
 * <P>è¿‡æ­¤ç±»äº§ç”Ÿçš„è®°å½•æµæŒ‡å‘é¡µé¢ä¸­çš„è®°å½•ï¼Œå¯¹è¿­ä»£äº§ç”Ÿçš„è®°å½•ä¿®æ”¹å°†ä¼šååº”åˆ°å¯¹äºŽé¡µé¢ä¸­</P>
 *
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public class UpdateOperateScan extends AbstractOpIterator {

    TransactionId tid;

    LogicalPlan lp;

    TableDesc td;


    List<Record> records = new ArrayList<>();

    Iterator<Record> iterator;

    public UpdateOperateScan(TransactionId tid, LogicalPlan lp) {
        this.tid = tid;
        this.lp = lp;

        if (lp.getTableMap() == null || lp.getTableMap().size() != 1) {
            throw new IllegalArgumentException("Update statement only support one table.");
        }
        this.td = Database.getCatalog().getTableDesc(lp.getTableMap().values().iterator().next());
    }

    @Override
    protected Record fetchNext() throws DbException {
        return iterator.hasNext() ? iterator.next() : null;
    }

    @Override
    protected void closeOpIterator() throws DbException {
        tid = null;
        lp = null;
    }

    @Override
    protected void openOpIterator() throws DbException {
        List<LogicalFilterNode> filters = lp.getFilters();
        OpIterator it = decideBestSubPlan(lp.getTableMap().keySet().iterator().next(), filters, tid);

        it.open();
        while (it.hasNext()) {
            Record next = it.next();
            boolean prevHoldLock = Database.getLockTable().holdLock(tid, next.getRecordId());
            Database.getLockTable().lock(tid, next.getRecordId());
            // åŠ é”ä¹‹åŽé‡æ–°è¯»ä¸€éï¼ŒåŒé‡éªŒè¯ï¼Œå› ä¸ºè®°å½•å¯èƒ½è¢«ä¿®æ”¹é¢äº†
            next = ((HeapPage) Database.getBufferPool()
                    .getPage(tid, next.getRecordId().getPid(), Permissions.READ_ONLY)).readRecord(next.getRecordId());
            if (next.isValid() && filter(next, filters)) {
                records.add(next);
            } else {
                // å¿…é¡»è¦å°å¿ƒï¼Œå¦‚æžœäº‹åŠ¡ä¹‹å‰å°±æŒæœ‰é”ï¼Œé‚£ä¹ˆä¸èƒ½é‡Šæ”¾å®ƒä»¬ï¼ï¼ï¼
                if (!prevHoldLock) {
                    Database.getLockTable().unsafeUnLock(tid, next.getRecordId());
                }
            }
        }

        this.iterator = records.iterator();
    }

    /**
     * åˆ¤æ–­è®°å½•æ˜¯å¦ç¬¦åˆè¿‡æ»¤æ¡ä»¶
     * @param record è®°å½•
     * @param filters è¿‡æ»¤æ¡ä»¶
     * @return çœŸåˆ™ç¬¦åˆ
     */
    private boolean filter(Record record, List<LogicalFilterNode> filters) {
        if (filters == null) {
            return true;
        }
        boolean ans = true;
        for (LogicalFilterNode filter : filters) {
            int i = td.fieldNameToIndex(filter.getFieldPureName());
            Predicate predicate = new Predicate(i, filter.getOp(), filter.parseConstant(td));
            boolean valid = predicate.filter(record);

            if (filter.isAnd() && !valid) {
                ans = false;
            }

            // or æ¡ä»¶åªè¦æ»¡è¶³ä¸€ä¸ªç›´æŽ¥è¿”å›ž
            if (!filter.isAnd() && valid) {
                return true;
            }
        }
        return ans;
    }

    /**
     * æ ¹æ® Predicate ç»™å‡ºæœ€ä¼˜çš„æ‰§è¡Œè®¡åˆ’ï¼Œæ­¤æ–¹æ³•è¿”å›žçš„è¿­ä»£æµå°†ä½¿ç”¨å½“å‰è¯»ï¼Œç¦ç”¨ MVCC
     * @return
     */
    public OpIterator getBestFilterOpIterator(
            LogicalPlan lp, Set<IndexType> indexTypes, Predicate predicate, TransactionId tid, String tableAlias) {
        if (predicate.getOp() == Predicate.Op.EQUALS && indexTypes.contains(IndexType.HASH)) {
            return new HashSeqScanDisableMvcc(tid, lp.getTableName(tableAlias), tableAlias, predicate);
        } else if (indexTypes.contains(IndexType.BTREE)) {
            return new BTreeSeqScanDisableMvcc(tid, lp.getTableName(tableAlias), tableAlias, predicate);
        } else {
            return new Filter(predicate, new BTreeSeqScanDisableMvcc(tid, lp.getTableName(tableAlias), tableAlias, null));
        }
    }


    /**
     * æ ¹æ®ç»™å®šçš„è¿‡æ»¤æ¡ä»¶ï¼Œå†³å®šå‡ºæœ€ä½³çš„é¡ºåºå°†å…¶ç»„åˆ.
     * <p>
     * æ‰€è°“çš„æœ€ä½³é¡ºåºæŒ‡ï¼š
     *     <ul>
     *         <li>
     *             <strong>å¯¹äºŽ ANDï¼Œæœ‰ç´¢å¼•çš„ä¼˜å…ˆè€ƒè™‘ï¼Œå¦‚æžœéƒ½å…·å¤‡ç´¢å¼•åˆ™æŒ‰ç…§åŸºæ•°ä»Žå°åˆ°å¤§æ‰§è¡Œ</strong>
     *         </li>
     *         <li>
     *             å¯¹äºŽ ORï¼Œå°†æŒ‰ç…§é¡ºåºè¿›è¡ŒåŒ¹é…ï¼Œæœ‰ç´¢å¼•åˆ™èµ°ç´¢å¼•
     *         </li>
     *     </ul>
     *
     * </P>
     *  @param tableAlias è¡¨åˆ«å
     *
     * @param filters å…³äºŽæ­¤è¡¨çš„è¿‡æ»¤èŠ‚ç‚¹
     */
    public OpIterator decideBestSubPlan(String tableAlias, List<LogicalFilterNode> filters, TransactionId tid) throws DbException {
        if (filters == null || filters.isEmpty()) {
            return new BTreeSeqScanDisableMvcc(tid, lp.getTableName(tableAlias), tableAlias, null);
        }
        OpIterator iterator = null;
        TableState state = TableStateView.getInstance().getTableState(lp.getTableName(tableAlias));
        sortFilters(filters, state, td);

        for (LogicalFilterNode filter : filters) {
            int field = td.fieldNameToIndex(filter.getFieldPureName());
            Predicate predicate = new Predicate(field, filter.getOp(), filter.parseConstant(td));
            Set<IndexType> indexTypes = IndexType.intToIndexSet(td.getIndexType(field));

            if (iterator == null) {
                iterator = getBestFilterOpIterator(lp, indexTypes, predicate, tid, tableAlias);
            } else {
                if (filter.isAnd()) {
                    iterator = new Filter(predicate, iterator);
                } else {
                    iterator = new UnionOnOr(iterator, getBestFilterOpIterator(lp, indexTypes, predicate, tid, tableAlias));
                }
            }
        }
        return iterator;
    }


    @Override
    public void rewind() throws DbException {
        iterator = records.iterator();
    }

    @Override
    public TableDesc getTableDesc() {
        return td;
    }

    /**
     * ä¸€ä¸ªè¾…åŠ©ç±»ï¼Œç»§æ‰¿è‡³ {@link BTreeSeqScan}ï¼Œç¦ç”¨ MVCC åŠŸèƒ½ï¼Œç”±æ­¤ç±»è¿”å›žçš„å…ƒç»„æŒ‡å‘é¡µä¸­çš„å…ƒç»„<P>
     * æ­¤ç±»å°†æ˜¾ç¤ºè¿‡æ»¤é‚£äº›å¯¹äº‹åŠ¡å¯è§å¹¶ä¸”éžæœ‰æ•ˆçš„è®°å½•ï¼Œè¿™å°†é€šè¿‡ {@link ReadView#READ_COMMIT} çº§åˆ«åˆ¤æ–­
     */
    static class BTreeSeqScanDisableMvcc extends BTreeSeqScan {

        public BTreeSeqScanDisableMvcc(TransactionId tid, String tableName, String tableAlias, Predicate predicate) {
            super(tid, tableName, tableAlias, predicate);
        }

        @Override
        protected void openOpIterator() throws DbException {
            super.openOpIterator();
            super.readView = ReadView.createReadView(tid, ReadView.READ_COMMIT); // å½“å‰è¯»
        }

        @Override
        protected Record fetchNext() throws DbException {
            Record record = null;
            while (iterator.hasNext()) {
                RecordId next = iterator.next();
                HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, next.getPid(), Permissions.READ_ONLY);
                record = page.readRecord(next);
                // å¦‚æžœè®°å½•å¯è§å¹¶ä¸”å·²ç»è¢«åˆ é™¤ï¼Œåˆ™è¿‡æ»¤
                if (super.readView.isVisible(record) && !record.isValid()) {
                    continue;
                }
                // å…¶ä»–æƒ…å†µä¸‹ç›´æŽ¥è¿”å›ž
                return record;
            }
            return null;
        }
    }

    /**
     * ç»§æ‰¿å“ˆå¸Œç´¢å¼•ï¼Œç¦ç”¨ MVCC åŠŸèƒ½
     * <P> TODOï¼šæ­¤ç±»ä¸Ž BTreeSeqScanDisableMvcc å†—ä½™ï¼Œå¯è€ƒè™‘å°† HashSeqScan å’Œ BtreeSeqScan æ”¹æˆç»§æ‰¿æŠ½è±¡ç±»çš„æ–¹å¼ï¼Œæ­¤ç±»ä¸Ž BTreeSeqScanDisableMvcc
     * åˆå¹¶ï¼Œä»¥ç»„åˆçš„æ–¹å¼æš´éœ²åŠŸèƒ½</P>
     */
    static class HashSeqScanDisableMvcc extends HashSeqScan {
        public HashSeqScanDisableMvcc(TransactionId tid, String tableName, String tableAlias, Predicate predicate) {
            super(tid, tableName, tableAlias, predicate);
        }

        @Override
        protected void openOpIterator() throws DbException {
            super.openOpIterator();
            super.readView = ReadView.createReadView(tid, ReadView.READ_COMMIT); // å½“å‰è¯»
        }

        @Override
        protected Record fetchNext() throws DbException {
            Record record = null;
            while (iterator.hasNext()) {
                RecordId next = iterator.next();
                HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, next.getPid(), Permissions.READ_ONLY);
                record = page.readRecord(next);
                // å¦‚æžœè®°å½•å¯è§å¹¶ä¸”å·²ç»è¢«åˆ é™¤ï¼Œåˆ™è¿‡æ»¤
                if (super.readView.isVisible(record) && !record.isValid()) {
                    continue;
                }
                // å…¶ä»–æƒ…å†µä¸‹ç›´æŽ¥è¿”å›ž
                return record;
            }
            return null;
        }
    }
}

