package novadb.execution;

import novadb.exception.DbException;
import novadb.storage.Field;
import novadb.storage.TableDesc;
import novadb.storage.Record;
import lombok.Getter;

import java.util.*;

/**
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public class OrderBy extends AbstractOpIterator {

    @Getter
    private OpIterator child;

    @Getter
    private final int orderByField;
    @Getter
    private final String orderByFieldName;

    @Getter
    private final boolean asc;
    private final TableDesc td;
    private List<Record> childRecords;
    private Iterator<Record> it;

    /**
     * åœ¨è¿­ä»£å™¨çš„å…ƒç»„ä¸Šåˆ›å»ºä¸€ä¸ªæ–°çš„ OrderBy èŠ‚ç‚¹ã€‚
     *
     * @param orderbyField åº”ç”¨æŽ’åºçš„å­—æ®µã€‚
     * @param asc          å¦‚æžœæŽ’åºé¡ºåºä¸ºå‡åºï¼Œåˆ™ä¸ºçœŸã€‚
     * @param child        è¦æŽ’åºçš„å…ƒç»„ã€‚
     */
    public OrderBy(int orderbyField, boolean asc, OpIterator child) {
        this.child = child;
        td = child.getTableDesc();
        this.orderByField = orderbyField;
        this.orderByFieldName = td.getFieldName(orderbyField);
        this.asc = asc;
    }


    public TableDesc getTableDesc() {
        return td;
    }

    public void openOpIterator() throws DbException, NoSuchElementException {
        this.child.open();
        this.childRecords = new ArrayList<>(Arrays.stream(child.getRecordAr()).toList());
        this.childRecords.sort(new RecordComparator(orderByField, asc));
        this.it = childRecords.iterator();
    }

    public void closeOpIterator() {
        it = null;
    }

    public void rewind() {
        it = childRecords.iterator();
    }

    /**
     * Operator.fetchNext å®žçŽ°ã€‚æŒ‰é¡ºåºä»Žå­è¿ç®—ç¬¦è¿”å›žå…ƒç»„
     *
     * @return é¡ºåºä¸­çš„ä¸‹ä¸€ä¸ªå…ƒç»„ï¼Œå¦‚æžœæ²¡æœ‰æ›´å¤šå…ƒç»„åˆ™ä¸º null
     */
    protected Record fetchNext() throws NoSuchElementException {
        if (it != null && it.hasNext()) {
            return it.next();
        } else
            return null;
    }


    record RecordComparator(int field, boolean asc) implements Comparator<Record> {

        public int compare(Record o1, Record o2) {
            Field t1 = (o1).getField(field);
            Field t2 = (o2).getField(field);
            if (t1.compare(Predicate.Op.EQUALS, t2))
                return 0;
            if (t1.compare(Predicate.Op.GREATER_THAN, t2))
                return asc ? 1 : -1;
            else
                return asc ? -1 : 1;
        }

    }
}
