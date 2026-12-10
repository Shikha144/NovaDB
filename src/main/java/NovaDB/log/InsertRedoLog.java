package novadb.log;

import novadb.common.*;
import novadb.exception.DbException;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.TransactionId;
import lombok.Getter;
import lombok.Setter;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.util.NoSuchElementException;

/**
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
public class InsertRedoLog implements RedoLog {

    /**
     * å¾…é‡æ–°æ’å…¥çš„æ•°æ®ï¼Œå¯èƒ½æ˜¯ {@link UndoLog} æˆ– {@link novadb.storage.Record}<P>
     * <B>å¦‚æžœæ˜¯é¡µé¢ä¸­çš„ {@link novadb.storage.Record}ï¼Œé‚£ä¹ˆå¿…é¡»ä¿å­˜ä»–ä»¬çš„æ·±æ‹·è´ï¼Œé˜²æ­¢è®°å½•å‘ç”Ÿæ”¹å˜</B> <P>
     * {@link UndoLog} åœ¨å†…å­˜ä¸­ç»ä¸ä¼šè¢«ä¿®æ”¹ï¼ˆé™¤äº†å¼•ç”¨è®¡æ•°ï¼‰
     */
    @Getter // for test
    private final DbSerializable data;
    /**
     * å¾…é‡åšæ•°æ®æ‰€å±žçš„é¡µ
     */
    private final PageId pid;
    /**
     * åœ¨ä¸šå†…çš„æ’æ§½
     */
    private final int dataId;
    /**
     * å¯¹åº”çš„äº‹åŠ¡ ID
     */
    private final TransactionId tid;
    /**
     * æ—¥å¿—çš„ LSN
     */
    @Getter
    @Setter
    private long lsn = -1;

    public InsertRedoLog(DbSerializable data, PageId pid, int dataId, TransactionId tid) {
        if (data instanceof Record) {
            this.data = ((Record) data).clone();
        } else {
            this.data = data;
        }
        this.pid = pid;
        this.dataId = dataId;
        this.tid = tid;
    }


    public InsertRedoLog(ByteArray byteAr) throws ParseException {
        byteAr = byteAr.readByteArray(byteAr.readInt());

        byte type = byteAr.readByte();
        if (type != INSET_REDO && type != INSET_UNDO_REDO) {
            throw new IllegalStateException("ä¸åˆæ³•çš„ç±»åž‹ï¼Œæ—¥å¿—ç±»åž‹ä¸Žæ­¤ç±»åž‹ä¸ç¬¦åˆ");
        }

        setLsn(byteAr.readLong());
        this.tid = new TransactionId(byteAr.readLong());

        int tableNameLen = byteAr.readInt();
        String tableName = byteAr.readString(tableNameLen);
        this.pid = new PageId(tableName, byteAr.readInt());
        this.dataId = byteAr.readInt();

        if (type == INSET_REDO) {
            Record record = new Record(Database.getCatalog().getTableDesc(tableName));
            record.deserialize(byteAr);
            record.setRecordId(new RecordId(pid, dataId));
            this.data = record;
        } else {
            UndoLog log = new UndoLog(new UndoLogId(pid, dataId));
            log.deserialize(byteAr);
            this.data = log;
        }
    }


    @Override
    public ByteArray serialized() {
        ByteArray byteAr = new ByteList();
        byteAr.writeByte(getType())
                .writeLong(getLsn())
                .writeLong(xid().getXid())
                .writeInt(pid.getTableName().getBytes(StandardCharsets.UTF_8).length)
                .writeString(pid.getTableName())
                .writeInt(pid.getPageNumber())
                .writeInt(dataId)
                .writeByteArray(data.serialized());
        return new ByteList()
                .writeInt(byteAr.length())
                .writeByteArray(byteAr);
    }

    @Override
    public byte getType() {
        return data instanceof Record ? INSET_REDO : INSET_UNDO_REDO;
    }

    @Override
    public int size() {
        return this.serialized().length();
    }

    @Override
    public void redoIfNecessary() throws DbException {
        if (data instanceof Record record) {
            HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, pid, Permissions.READ_ONLY);
            if (page.getLsn() >= this.lsn) {
                return;
            }
            try {
                page.insertRecord(dataId, record);

                // åˆ†é…æ± ç§»é™¤
                HeapPageManager pm = (HeapPageManager) Database.getCatalog().getPageManager(pid.getTableName());
                pm.malloc(new RecordId(pid, dataId));
            } catch (DbException ignore) {
                // ç”±äºŽ fuzzle ckp å¯èƒ½è½åŽï¼Œå› æ­¤é¡µé¢å¯èƒ½å·²è¢«åˆ·å›žï¼Œå› æ­¤å¯èƒ½æ’å…¥ä½ç½®éžç©º
            }
            page.markDirty(true);
            return;
        }
        if (data instanceof UndoLog log) {
            UndoLogPage page = (UndoLogPage) Database.getBufferPool().getPage(tid, pid, Permissions.READ_ONLY);
            if (page.getLsn() >= this.lsn) {
                return;
            }
            try {
                page.insertUndoLog(dataId, log);

                // åˆ†é…æ± ç§»é™¤
                UndoLogPageManager pm = (UndoLogPageManager) Database.getCatalog().getPageManager(pid.getTableName());
                pm.malloc(new UndoLogId(pid, dataId));
            } catch (DbException ignore) {
                // ç”±äºŽ fuzzle ckp å¯èƒ½è½åŽï¼Œå› æ­¤é¡µé¢å¯èƒ½å·²è¢«åˆ·å›žï¼Œå› æ­¤å¯èƒ½æ’å…¥ä½ç½®éžç©º
            }
            page.markDirty(true);
            return;
        }
        throw new DbException("æœªçŸ¥çš„æ•°æ®");
    }

    @Override
    public TransactionId xid() {
        return tid;
    }

    @Override
    public PageId getPageId() {
        return pid;
    }

}

