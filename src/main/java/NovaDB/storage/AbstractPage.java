package novadb.storage;

import novadb.common.Database;
import novadb.transaction.TransactionId;
import lombok.Getter;
import lombok.Setter;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * æŠ½è±¡é¡µï¼Œå®žçŽ°ä¸€äº›å¯å¤ç”¨çš„æ–¹æ³•
 *
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
public abstract class AbstractPage implements Page {
    @Setter
    @Getter
    protected PageId pid;
    protected volatile boolean dirty;


    /**
     * è¿™æ˜¯ä¸€ä¸ªç‰¹æ®Šçš„æ ‡è¯†ï¼Œå®ƒæ ‡è¯†å†™é”ç›®å‰æ­£åœ¨è¢«è¯»è€…å æœ‰
     */
    private final TransactionId READER_HOLD_WRITER_LOCK = new TransactionId(-2048);
    /**
     * é¡µé¢ä¸Šçš„è¯»è€…é›†åˆï¼Œè¿™æ˜¯å¹¶å‘å®‰å…¨çš„å®¹å™¨<br>
     * <P><strong>åŒæ—¶ï¼Œæ­¤ final å¯¹è±¡å°†ä½œä¸ºåŒæ­¥é”å’Œæ¡ä»¶å˜é‡ä½¿ç”¨ï¼Œåœ¨è¯¥å¯¹è±¡ä¸Šäº†ï¼Œå¯èƒ½å­˜åœ¨æœªèŽ·å–é”è€Œä¼‘çœ çš„å¯¹è±¡</strong></P>
     */
    @Getter // for debug
    private final Set<TransactionId> readers = ConcurrentHashMap.newKeySet();
    /**
     * é¡µé¢ä¸Šçš„å†™è€…ï¼Œåªå…è®¸ä¸€ä¸ªäº‹åŠ¡é”å®š
     */
    private volatile TransactionId writer;

    @Override
    public boolean hasReadLock(TransactionId tid) {
        return readers.contains(tid);
    }


    @Override
    public boolean hasWriteLock(TransactionId tid) {
        try {
            return this.writer != null && this.writer.equals(tid);
        } catch (NullPointerException e) {
            // åˆ«çš„çº¿ç¨‹å¯èƒ½å¹¶å‘çš„é‡Šæ”¾äº†å†™é”ï¼Œå¯¼è‡´ writer == null
            return false;
        }
    }


    @Override
    public boolean tryReadLock(TransactionId tid, long timeoutMillis) {
        // é‡å…¥
        if (this.readers.contains(tid)) {
            return true;
        }

        long startTime = System.currentTimeMillis();

        synchronized (readers) {
            // æŒæœ‰è¯»é”ï¼Œæˆ–è€…äº‹åŠ¡å·²ç»æŒæœ‰å†™é”äº†ï¼Œéƒ½æ˜¯å¯é‡å…¥çš„æƒ…å†µ
            if (hasReadLock(tid) || hasWriteLock(tid)) {
                readers.add(tid);
                // æ³¨æ„ã€‚é‡å…¥çš„æƒ…å†µä¸å…è®¸ä¿®æ”¹ writer
                return true;
            }

            // æœ‰å†™è€…ï¼Œå¿…é¡»è¦èŽ·å–å†™é”
            if (writer != null && writer != READER_HOLD_WRITER_LOCK) {
                // ä¼‘çœ ç­‰å¾…å†™é”å”¤é†’è‡ªèº«
                // ä¸Ž READER_HOLE_WRITER_LOCK æ¯”è¾ƒè¦ç”¨ == æ¯”è¾ƒå¯¹è±¡æ˜¯å¦æ˜¯åŒä¸€ä¸ª
                while (writer != null && writer != READER_HOLD_WRITER_LOCK) {
                    if (timeoutMillis > 0 && System.currentTimeMillis() - startTime >= timeoutMillis - 10) {
                        return false;
                    }
                    try {
                        if (timeoutMillis > 0) {
                            readers.wait(startTime - System.currentTimeMillis() + timeoutMillis);
                        } else {
                            readers.wait();
                        }
                    } catch (InterruptedException e) {
                        throw new RuntimeException(e);
                    } catch (IllegalArgumentException e) {
                        return false;
                    }
                }
            }
            this.writer = READER_HOLD_WRITER_LOCK;
            readers.add(tid);
        }
        return true;
    }

