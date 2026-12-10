package novadb.storage;

import novadb.common.ByteArray;
import novadb.common.Database;
import novadb.exception.DbException;
import novadb.log.DataPage;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;

import static novadb.storage.Record.HIDDEN_SIZE;

/**
 * å †æ–‡ä»¶é¡µï¼Œå­˜å‚¨è¡Œè®°å½•ï¼Œæ­¤é¡µæä¾›äº†å¯¹è®°å½•çš„å¢žåˆ æ”¹æŸ¥æ“ä½œï¼Œ<strong>ä½†è¯·æ³¨æ„ï¼Œæ­¤ç±»ç»ä¸ä¿®æ”¹æˆ–æ£€æŸ¥è®°å½•çš„æœ‰æ•ˆä½ï¼ˆéšè—å­—æ®µï¼‰</strong>
 *
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
@NoArgsConstructor
public class HeapPage extends AbstractPage implements Cloneable, DataPage {

    /**
     * å­˜å‚¨æ§½ä½ï¼Œè¡¨ç¤º tuple æ˜¯å¦å­˜åœ¨ï¼Œç”±äºŽä¸€å­—èŠ‚æœ‰å…«ä½ï¼Œå› æ­¤æœ€åŽä¸€å­—èŠ‚å¯èƒ½ä¼šæœ‰äº›ä½æ•°æœªä½¿ç”¨
     */
    byte[] header;
    /**
     * å­˜å‚¨é¡µä¸­çš„å…ƒç»„
     */
    Record[] records;
    TableDesc td;
    @Getter
    private volatile long lsn;

    private volatile long firstDirtyLsn;


    /**
     * ä»Žå­—èŠ‚æ•°ç»„ä¸­åˆå§‹åŒ–é¡µï¼Œè¿™ä¼šå°†è¯»æŒ‡é’ˆæŽ¨è¿› {@link BufferPool#getPageSize()} å­—èŠ‚
     *
     * @param byteAr åŒ…å«ä¸€é¡µæ•°æ®çš„å­—èŠ‚æ•°ç»„
     */
    public HeapPage(ByteArray byteAr, PageId pid) {
        this.pid = pid;
        this.td = Database.getCatalog().getTableDesc(pid.getTableName());
        this.lsn = byteAr.readLong();

        header = new byte[getHeaderSize()];
        for (int i = 0; i < header.length; i++)
            header[i] = byteAr.readByte();

        records = new Record[getMaxNumEntries()];
        try {
            // åˆ†é…å¹¶è¯»å–è¯¥é¡µçš„å®žé™…è®°å½•
            for (int i = 0; i < records.length; i++)
                records[i] = readNextRecord(byteAr, i);
        } catch (NoSuchElementException | ParseException e) {
            e.printStackTrace();
        }
    }

    /**
     * ä»…ä»…åªæ˜¯ä¸ºäº†æµ‹è¯•
     * @param pid
     */
    public HeapPage(PageId pid) {
        this.pid = pid;
        this.td = Database.getCatalog().getTableDesc(pid.getTableName());
        header = new byte[getHeaderSize()];
        records = new Record[getMaxNumEntries()];
        Arrays.fill(header, (byte) 0);
    }


    public static ByteArray createEmptyPageData() {
        return ByteArray.allocate(BufferPool.getPageSize());
    }

    private Record readNextRecord(ByteArray data, int i) throws ParseException {
        int recordSize = td.getRecordSize() + HIDDEN_SIZE;
        ByteArray byteAr = data.readByteArray(recordSize);

        if (isSlotUsed(i, header)) {
            Record record = new Record(td);
            record.deserialize(byteAr);
            return record;
        }
        return null;
    }


    @Override
    public synchronized ByteArray serialized() {
        int recordSize = td.getRecordSize() + HIDDEN_SIZE;
        ByteArray byteAr = ByteArray.allocate(BufferPool.getPageSize());
        byteAr.writeLong(lsn);


        for (byte b : this.header) {
            byteAr.writeByte(b);
        }
        for (int i = 0; i < records.length; i++) {
            ByteArray array;
            if (!isSlotUsed(i, header)) {
                array = ByteArray.allocate(recordSize);
            } else {
                array = records[i].serialized();
            }
            byteAr.writeByteArray(array);

        }
        int zeroLen = BufferPool.getPageSize() - byteAr.getWritePos();
        int i = BufferPool.getPageSize() - 8 - header.length - recordSize * records.length;


        byteAr.writeByteArray(ByteArray.allocate(zeroLen));
        return byteAr;
    }

    private int getHeaderSize() {
        return (int) Math.ceil(getMaxNumEntries() / 8f);
    }

    @Override
    public int getMaxNumEntries() {
        int pageSize = BufferPool.getPageSize();
        int recordSize = td.getRecordSize() + HIDDEN_SIZE;
        return (int) Math.floor(((pageSize - 8) * 8f) / (recordSize * 8f + 1));
    }

    @Override
    public List<Integer> getEmptySlots() {
        List<Integer> ans = new ArrayList<>();
        for (int i = 0; i < getMaxNumEntries(); i++) {
            if (!isSlotUsed(i, header)) {
                ans.add(i);
            }
        }
        return ans;
    }

    /**
     * å‘é¡µé¢ä¸­æŒ‡å®šæ’æ§½ä½æ’å…¥è®°å½•ï¼Œå¹¶é‡æ–°è®¾ç½®è®°å½•çš„ ID
     * @param i æŒ‡å®šæ’æ§½
     * @param record è®°å½•
     * @throws DbException æ’å…¥ä½ç½®éžç©º
     */
    public void insertRecord(int i, Record record) throws DbException {
        if (i < 0 || i >= records.length) {
            throw new IndexOutOfBoundsException();
        }
        if (isSlotUsed(i, header)) {
            throw new DbException("æ’å…¥ä½ç½®éžç©º");
        }
        records[i] = record;
        record.setRecordId(new RecordId(pid, i));
        // markSlotUsed ä¸èƒ½åœ¨ records[i] = record ä¹‹å‰
        markSlotUsed(i, true, header);
    }


    /**
     * å‘é¡µé¢ä¸­æŒ‡å®šæ’æ§½ä½æ’å…¥è®°å½•ï¼Œå¹¶é‡æ–°è®¾ç½®è®°å½•çš„ ID
     * @param rid æŒ‡å®šæ’æ§½
     * @param record è®°å½•
     * @throws DbException æ’å…¥ä½ç½®éžç©º
     */
    public void insertRecord(RecordId rid, Record record) throws DbException {
        if (!rid.getPid().equals(pid)) {
            throw new DbException("æ¨¡å¼ä¸åŒ¹é…");
        }
        insertRecord(rid.getRecordNumber(), record);
    }

    /**
     * å°†è®°å½•ä»ŽæŒ‡å®šæ§½ä½åˆ é™¤ï¼Œæ­¤æ–¹æ³•ä¸ä¼šä¿®æ”¹è®°å½•æœ‰æ•ˆä½
     * @param recordId
     * @throws DbException
     */
    public void deleteRecord(RecordId recordId) throws DbException {
        int i = recordId.getRecordNumber();
        if (i < 0 || i >= records.length) {
            throw new IndexOutOfBoundsException();
        }
        if (!isSlotUsed(i, header) || !recordId.getPid().equals(pid)) {
            throw new DbException("å…ƒç»„ä¸å­˜åœ¨");
        }
        markSlotUsed(i, false, header);
        records[i] = null;
    }

    /**
     * è¯»å–æŒ‡å®šæ§½ä½çš„è®°å½•ï¼Œæ­¤æ–¹æ³•ä¸ä¼šæ£€æŸ¥è®°å½•æœ‰æ•ˆä½
     * @param recordId æ§½ä½
     * @return
     * @throws DbException å¦‚æžœè®°å½•ä¸å­˜åœ¨
     */
    public Record readRecord(RecordId recordId) throws DbException {
        int i = recordId.getRecordNumber();
        if (i < 0 || i >= records.length) {
            throw new IndexOutOfBoundsException();
        }
        if (!isSlotUsed(i, header)) {
            throw new DbException("å…ƒç»„ä¸å­˜åœ¨");
        }
        if (records[i].getRecordId() == null) {
            records[i].setRecordId(new RecordId(pid, i));
        }
        return records[i];
    }

    /**
     * æ›´æ–°æŒ‡å®šæ§½ä½çš„è®°å½•
     * @param recordId
     * @param newRecord
     * @throws DbException
     */
    public void updateRecord(RecordId recordId, Record newRecord) throws DbException {
        int i = recordId.getRecordNumber();
        if (i < 0 || i >= records.length) {
            throw new IndexOutOfBoundsException();
        }
        if (!isSlotUsed(i, header)) {
            throw new DbException("å…ƒç»„ä¸å­˜åœ¨");
        }
        this.records[i] = newRecord;
    }

    @Override
    protected HeapPage clone() throws CloneNotSupportedException {
        Page clone = (Page) super.clone();
        return new HeapPage(clone.serialized(), pid);
    }

    @Override
    public synchronized void setLsn(long lsn) {
        this.lsn = Math.max(this.lsn, lsn);
    }

    @Override
    public long getFirstDirtyLsn() {
        return firstDirtyLsn;
    }

    @Override
    public void markDirty(boolean dirty) {
        synchronized (Database.getBufferPool()) {
            if (!isDirty() && dirty) {
                this.firstDirtyLsn = getLsn();
            }
            super.markDirty(dirty);
        }
    }
}

