package novadb.execution;

import novadb.exception.DbException;
import novadb.storage.Record;

import java.util.NoSuchElementException;

/**
 * ä¸€ä¸ªä¾¿æ·çš„æŠ½è±¡ç±»
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public abstract class AbstractOpIterator implements OpIterator {
    private Record next = null;
    private boolean open = false;

    public boolean hasNext() throws DbException {
        if (!this.open)
            throw new IllegalStateException("Operator not yet open");

        if (next == null)
            next = fetchNext();
        return next != null;
    }

    public Record next() throws DbException,
            NoSuchElementException {
        if (next == null) {
            next = fetchNext();
            if (next == null)
                throw new NoSuchElementException();
        }

        next.setTableDesc(getTableDesc());

        Record result = next;
        next = null;
        return result;
    }



    /**
     * æ‰“å¼€è¿­ä»£å™¨ï¼Œå­ç±»éœ€è¦å®žçŽ°çš„æ–¹æ³•ï¼Œæ­¤æ–¹æ³•åº”è¯¥å‘ç”Ÿåœ¨ä»»ä½•å¯¹è¿­ä»£å™¨çš„æ“ä½œä¹‹å‰
     */
    protected abstract void openOpIterator()  throws DbException;
    /**
     * å…³é—­è¿­ä»£å™¨ï¼Œå­ç±»éœ€è¦å®žçŽ°çš„æ–¹æ³•ï¼Œå½“è°ƒç”¨æ­¤æ–¹æ³•åŽï¼Œä»»ä½•è¿­ä»£å™¨æ“ä½œéƒ½å°†æŠ›å‡ºå¼‚å¸¸
     */
    protected abstract void closeOpIterator()  throws DbException;
    /**
     * è¿”å›žè¿­ä»£å™¨ä¸­çš„ä¸‹ä¸€ä¸ª Recordï¼Œå¦‚æžœè¿­ä»£å®Œæˆåˆ™è¿”å›ž nullã€‚è¿ç®—ç¬¦ä½¿ç”¨æ­¤æ–¹æ³•æ¥å®žçŽ° <code>next<code> å’Œ <code>hasNext<code>ã€‚
     *
     * @return è¿­ä»£å™¨ä¸­çš„ä¸‹ä¸€ä¸ª Recordï¼Œå¦‚æžœè¿­ä»£å®Œæˆåˆ™ä¸º nullã€‚
     */
    protected abstract Record fetchNext() throws DbException;

    /**
     * å­ç±»åº”è¯¥å®žçŽ° {@link #closeOpIterator()} æ–¹æ³•è€Œä¸æ˜¯è¦†ç›–æ­¤æ–¹æ³•
     */
    public void close() throws DbException {
        if (!this.open) {
            return;
        }
        next = null;
        this.open = false;
        this.closeOpIterator();
    }

    /**
     * å­ç±»åº”è¯¥å®žçŽ° {@link #openOpIterator()} æ–¹æ³•è€Œä¸æ˜¯è¦†ç›–æ­¤æ–¹æ³•
     */
    public void open() throws DbException {
        if (this.open) {
            return;
        }
        this.open = true;
        this.openOpIterator();
    }
}

