package novadb.execution;

import novadb.exception.DbException;
import novadb.storage.Record;
import novadb.storage.TableDesc;
import lombok.Getter;

import java.util.NoSuchElementException;

/**
 * {@link Filter} æŒæœ‰ä¸€ä¸ª {@link Predicate}ï¼ŒæŽ¥å—ä¸€ä¸ªå­è¿ç®—ç¬¦è¾“å…¥ï¼Œåœ¨è¿­ä»£å™¨å·¥ä½œåŽï¼Œ{@link Filter}
 * å¯¹å­è¿ç®—ç¬¦çš„è¡Œè®°å½•è¿›è¡Œè¿‡è¿‡æ»¤ï¼Œè¾“å‡ºè¿‡æ»¤åŽçš„è¿­ä»£æµï¼Œæ­¤ç±»è¾“å‡ºçš„å…ƒç»„æŒ‡å‘è¾“å…¥çš„å…ƒç»„
 *
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public class Filter extends AbstractOpIterator {

    @Getter private final Predicate predicate;
    @Getter private final OpIterator child;


    /**
     * æž„é€ å‡½æ•°æŽ¥å—ä¸€ä¸ªè¦åº”ç”¨çš„è°“è¯å’Œä¸€ä¸ªå­è¿ç®—ç¬¦æ¥è¯»å– novadb.storage.Records ä»¥è¿›è¡Œè¿‡æ»¤ã€‚
     *
     * @param p     è¿‡æ»¤ novadb.storage.Records çš„è°“è¯
     * @param child å­è¿ç®—ç¬¦
     */
    public Filter(Predicate p, OpIterator child) {
        this.predicate = p;
        this.child = child;
    }


    public TableDesc getTableDesc() {
        return child.getTableDesc();
    }

    public void openOpIterator() throws DbException, NoSuchElementException {
        child.open();
    }

    public void closeOpIterator() throws DbException {
        child.close();
    }

    public void rewind() throws DbException {
        // some code goes here
        child.rewind();
    }

    /**
     * AbstractDbIterator.readNext å®žçŽ°ã€‚ä»Žå­è¿ç®—ç¬¦è¿­ä»£è®°å½•ï¼Œ
     * å°†è°“è¯åº”ç”¨äºŽå®ƒä»¬å¹¶è¿”å›žé‚£äº›é€šè¿‡è°“è¯çš„è®°å½•ï¼ˆå³ Predicate.filter() è¿”å›ž true çš„è®°å½•ã€‚ï¼‰
     *
     * @return The next Record that passes the filter, or null if there are no
     * more Records
     * @see Predicate#filter
     */
    protected Record fetchNext() throws NoSuchElementException,
            DbException {
        // some code goes here
        while (child.hasNext()) {
            Record next = child.next();
            if (predicate.filter(next)) {
                return next;
            }
        }
        return null;
    }
}