    @Override
    public boolean tryWriteLock(TransactionId tid, long timeoutMillis) {
        if (hasWriteLock(tid)) {
            return true;
        }
        long startTime = System.currentTimeMillis();

        synchronized (readers) {
            // åŒé‡åˆ¤æ–­
            while (this.writer != null) {
                if (timeoutMillis > 0 && System.currentTimeMillis() - startTime >= timeoutMillis - 10) {
                    return false;
                }
                // å¦‚æžœå†™é”å æœ‰ï¼Œåˆ™ä¼‘çœ ç­‰å¾…å”¤é†’
                try {
                    if (timeoutMillis > 0) {
                        readers.wait(startTime - System.currentTimeMillis() + timeoutMillis);
                    } else {
                        readers.wait();
                    }
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            this.writer = tid;
        }
        return true;
    }

    /**
     * ä»¥è¯»è€…æ¨¡å¼é‡Šæ”¾é¡µé¢
     *
     * @throws IllegalMonitorStateException å¦‚æžœäº‹åŠ¡æ²¡æœ‰æŒæœ‰é”
     */
    public void readUnLock(TransactionId tid) {
        if (!hasReadLock(tid)) {
            throw new IllegalMonitorStateException();
        }

        synchronized (readers) {
            readers.remove(tid);
            if (readers.isEmpty()) {
                this.writer = null;
                readers.notifyAll();
            }
        }
    }

    /**
     * ä»¥å†™è€…æ¨¡å¼é‡Šæ”¾é¡µé¢
     *
     * @throws IllegalMonitorStateException å¦‚æžœäº‹åŠ¡æ²¡æœ‰æŒæœ‰é”
     */
    public void writeUnLock(TransactionId tid) {
        if (!hasWriteLock(tid)) {
            throw new IllegalMonitorStateException();
        }
        synchronized (readers) {
            this.writer = null;
            readers.notifyAll();
        }
    }

    @Override
    public void readLock(TransactionId tid) {
        tryReadLock(tid, 0);
    }

    @Override
    public void writeLock(TransactionId tid) {
        tryWriteLock(tid, 0);
    }

    @Override
    public PageId getPageId() {
        return pid;
    }

    @Override
    public void markDirty(boolean dirty) {
        synchronized (Database.getBufferPool()) {
            this.dirty = dirty;
        }
    }

    @Override
    public boolean isDirty() {
        return dirty;
    }

    /**
     * ä¸€ä¸ªé¡µé¢æ€»æ˜¯ä»¥ pid å”¯ä¸€æ ‡è¯†
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AbstractPage that)) return false;

        return pid.equals(that.pid);
    }

    @Override
    public int hashCode() {
        return pid.hashCode();
    }

    @Override
    public String toString() {
        return "AbstractPage{" +
                "pid=" + pid +
                '}';
    }

    /**
     * ä¸ºå­ç±»æä¾›çš„å—ä¿æŠ¤çš„å¸®åŠ©æ–¹æ³•ï¼Œæ ‡è¯†ç¬¬ i ä¸ªé¡µé¢æ˜¯å¦è¢«ä½¿ç”¨
     * @param i pageNo
     * @param header æ’æ§½
     * @return è¿”å›žæ˜¯å¦è¢«ä½¿ç”¨
     */
    protected boolean isSlotUsed(int i, byte[] header) {
        return ((header[i / 8] >> (i % 8)) & 1) == 1;
    }

    /**
     * ä¸ºå­ç±»æä¾›çš„å—ä¿æŠ¤çš„å¸®åŠ©æ–¹æ³•ï¼Œæ ‡è®°æ’æ§½ï¼Œç”±äºŽä¸€å­—èŠ‚æ ‡è¯†å…«ä¸ªæ’æ§½ï¼Œå¯èƒ½å­˜åœ¨å¹¶å‘ç«žäº‰å…³ç³»ï¼Œæ­¤æ–¹æ³•æ˜¯çº¿ç¨‹å®‰å…¨çš„
     * @param header æ’æ§½
     * @param i æ’æ§½ä½
     * @param val val
     */
    protected synchronized void markSlotUsed(int i, boolean val, byte[] header) {
        int mask = 1 << (i % 8);
        if (val) {
            header[i / 8] |= mask;
        } else {
            header[i / 8] &= (~mask);
        }
    }
}

