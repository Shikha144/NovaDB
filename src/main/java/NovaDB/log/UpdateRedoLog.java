package novadb.log;

import novadb.common.*;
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
public class UpdateRedoLog implements RedoLog {

    /**
     * å¾…é‡æ–°æ’å…¥çš„æ•°æ®
     */
    private final Record record;
    /**
     * å¾…é‡åšæ•°æ® ID
     */
    private final RecordId recordId;
    /**
     * å¯¹åº”çš„äº‹åŠ¡ ID
     */
    private final TransactionId tid;
    /**
     * æ—¥å¿—çš„ LSN
     */
    @Getter@Setter
    private long lsn = -1;

    public UpdateRedoLog(Record data, RecordId recordId, TransactionId tid) {
        this.record = data.clone();
        this.recordId = recordId;
        this.tid = tid;
    }


    public UpdateRedoLog(ByteArray byteAr) throws ParseException {
        byteAr = byteAr.readByteArray(byteAr.readInt());

        byte type = byteAr.readByte();
        if (type != UPDATE_REDO) {
            throw new IllegalStateException("ä¸åˆæ³•çš„ç±»åž‹ï¼Œæ—¥å¿—ç±»åž‹ä¸Žæ­¤ç±»åž‹ä¸ç¬¦åˆ");
        }

        setLsn(byteAr.readLong());
        this.tid = new TransactionId(byteAr.readLong());

        int tableNameLen = byteAr.readInt();
        String tableName = byteAr.readString(tableNameLen);
        var pid = new PageId(tableName, byteAr.readInt());
        this.recordId = new RecordId(pid, byteAr.readInt());

        Record record = new Record(Database.getCatalog().getTableDesc(tableName));
        record.deserialize(byteAr);
        record.setRecordId(recordId);
        this.record = record;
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
                .writeInt(recordId.getRecordNumber())
                .writeByteArray(record.serialized());
        return new ByteList()
                .writeInt(byteAr.length())
                .writeByteArray(byteAr);
    }

    @Override
    public byte getType() {
        return UPDATE_REDO;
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
        page.updateRecord(recordId, record);
        page.markDirty(true);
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

