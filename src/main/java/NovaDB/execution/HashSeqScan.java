package novadb.execution;

import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.index.Index;
import novadb.index.IndexType;
import novadb.log.UndoLog;
import novadb.log.UndoLogId;
import novadb.log.UndoLogPage;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.ReadView;
import novadb.transaction.TransactionId;
import lombok.Getter;

import java.util.Iterator;
import java.util.List;

/**
 * ä¸€åˆ‡æŸ¥è¯¢è¿ç®—ç¬¦çš„æºå¤´ä¹‹ä¸€ï¼Œæ­¤ç±»åˆ©ç”¨å“ˆå¸Œç´¢å¼•è¿›è¡Œç­‰å€¼æ¡ä»¶ä¸‹çš„å…ƒç»„æŸ¥è¯¢ï¼Œè¿”å›žå…ƒç»„è¿­ä»£æµï¼Œ
 * æ­¤ç±»ä¼šè¿‡æ»¤è¿‡æ»¤è¢«é€»è¾‘åˆ é™¤çš„å…ƒç»„ä»¥åŠé‚£äº›äº‹åŠ¡çœ‹ä¸è§çš„å…ƒç»„ï¼ˆç”±äº‹åŠ¡éš”ç¦»æœºåˆ¶å†³å®šï¼‰ï¼Œå¹¶é€šè¿‡ç‰ˆæœ¬å¼•ç”¨èŽ·å–å¯¹æœ¬äº‹åŠ¡å¯è§çš„è®°å½•ã€‚
 * <P>æ­¤è¿ç®—ç¬¦ä»…ç”¨äºŽæŸ¥è¯¢ï¼Œæ­¤ç±»ä¸å…·å¤‡ä»»ä½•èŽ·å–é”çš„é€»è¾‘ï¼Œå¯ä»¥çœ‹çœ‹ {@link UpdateOperateScan}</P>
 * <p>æ­¤ç±»ä¸ºåŽæ¥æ·»åŠ ï¼Œä¸Ž {@link BTreeSeqScan} éƒ¨åˆ†å†—ä½™ï¼ŒåŽç»­å¯ä»¥è€ƒè™‘æ·»åŠ ä¸€ä¸ªæŠ½è±¡ç±»</p>
 * @Author happysnaker
 * @Date 2023/1/5
 * @Email happysnaker@foxmail.com
 * @see novadb.execution.UpdateOperateScan.HashSeqScanDisableMvcc
 * @see BTreeSeqScan
 */
public class HashSeqScan extends AbstractOpIterator {
    @Getter
    protected final TransactionId tid;
    @Getter
    protected final String tableName;
    @Getter
    protected final String tableAlias;
    @Getter
    protected final Predicate predicate;

    /**
     * æœ¬æ¬¡æŸ¥è¯¢ä½¿ç”¨çš„è¯»è§†å›¾
     */
    protected volatile ReadView readView;

    /**
     * @param tid        æ“ä½œçš„äº‹åŠ¡ ID
     * @param tableName  è¡¨çš„æœ¬å
     * @param tableAlias è¡¨çš„åˆ«åï¼Œå¦‚æžœä¸å­˜åœ¨ï¼Œä»–åº”è¯¥ç­‰äºŽ tableName
     * @param predicate  è°“è¯ï¼Œå¿…é¡»ä¸ºç­‰å€¼æŸ¥è¯¢
     */
    public HashSeqScan(TransactionId tid, String tableName, String tableAlias, Predicate predicate) {
        this.tid = tid;
        this.tableName = tableName;
        this.tableAlias = tableAlias == null ? tableName : tableAlias;
        this.predicate = predicate;
        assert predicate.getOp() == Predicate.Op.EQUALS;
    }


    protected List<RecordId> recordIds;
    protected Iterator<RecordId> iterator;

    @Override
    protected void closeOpIterator() throws DbException {
        iterator = null;
        recordIds = null;
    }

    @Override
    protected void openOpIterator() throws DbException {
        Index index = Database.getCatalog().getIndex(tableName, predicate.getField(), IndexType.HASH);
        recordIds = index.search(tid, predicate.getOp(), predicate.getOperand());

        this.iterator = recordIds.iterator();
        this.readView = ReadView.createReadView(tid, Database.ISOLATION_LEVEL);
    }

    @Override
    public void rewind() throws DbException {
        this.iterator = recordIds.iterator();
    }

    @Override
    protected Record fetchNext() throws DbException {
        Record record = null;
        while (iterator.hasNext()) {
            RecordId next = iterator.next();
            HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, next.getPid(), Permissions.READ_ONLY);

            record = page.readRecord(next);
            if ((record = isVisible(record)) != null && record.isValid()) {
                return record;
            }
        }
        return null;
    }

    /**
     * åˆ¤æ–­è®°å½•æ˜¯å¦å¯è§ï¼Œå¦‚æžœä¸å¯è§ï¼Œåˆ™é€’å½’èŽ·å–ä¸Šä¸€ä¸ªå¯è§çš„ç‰ˆæœ¬
     *
     * @param record å‚æ•°
     */
    protected Record isVisible(Record record) throws DbException {
        if (record == null) {
            return null;
        }
        boolean visible = readView.isVisible(record);
        if (visible) {
            return record;
        } else {
            UndoLogId uid = record.getLogPointer();
            UndoLogPage page = (UndoLogPage) Database.getBufferPool().getPage(tid, uid.pid(), Permissions.READ_ONLY);


            try {
                UndoLog undoLog = page.readUndoLog(uid);
                return isVisible(undoLog.getLastVersion(tid));
            } catch (DbException | NullPointerException e) {
                // FixMissingRecordScan ä¸ä¼šè®¾ç½® undo logï¼Œå› æ­¤æ—¥å¿—å¯èƒ½ä¸å­˜åœ¨
                return null;
            }
        }
    }

    /**
     * è¿”å›žä¸€ä¸ªæ–°çš„è¡¨æ¨¡å¼ï¼Œå…¶ä¸­å­—æ®µåä¸º tableAlias.fieldNameï¼Œåœ¨æŸ¥è¯¢ä¸­ï¼Œæˆ‘ä»¬æ€»æ˜¯ä½¿ç”¨ a.b æ¥è¡¨è¿°ä¸€ä¸ªå­—æ®µ
     * <P>æœ€ç»ˆä¼šé€šè¿‡ä¸€ä¸ªé¢å¤–çš„æŠ•å½±è¿ç®—ç¬¦å°†è¿™äº›å­—æ®µåè½¬ä¸ºç”¨æˆ·æ‰€éœ€çš„å­—æ®µå</P>
     * <P>æ­¤æ–¹æ³•ä»…ä¼šä¿®æ”¹åŽŸçºªå½•æ¨¡å¼çš„å­—æ®µåï¼Œè¡¨åã€å­—æ®µç±»åž‹å’Œç´¢å¼•ç±»åž‹å°†åŽŸå°ä¸åŠ¨</P>
     */
    @Override
    public TableDesc getTableDesc() {
        var td = Database.getCatalog().getTableDesc(this.tableName);
        Type[] typeAr = new Type[td.numFields()];
        String[] fieldAr = new String[td.numFields()];
        int[] indexAr = new int[td.numFields()];
        String alias = this.tableAlias == null ? getTableName() : this.tableAlias;
        for (int i = 0; i < td.numFields(); i++) {
            typeAr[i] = td.getFieldType(i);
            indexAr[i] = td.getIndexType(i);
            fieldAr[i] = String.format("%s.%s", alias, td.getFieldName(i));
        }
        return new TableDesc(td.getTableName(), fieldAr, typeAr, indexAr);
    }
}

