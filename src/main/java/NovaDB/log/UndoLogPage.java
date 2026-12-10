package novadb.log;

import novadb.common.ByteArray;
import novadb.common.Database;
import novadb.common.DbSerializable;
import novadb.exception.DbException;
import novadb.storage.*;
import lombok.Getter;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

import static novadb.log.UndoLog.EXTRA_SIZE;
import static novadb.storage.Record.HIDDEN_SIZE;

/**
 * æ­¤ç±»ä¸Ž {@link HeapPage} å…·æœ‰ç±»ä¼¼çš„ç»“æž„
 *
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
public class UndoLogPage extends AbstractPage implements DataPage, DbSerializable {
    /**
     * å­˜å‚¨æ§½ä½ï¼Œè¡¨ç¤º undo log æ˜¯å¦å­˜åœ¨ï¼Œç”±äºŽä¸€å­—èŠ‚æœ‰å…«ä½ï¼Œå› æ­¤æœ€åŽä¸€å­—èŠ‚å¯èƒ½ä¼šæœ‰äº›ä½æ•°æœªä½¿ç”¨
     */
    byte[] header;
    /**
     * å­˜å‚¨é¡µä¸­çš„æ—¥å¿—
     */
    UndoLog[] logs;
    TableDesc td;
    @Getter
    private long lsn;

    private volatile long firstDirtyLsn;


    /**
     * ä»Žå­—èŠ‚æ•°ç»„ä¸­åˆå§‹åŒ–é¡µï¼Œè¿™ä¼šå°†è¯»æŒ‡é’ˆæŽ¨è¿› {@link BufferPool#getPageSize()} å­—èŠ‚
     *
     * @param byteAr åŒ…å«ä¸€é¡µæ•°æ®çš„å­—èŠ‚æ•°ç»„
     */
    public UndoLogPage(ByteArray byteAr, PageId pid) {
        this.pid = pid;
        this.td = Database.getCatalog().getTableDesc(new UndoLogId(pid, -1).getReallyTableName());
        this.lsn = byteAr.readLong();

        header = new byte[getHeaderSize()];
        for (int i = 0; i < header.length; i++)
            header[i] = byteAr.readByte();

        logs = new UndoLog[getMaxNumEntries()];
        try {
            // åˆ†é…å¹¶è¯»å–è¯¥é¡µçš„å®žé™…è®°å½•
            for (int i = 0; i < logs.length; i++)
                logs[i] = readNextLog(byteAr, i);
        } catch (NoSuchElementException | ParseException e) {
            e.printStackTrace();
        }
    }


    public static ByteArray createEmptyPageData() {
        return ByteArray.allocate(BufferPool.getPageSize());
    }

    private UndoLog readNextLog(ByteArray data, int i) throws ParseException {
        int logSize = td.getRecordSize() + HIDDEN_SIZE + EXTRA_SIZE;
        ByteArray byteAr = data.readByteArray(logSize);

        if (isSlotUsed(i, header)) {
            UndoLog log = new UndoLog(new UndoLogId(pid, i));
            log.deserialize(byteAr);
            return log;
        }
        return null;
    }


    @Override
    public synchronized ByteArray serialized() {
        int logSize = td.getRecordSize() + HIDDEN_SIZE + EXTRA_SIZE;
        ByteArray byteAr = ByteArray.allocate(BufferPool.getPageSize());
        byteAr.writeLong(lsn);

        for (byte b : this.header) {
            byteAr.writeByte(b);
        }
        for (int i = 0; i < logs.length; i++) {
            ByteArray array;
            if (!isSlotUsed(i, header)) {
                array = ByteArray.allocate(logSize);
            } else {
                array = logs[i].serialized();
//                Debug.log(array.length() + " <==> " + logSize);
            }
            byteAr.writeByteArray(array);

        }
        int zeroLen = BufferPool.getPageSize() - byteAr.getWritePos();
        int i = BufferPool.getPageSize() - 8 - header.length - logSize * logs.length;


        byteAr.writeByteArray(ByteArray.allocate(zeroLen));
        return byteAr;
    }

    private int getHeaderSize() {
        return (int) Math.ceil(getMaxNumEntries() / 8f);
    }

    @Override
    public int getMaxNumEntries() {
        int pageSize = BufferPool.getPageSize();
        int logSize = td.getRecordSize() + HIDDEN_SIZE + EXTRA_SIZE;
        return (int) Math.floor(((pageSize - 8) * 8f) / (logSize * 8f + 1));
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
     *
     * @param i   æŒ‡å®šæ’æ§½
     * @param log
     * @throws DbException æ’å…¥ä½ç½®éžç©º
     */
    public void insertUndoLog(int i, UndoLog log) throws DbException {
        if (i < 0 || i >= logs.length) {
            throw new IndexOutOfBoundsException();
        }
        if (isSlotUsed(i, header)) {
            throw new DbException("æ’å…¥ä½ç½®éžç©º");
        }
        logs[i] = log;
        log.setId(new UndoLogId(pid, i));
        markSlotUsed(i, true, header);
    }


    /**
     * å‘é¡µé¢ä¸­æŒ‡å®šæ’æ§½ä½æ’å…¥è®°å½•ï¼Œå¹¶é‡æ–°è®¾ç½®è®°å½•çš„ ID
     *
     * @param rid    æŒ‡å®šæ’æ§½
     * @param record è®°å½•
     * @throws DbException æ’å…¥ä½ç½®éžç©º
     */
    public void insertUndoLog(UndoLogId rid, UndoLog record) throws DbException {
        if (!rid.getPid().equals(pid)) {
            throw new DbException("æ¨¡å¼ä¸åŒ¹é…");
        }
        insertUndoLog(rid.getUndoLogNumber(), record);
    }

    /**
     * å°†è®°å½•ä»ŽæŒ‡å®šæ§½ä½åˆ é™¤
     *
     * @param recordId
     * @throws DbException
     */
    public void deleteUndoLog(UndoLogId recordId) throws DbException {
        int i = recordId.getUndoLogNumber();
        if (i < 0 || i >= logs.length) {
            throw new IndexOutOfBoundsException();
        }
        if (!isSlotUsed(i, header) || !recordId.getPid().equals(pid)) {
            throw new DbException("æ—¥å¿—ä¸å­˜åœ¨");
        }
        markSlotUsed(i, false, header);
        logs[i] = null;
    }

    /**
     * è¯»å–æŒ‡å®šæ§½ä½çš„è®°å½•ï¼Œæ­¤æ–¹æ³•ä¸ä¼šæ£€æŸ¥è®°å½•æœ‰æ•ˆä½
     *
     * @param recordId æ§½ä½
     * @return
     * @throws DbException å¦‚æžœè®°å½•ä¸å­˜åœ¨
     */
    public UndoLog readUndoLog(UndoLogId recordId) throws DbException {
        int i = recordId.getUndoLogNumber();
        if (i < 0 || i >= logs.length) {
            throw new IndexOutOfBoundsException();
        }
        if (!isSlotUsed(i, header)) {
            throw new DbException("æ—¥å¿—ä¸å­˜åœ¨");
        }
        return logs[i];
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

    /**
     * è¿”å›žæ­¤é¡µé¢ä¸Šæœ‰æ•ˆæ—¥å¿—çš„è¿­ä»£å™¨
     */
    public Iterator<UndoLog> iterator() {
        List<UndoLog> ret = new ArrayList<>();
        for (int i = 0; i < this.logs.length; i++) {
            if (isSlotUsed(i, header)) {
                ret.add(logs[i]);
            }
        }
        return ret.iterator();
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

