package novadb.log;

import novadb.common.ByteArray;
import novadb.common.Database;
import novadb.exception.DbException;
import novadb.storage.AbstractPage;
import novadb.storage.BufferPool;
import novadb.storage.PageId;
import novadb.storage.PageManager;
import novadb.transaction.TransactionId;
import lombok.Getter;
import lombok.Setter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * {@link UndoLogPage} ä¸­é¡µå·ä¸º 0 çš„é¡µä¸ºè¶…çº§é¡µï¼Œé€šè¿‡è¶…çº§é¡µå¯ä»¥å¿«é€ŸèŽ·å–äº‹åŠ¡æ˜¯å¦åœ¨æ­¤ç±»é¡µé¢ä¸Šå«æœ‰ undo log
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
public class UndoLogSuperPage extends AbstractPage {

    private final byte[] header = new byte[BufferPool.getPageSize()];

    private final PageManager pm;

    public UndoLogSuperPage(ByteArray byteAr, PageId pid) {
        for (int i = 0; i < header.length; i++) {
            header[i] = byteAr.readByte();
        }
        this.pid = pid;
        this.pm = Database.getCatalog().getPageManager(pid.getTableName());
    }

    @Override
    public ByteArray serialized() {
        ByteArray byteAr = ByteArray.allocate(BufferPool.getPageSize());
        for (byte b : header) {
            byteAr.writeByte(b);
        }
        return byteAr;
    }

    public synchronized boolean transactionOn(TransactionId tid) {
        int xid = (int) tid.getXid();
        if (xid < 0)
            throw new IllegalArgumentException("äº‹åŠ¡ ID å°äºŽ 0");
        if (xid < header.length) {
            return isSlotUsed(xid, header);
        } else {
            return true;
        }
    }

    /**
     * æ ‡è®°äº‹åŠ¡åœ¨æ­¤è¡¨é¡µé¢ä¸Šå«æœ‰ undo log
     */
    public synchronized void markTransactionOn(TransactionId tid, boolean on) {
        int xid = (int) tid.getXid();
        if (xid < 0)
            throw new IllegalArgumentException("äº‹åŠ¡ ID å°äºŽ 0");
        if (xid < header.length) {
            boolean prev = isSlotUsed(xid, header);
            markSlotUsed(xid, on, header);
            if (on && !prev) {
                try {
                    pm.writePage(this);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
            if (!on && prev) {
                try {
                    pm.writePage(this);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }

    /**
     * è¿”å›žäº‹åŠ¡åœ¨æ­¤è¡¨ä¸ŠæŒæœ‰çš„ Undo Log
     * @param tid äº‹åŠ¡
     * @return æŒ‰ç…§ {@link UndoLog#getUndoLogNo()} æŽ’åºè¿”å›žï¼Œå¦‚æžœæ²¡æœ‰ï¼Œä¼šè¿”å›žç©ºåˆ—è¡¨
     */
    public List<UndoLog> getTransactionUndoLog(TransactionId tid) throws IOException, DbException {
        int xid = (int) tid.getXid();
        if (xid < 0)
            throw new IllegalArgumentException("äº‹åŠ¡ ID å°äºŽ 0");
        if (xid < header.length && !isSlotUsed(xid, header))
            return new ArrayList<>();

        ArrayList<UndoLog> logs = new ArrayList<>();
        UndoLogPageManager pm = (UndoLogPageManager) Database.getCatalog().getPageManager(pid.getTableName());

        Iterator<UndoLogPage> iterator = pm.iterator(tid);
        while (iterator.hasNext()) {
            var it = iterator.next().iterator();
            while (it.hasNext()) {
                UndoLog next = it.next();
                if (next.getTid().equals(tid)) {
                    logs.add(next);
                }
            }
        }
        logs.sort(Comparator.comparingInt(UndoLog::getUndoLogNo));
        return logs;
    }

    @Override
    public int getMaxNumEntries() {
        throw new RuntimeException("ä¸æ”¯æŒçš„æ“ä½œ");
    }

    @Override
    public List<Integer> getEmptySlots() {
        throw new RuntimeException("ä¸æ”¯æŒçš„æ“ä½œ");
    }
}

