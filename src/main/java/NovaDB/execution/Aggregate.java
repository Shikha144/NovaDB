package novadb.execution;

import novadb.exception.DbException;
import novadb.storage.TableDesc;
import novadb.storage.Type;
import novadb.storage.Record;
import lombok.Getter;

import java.util.List;
import java.util.NoSuchElementException;

import static novadb.execution.Aggregator.NO_GROUPING;

/**
 * @Author happysnaker
 * @Date 2022/11/24
 * @Email happysnaker@foxmail.com
 */
public class Aggregate extends AbstractOpIterator {
    @Getter
    private final OpIterator child;
    @Getter
    private final int groupByField;
    @Getter
    private final List<AggregatorNode> nodes;
    private final Aggregator aggregator;
    private OpIterator aggregatorIterator;


    /**
     * æž„å»ºä¸€ä¸ªèšåˆè¿ç®—ç¬¦
     * @param child å­è¿ç®—ç¬¦
     * @param gField å¾…åˆ†ç»„å­—æ®µï¼Œå¯ä»¥æ˜¯ {@link Aggregator#NO_GROUPING}
     * @param nodes å¾…èšåˆå­—æ®µï¼Œèšåˆå­—æ®µçš„ä¸‹æ ‡å¿…é¡»ä¸Ž child è¾“å‡ºçš„ TableDesc ä¸€è‡´
     */
    public Aggregate(OpIterator child, int gField, List<AggregatorNode> nodes) {
        this.child = child;
        this.nodes = nodes;
        this.groupByField = gField;
        this.aggregator = new Aggregator(child.getTableDesc(), groupByField, nodes);
    }


    /**
     * @return å¦‚æžœæ­¤èšåˆä¼´éšæœ‰åˆ†ç»„ä¾æ®ï¼Œåˆ™è¿”å›ž <b>OUTPUT<b> è®°å½•ä¸­åˆ†ç»„ä¾æ®å­—æ®µçš„åç§°ã€‚å¦‚æžœä¸æ˜¯ï¼Œè¿”å›žnull
     */
    public String groupFieldName() {
        return groupByField == -1 ? null : child.getTableDesc().getFieldName(groupByField);
    }


    public void openOpIterator() throws NoSuchElementException, DbException {
        // some code goes here
        this.child.open();
        while (this.child.hasNext()) {
            aggregator.mergeRecordIntoGroup(this.child.next());
        }
        this.aggregatorIterator = aggregator.iterator();
        this.aggregatorIterator.open();
    }


    protected Record fetchNext() throws DbException {
        return this.aggregatorIterator.hasNext() ? this.aggregatorIterator.next() : null;
    }

    public void rewind() throws DbException {
        this.aggregatorIterator.rewind();
    }


    public TableDesc getTableDesc() {
        return aggregator.getTableDesc();
    }

    public void closeOpIterator() throws DbException {
        this.aggregatorIterator.close();
    }
}

