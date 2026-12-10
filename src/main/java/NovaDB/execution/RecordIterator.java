package novadb.execution;

import novadb.storage.Record;
import novadb.storage.TableDesc;

import java.util.Iterator;

/**
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public class RecordIterator implements OpIterator {
    Iterator<Record> it = null;
    TableDesc td = null;
    Iterable<Record> records = null;

    /**
     * ä»ŽæŒ‡å®šçš„ Iterable å’ŒæŒ‡å®šçš„æè¿°ç¬¦æž„é€ ä¸€ä¸ªè¿­ä»£å™¨ã€‚
     *
     * @param records
     *            è¦è¿­ä»£çš„å…ƒç»„é›†
     */
    public RecordIterator(TableDesc td, Iterable<Record> records) {
        this.td = td;
        this.records = records;
    }

    public void open() {
        it = records.iterator();
    }

    public boolean hasNext() {
        return it.hasNext();
    }

    public Record next() {
        return it.next();
    }

    public void rewind() {
        close();
        open();
    }

    public TableDesc getTableDesc() {
        return td;
    }

    public void close() {
        it = null;
    }
}

