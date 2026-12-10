package novadb.log;

import novadb.common.ByteArray;
import novadb.common.ByteList;
import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.storage.HeapPage;
import novadb.storage.PageId;
import novadb.storage.Record;
import novadb.storage.RecordId;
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
public class DeleteRedoLog implements RedoLog{
    /**
     * å¾…é‡åšæ•°æ® ID
     */
    @Getter
    private final RecordId recordId;
    /**
     * å¯¹åº”çš„äº‹åŠ¡ ID
     */
    private final TransactionId tid;
    /**
     * æ—¥å¿—çš„ LSN
     */
    @Setter@Getter
    private long lsn = -1;

    public DeleteRedoLog(RecordId recordId, TransactionId tid) {
        this.recordId = recordId;
        this.tid = tid;
    }


    public DeleteRedoLog(ByteArray byteAr) throws ParseException {
        byteAr = byteAr.readByteArray(byteAr.readInt());

        byte type = byteAr.readByte();
        if (type != DELETE_REDO) {
            throw new IllegalStateException("ä¸åˆæ³•çš„ç±»åž‹ï¼Œæ—¥å¿—ç±»åž‹ä¸Žæ­¤ç±»åž‹ä¸ç¬¦åˆ");
        }

        setLsn(byteAr.readLong());
        this.tid = new TransactionId(byteAr.readLong());

        int tableNameLen = byteAr.readInt();
        String tableName = byteAr.readString(tableNameLen);
        var pid = new PageId(tableName, byteAr.readInt());
        this.recordId = new RecordId(pid, byteAr.readInt());
    }


    @Override
    public ByteArray serialized() {
        ByteArray byteAr = new ByteList();
        byteAr.writeByte(getType())
                .writeLong(getLsn())
                .writeLong(xid().getXid())
                .writeInt(recordId.getPid().getTableName().getBytes(StandardCharsets.UTF_8).length)
                .writeString(recordId.getPid().getTableName())
                .writeInt(recordId.getPid().getPageNumber())
                .writeInt(recordId.getRecordNumber());
        return new ByteList()
                .writeInt(byteAr.length())
                .writeByteArray(byteAr);
    }

    @Override
    public byte getType() {
        return DELETE_REDO;
    }

    @Override
    public int size() {
        return this.serialized().length();
    }

    @Override
    public void redoIfNecessary() throws DbException {
        HeapPage page = (HeapPage) Database.getBufferPool().getPage(tid, recordId.getPid(), Permissions.READ_ONLY);
        if (page.getLsn() >= this.lsn) {
            return;
        }
        try {
            page.readRecord(recordId).setValid(false);
            page.markDirty(true);
        } catch (DbException ignore) {
            // å·²ç»è¢«åˆ é™¤
        }
    }

    @Override
    public TransactionId xid() {
        return tid;
    }

    @Override
    public PageId getPageId() {
        return recordId.getPid();
    }

}

