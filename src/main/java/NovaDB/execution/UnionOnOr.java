package novadb.execution;

import novadb.exception.DbException;
import novadb.storage.Field;
import novadb.storage.Record;
import novadb.storage.RecordId;
import novadb.storage.TableDesc;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Objects;
import java.util.Set;

/**
 * å¤„ç† OR æ—¶çš„è¿ç®—ç¬¦ï¼Œè´Ÿè´£å°† OR ä¸¤è¾¹çš„å­è¿ç®—ç¬¦ç»“åˆèµ·æ¥å¹¶è¿”å›žä¸€ä¸ªæ–°çš„è¿ç®—ç¬¦ã€‚
 * <P>æ­¤ç±»é€šè¿‡åˆ¤æ–­è®°å½• ID æ˜¯å¦ç›¸ç­‰æ¥åˆ¤æ–­ä¸¤ä¸ªè®°å½•æ˜¯å¦ç›¸ç­‰ï¼Œ<strong>å› æ­¤å­è¿ç®—ç¬¦å¿…é¡»è¦æ˜¯ç‰©ç†è®°å½•è€ŒéžæŠ•å½±è®°å½•</strong></P>
 * <P><strong>è¯·æ³¨æ„ï¼Œè¿žæŽ¥æ“ä½œè¡¨è¾¾å¼ä¸æ”¯æŒ ON ORï¼Œäº‹å®žä¸Šå¸‚é¢ä¸Šéƒ¨åˆ†æ•°æ®åº“ä¹Ÿæ˜¯å¦‚æ­¤ï¼Œåœ¨è¿žæŽ¥æ—¶ï¼Œå¦‚æžœéœ€è¦ ON ORï¼Œåˆ™éœ€è¦ä½¿ç”¨ UNION ALL å…³é”®å­—</strong></P>
 *
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public class UnionOnOr extends AbstractOpIterator {

    private final OpIterator child1;
    private final OpIterator child2;

    private final TableDesc tableDesc;

    /**
     * OR è¿ç®—ä¸¤è¾¹çš„è¿ç®—ç¬¦ï¼Œä¾‹å¦‚ <code>SELECT * FROM tb WHERE x = 3 OR x = 5</code>ï¼Œ
     * åˆ™ SELECT * FROM tb WHERE x = 3 ä½œä¸ºå­è¿ç®—ç¬¦ 1ï¼ŒSELECT * FROM tb WHERE x = 5 ä½œä¸ºå­è¿ç®—ç¬¦ 2ï¼Œ
     * æ­¤è¿ç®—ç¬¦ä¼šç»“åˆä»–ä»¬å¹¶è¿”å›žæ–°çš„è¿ç®—ç¬¦
     * <P><strong>è¯·æ³¨æ„ï¼Œå·¦å³è¿ç®—ç¬¦çš„æ¨¡å¼åº”è¯¥ä¸¥æ ¼ç›¸ç­‰</strong></P>
     *
     * @param child1 è¿ç®—ç¬¦
     * @param child2 è¿ç®—ç¬¦
     */
    public UnionOnOr(OpIterator child1, OpIterator child2) {
        this.child1 = child1;
        this.child2 = child2;
        this.tableDesc = child1.getTableDesc();
    }


    private Set<Node> set = new HashSet<>();
    private Iterator<Node> iterator;

    @Override
    protected void closeOpIterator() throws DbException {
        child1.close();
        child2.close();
        set = null;
        iterator = null;
    }

    @Override
    protected void openOpIterator() throws DbException {
        child1.open();
        child2.open();

        for (Record record : child1.getRecordAr()) {
            set.add(new Node(record));
        }
        for (Record record : child2.getRecordAr()) {
            set.add(new Node(record));
        }
        this.iterator = set.iterator();
    }

    @Override
    protected Record fetchNext() throws DbException {
        if (iterator.hasNext())
            return iterator.next().record;
        return null;
    }

    @Override
    public void rewind() throws DbException {
        this.iterator = set.iterator();
    }

    @Override
    public TableDesc getTableDesc() {
        return tableDesc;
    }

    /**
     * ä¸€ä¸ªå¸®åŠ©èŠ‚ç‚¹ï¼Œå…¶ hashCode å’Œ equals ç”±è®°å½• ID å®žçŽ°
     */
    static class Node {
        Record record;
        RecordId recordId;

        public Node(Record record) {
            this.record = record;
            this.recordId = record.getRecordId();
            if (recordId == null)
                throw new RuntimeException("éžç‰©ç†è®°å½•");
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Node node)) return false;

            return recordId.equals(node.recordId);
        }

        @Override
        public int hashCode() {
            return recordId.hashCode();
        }
    }
}

