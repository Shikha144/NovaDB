package novadb.execution;

import novadb.exception.DbException;
import novadb.storage.Record;
import novadb.storage.TableDesc;
import lombok.Getter;

import java.util.NoSuchElementException;

/**
 * ä½¿ç”¨å¾ªçŽ¯åµŒå¥—æ³•çš„è¿žæŽ¥è¿ç®—ç¬¦
 *
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public class NormalJoin extends AbstractOpIterator {
    @Getter
    private final JoinPredicate joinPredicate;
    @Getter
    private final OpIterator child1;
    @Getter
    private final OpIterator child2;


    /**
     * current ç”¨ä»¥å®žçŽ°å¾ªçŽ¯åµŒå¥—æ³•ï¼Œä»–è¡¨ç¤ºå¤–å±‚å¾ªçŽ¯çš„èŠ‚ç‚¹
     */
    private Record current;


    /**
     * æž„é€ å‡½æ•°ã€‚æŽ¥å—ä¸¤ä¸ªå­©å­åŠ å…¥å’Œè°“è¯åŠ å…¥ä»–ä»¬
     *
     * @param p      ç”¨äºŽåŠ å…¥å­©å­çš„è°“è¯
     * @param child1 è¦åŠ å…¥çš„å·¦ï¼ˆå¤–ï¼‰å…³ç³»çš„è¿­ä»£å™¨
     * @param child2 åŠ å…¥å³ï¼ˆå†…ï¼‰å…³ç³»çš„è¿­ä»£å™¨
     */
    public NormalJoin(JoinPredicate p, OpIterator child1, OpIterator child2) {
        // some code goes here
        this.joinPredicate = p;
        this.child1 = child1;
        this.child2 = child2;
        TableDesc td = TableDesc.merge(child1.getTableDesc(), child2.getTableDesc());
    }

    public TableDesc getTableDesc() {
        // some code goes here
        return TableDesc.merge(child1.getTableDesc(), child2.getTableDesc());
    }

    public void openOpIterator() throws DbException, NoSuchElementException {
        child1.open();
        child2.open();
    }

    public void closeOpIterator() throws DbException {
        // some code goes here
        child1.close();
        child2.close();
        this.current = null;
    }

    public void rewind() throws DbException {
        child1.rewind();
        child2.rewind();
    }

    /**
     * è¿”å›žè¿žæŽ¥ç”Ÿæˆçš„ä¸‹ä¸€ä¸ªå…ƒç»„ï¼Œå¦‚æžœæ²¡æœ‰æ›´å¤šå…ƒç»„åˆ™è¿”å›ž nullã€‚ä»Žé€»è¾‘ä¸Šè®²ï¼Œè¿™æ˜¯ r1 äº¤å‰ r2 ä¸­æ»¡è¶³è¿žæŽ¥è°“è¯çš„ä¸‹ä¸€ä¸ªå…ƒç»„ã€‚æ­¤ç±»å®žçŽ°çš„æ˜¯åµŒå¥—å¾ªçŽ¯è¿žæŽ¥ã€‚
     * <p>
     * è¯·æ³¨æ„ï¼Œä»Ž Join çš„è¿™ä¸ªç‰¹å®šå®žçŽ°è¿”å›žçš„å…ƒç»„åªæ˜¯ä»Žå·¦å³å…³ç³»è¿žæŽ¥å…ƒç»„çš„ä¸²è”ã€‚å› æ­¤ï¼Œå¦‚æžœä½¿ç”¨ç›¸ç­‰è°“è¯ï¼Œç»“æžœä¸­å°†æœ‰ä¸¤ä¸ª join å±žæ€§å‰¯æœ¬ã€‚
     * ï¼ˆå¦‚æžœéœ€è¦ï¼Œå¯ä»¥ä½¿ç”¨é¢å¤–çš„æŠ•å½±è¿ç®—ç¬¦åˆ é™¤æ­¤ç±»é‡å¤åˆ—ã€‚ï¼‰
     * <p>
     * ä¾‹å¦‚ï¼Œå¦‚æžœä¸€ä¸ªå…ƒç»„æ˜¯ {1,2,3}ï¼Œå¦ä¸€ä¸ªå…ƒç»„æ˜¯ {1,5,6}ï¼Œæ ¹æ®ç¬¬ä¸€åˆ—çš„ç›¸ç­‰æ€§è¿žæŽ¥ï¼Œåˆ™è¿”å›ž {1,2,3,1,5,6 }.
     *
     * @return ä¸‹ä¸€ä¸ªåŒ¹é…çš„å…ƒç»„ã€‚
     * @see JoinPredicate#filter
     */
    protected Record fetchNext() throws DbException {
        // ç¬¬ä¸€æ¬¡è°ƒç”¨ï¼Œåˆå§‹åŒ–å¤–å±‚å¾ªçŽ¯å…ƒç´ 
        if (current == null && child1.hasNext()) {
            current = child1.next();
        }
        Record tuple = null;
        while (current != null && child2.hasNext() && tuple == null) {
            Record next = child2.next();
            if (joinPredicate.filter(current, next)) {
                tuple = mergeRecord(current, next);
            }
            // å†…å±‚å¾ªçŽ¯åˆ°å¤´ï¼Œå¤–å±‚å¾ªçŽ¯å…ƒç´  nextï¼Œå†…å±‚å¾ªçŽ¯é‡ç½®
            if (!child2.hasNext()) {
                current = child1.hasNext() ? child1.next() : null;
                child2.rewind();
            }
        }
        return tuple;
    }


    /**
     * é™æ€æ–¹æ³•ï¼Œç”¨äºŽå®žçŽ°é‡è¡¨çš„è¿žæŽ¥ï¼Œä»–å¯èƒ½ä¼šåŒ…å«ä¸€äº›é‡å¤å­—æ®µ
     *
     * @return è¿žæŽ¥åŽçš„æŠ•å½±
     */
    public static Record mergeRecord(Record t1, Record t2) {
        TableDesc td = TableDesc.merge(t1.getTableDesc(), t2.getTableDesc());
        Record tuple = new Record(td);
        for (int i = 0; i < td.numFields(); i++) {
            if (i < t1.getTableDesc().numFields()) {
                tuple.setField(i, t1.getField(i));
            } else {
                tuple.setField(i, t2.getField(i - t1.getTableDesc().numFields()));
            }
        }
        return tuple;
    }
}

