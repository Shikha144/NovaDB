package novadb.execution;

import novadb.exception.DbException;
import novadb.storage.Field;
import novadb.storage.Record;
import novadb.storage.TableDesc;
import lombok.Getter;

import java.util.*;

/**
 * ä½¿ç”¨å“ˆå¸Œè¿žæŽ¥æ³•åœ¨ç­‰å€¼æ¡ä»¶ä¸‹çš„è¿žæŽ¥
 *
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public class HashEqualJoin extends AbstractOpIterator {
    @Getter
    private final JoinPredicate joinPredicate;
    @Getter
    private final OpIterator child1;
    @Getter
    private final OpIterator child2;
    private final TableDesc comboTD;
    private Record record = null;

    public HashEqualJoin(JoinPredicate p, OpIterator child1, OpIterator child2) {
        this.joinPredicate = p;
        this.child1 = child1;
        this.child2 = child2;
        comboTD = TableDesc.merge(child1.getTableDesc(), child2.getTableDesc());
    }


    public TableDesc getTableDesc() {
        return comboTD;
    }


    final Map<Field, List<Record>> map = new HashMap<>();


    private void initMap() throws DbException {
        while (child1.hasNext()) {
            var next = child1.next();
            Field field = next.getField(joinPredicate.getField1());
            map.putIfAbsent(field, new ArrayList<>());
            map.get(field).add(next);
        }
    }

    public void openOpIterator() throws DbException, NoSuchElementException {
        child1.open();
        child2.open();
        initMap();
    }

    public void closeOpIterator() throws DbException {
        child2.close();
        child1.close();
        this.record = null;
        this.matchListIt = null;
        this.map.clear();
    }

    public void rewind() throws DbException {
        child1.rewind();
        child2.rewind();
    }

    Iterator<Record> matchListIt = null;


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
        // map ä¸­è¿˜å­˜åœ¨å…ƒç´ ä¸Ž record åŒ¹é…
        if (matchListIt != null && matchListIt.hasNext()) {
            return NormalJoin.mergeRecord(matchListIt.next(), record);
        }
        // child2 çš„ record åŒ¹é…å®Œäº†ï¼Œç»§ç»­åŒ¹é… child2 çš„ä¸‹ä¸€ä¸ªå…ƒç´ 
        while (child2.hasNext()) {
            record = child2.next();
            List<Record> match = map.get(record.getField(joinPredicate.getField2()));
            // æ²¡æœ‰åŒ¹é…çš„ï¼Œè·³è¿‡è¿™ä¸ª
            if (match == null) {
                continue;
            }
            matchListIt = match.iterator();
            return NormalJoin.mergeRecord(matchListIt.next(), record);
        }
        return null;
    }
}

