package novadb.log;

import novadb.common.*;
import novadb.exception.DbException;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.TransactionId;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.text.ParseException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * é‡åšæ—¥å¿—ï¼Œ<strong>é‡åšæ—¥å¿—ä¿å­˜çš„ Record åº”è¯¥æ˜¯å®ƒä»¬çš„æ‹·è´ï¼Œä»–ä¸åº”è¯¥ä¾èµ–äºŽä¼ å…¥çš„å‚æ•°</strong>
 *
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
@Data
@Getter
@Setter
public class UndoLog implements DbSerializable {
    public static final int EXTRA_SIZE = 4 + 4 + 4 + 8;
    private UndoLogId id;

    /**
     * æ­¤ undo log æ˜¯ç”±äº‹åŠ¡æŒ‰é¡ºåºäº§ç”Ÿçš„ç¬¬å‡ ä¸ª Log
     */
    private int undoLogNo;
    /**
     * é‡åšä½ç½®æŒ‡å®šçš„è¡Œè®°å½•
     */
    private Record record;
    /**
     * é‡åšä½ç½®
     */
    private RecordId recordId;
    /**
     * äº§ç”Ÿæ­¤é‡åšæ—¥å¿—çš„äº‹åŠ¡ ID
     */
    private TransactionId tid;

    /**
     * å¼•ç”¨æŠ€æœ¯
     */
    private Set<TransactionId> reference = ConcurrentHashMap.newKeySet();

    public UndoLog(int undoLogNo, Record record, RecordId recordId, TransactionId tid) {
        this.undoLogNo = undoLogNo;
        this.record = record.clone();   // deep copy
        this.recordId = recordId;
        this.tid = tid;
        this.record.setRecordId(recordId);
    }

    public UndoLog(UndoLogId id) {
        this.id = id;
    }

    /**
     * å¯¹æ•°æ®é¡µè¿›è¡Œå›žæ»šï¼Œ<strong>è°ƒç”¨å‰éœ€ä¿è¯åœ¨æŒ‡å®šè¡ŒæŒæœ‰é”æˆ–åœ¨é‡å¯æ¢å¤æ—¶è°ƒç”¨ï¼Œæ­¤æ–¹æ³•ä¼šè¦†ç›–æŒ‡å®šä½ç½®çš„æ•°æ®</strong>
     * <P><B>å›žæ»šæ“ä½œæ˜¯å¹‚ç­‰çš„ï¼Œå›žæ»šä¼šä½¿å¾—é¡µé¢å¼„è„</B></P>
     */
    public void undo() throws DbException {
        HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, recordId.getPid(), Permissions.READ_ONLY);

        try {
            page.updateRecord(recordId, record);
        } catch (DbException e) {
            // æ— è®ºæŒ‡å®šä½ç½®ä¹‹å‰æ˜¯å¦å­˜åœ¨æ•°æ®ï¼Œéƒ½ä¼šå¼ºåˆ¶è¦†ç›–
            page.insertRecord(recordId, record);

            HeapPageManager pm = (HeapPageManager) Database.getCatalog()
                    .getPageManager(record.getRecordId().getPid().getTableName());
            pm.malloc(recordId);
        }
        page.markDirty(true);
    }


    /**
     * èŽ·å–æ­¤ undo log æŒ‡å‘çš„ä¸Šä¸€ä¸ªç‰ˆæœ¬è®°å½•ï¼Œå¢žåŠ æ­¤æ—¥å¿—çš„å¼•ç”¨è®¡æ•°
     * @param tid èŽ·å–å¼•ç”¨çš„äº‹åŠ¡ï¼Œç”¨äºŽæ›´æ–°å¼•ç”¨è®¡æ•°
     * @return ä¸Šä¸€ä¸ªç‰ˆæœ¬è®°å½•ï¼Œå¯èƒ½ä¸ºç©º
     */
    public Record getLastVersion(TransactionId tid) {
        reference.add(tid);
        return this.record.isValid() ? record : null;
    }

    /**
     * èŽ·å–æ­£åœ¨å¼•ç”¨æ­¤æ—¥å¿—çš„äº‹åŠ¡é›†åˆï¼Œæ³¨æ„ï¼Œæˆ‘ä»¬æ²¡æœ‰æä¾›é‡Šæ”¾å¼•ç”¨çš„æŽ¥å£ã€‚
     * <P>
     * {@link Purge} çº¿ç¨‹éœ€åˆ¤æ–­äº‹åŠ¡é›†åˆæ˜¯å¦éƒ½å·²å®Œæˆæ¥åˆ¤æ–­æ˜¯å¦æœ‰äº‹åŠ¡å¼•ç”¨æ­¤æ—¥å¿—
     * </P>
     * @return å¼•ç”¨è®¡æ•°
     */
    public Set<TransactionId> getReferenceCount() {
        return new HashSet<>(reference);
    }

    @Override
    public ByteArray serialized() {
        ByteArray byteAr = new ByteList();
        return byteAr.writeInt(undoLogNo)
                .writeByteArray(record.serialized())
                .writeInt(recordId.getPid().getPageNumber())
                .writeInt(recordId.getRecordNumber())
                .writeLong(tid.getXid());
    }

    /**
     * å½“ç»™å®š {@link #id} åŽï¼Œæ­¤ç±»å¯ä»¥ä»Žå­—èŠ‚æ•°ç»„ä¸­ååºåˆ—åŒ–
     * @param byteAr å­—èŠ‚æ•°ç»„
     */
    public void deserialize(ByteArray byteAr) throws ParseException {
        this.undoLogNo = byteAr.readInt();

        TableDesc td = Database.getCatalog().getTableDesc(id.getReallyTableName());
        this.record = new Record(td);
        this.record.deserialize(byteAr);

        int pageNo = byteAr.readInt(), recordNo = byteAr.readInt();
        this.recordId = new RecordId(new PageId(id.getReallyTableName(), pageNo), recordNo);
        this.record.setRecordId(this.recordId);

        this.tid = new TransactionId(byteAr.readLong());
    }
}

