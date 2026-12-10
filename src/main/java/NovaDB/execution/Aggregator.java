package novadb.execution;

import novadb.storage.*;
import novadb.storage.Record;
import lombok.Getter;
import novadb.execution.AggregatorNode.*;

import java.util.*;

/**
 * èšåˆå™¨
 *
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public class Aggregator {
    /**
     * è¡¨ç¤ºæ²¡æœ‰åˆ†ç»„
     */
    public static int NO_GROUPING = -1;
    @Getter
    private final TableDesc tableDesc;
    @Getter
    private final int groupByField;
    @Getter
    private final List<AggregatorNode> nodes;


    /**
     * åˆ›å»ºä¸€ä¸ªæ•°å­—ç±»åž‹çš„èšåˆå™¨ï¼Œèšåˆå™¨æ”¯æŒå¤šä¸ªèšåˆå¯¹è±¡ï¼Œä½†æœ€å¤šæ”¯æŒä¸€ç§åˆ†ç»„å¯¹è±¡
     * <p>
     * ä¾‹å¦‚ <code>SELECT country, SUM(x), AVG(x), MIN(y) FROM xxx</code>ï¼Œåœ¨è¿™ä¸ªä¾‹å­ä¸­ï¼Œ
     * country æ˜¯åˆ†ç»„å­—æ®µï¼ŒSUM(x), AVG(x), MIN(y) æ˜¯èšåˆåˆ—è¡¨ï¼Œå‚æ•° nodes é¡ºåºä¸¥æ ¼ç¬¦åˆ select åˆ—è¡¨ä¸­ç»™å‡ºçš„èšåˆé¡ºåº
     * </P>
     * <P>è¯·æ³¨æ„ï¼Œ<strong>String åˆ—ä¸Šåªèƒ½å­˜åœ¨ COUNT èšåˆè¿ç®—ç¬¦ï¼Œå¦åˆ™ï¼Œæ­¤è¿ç®—ç¬¦å¯èƒ½æ— æ³•æ­£å¸¸å·¥ä½œ</strong></P>
     * @param tableDesc    åœ¨å“ªç§è¡¨ä¸Šè¿›è¡Œåˆ†ç»„èšåˆ
     * @param groupByField åˆ†ç»„çš„å­—æ®µï¼Œå¯èƒ½ä¸éœ€è¦åˆ†ç»„ï¼Œåˆ™æ­¤å­—æ®µä¸º {@link #NO_GROUPING}
     * @param nodes        å¾…èšåˆçš„å¯¹è±¡ï¼Œç”± {@link #iterator()} è¿”å›žçš„ç»“æžœä¸­çš„åˆ—é¡ºåºå¿…é¡»è¦ä¸Žæ­¤å‚æ•°ä¸€è‡´ï¼ŒHelloDb ä¿è¯ nodes éžç©º
     */
    public Aggregator(TableDesc tableDesc, int groupByField, List<AggregatorNode> nodes) {
        this.groupByField = groupByField;
        this.nodes = nodes;
        this.tableDesc = getAggregateTableDesc(tableDesc, groupByField, nodes);

        for (AggregatorNode node : nodes) {
            if (node.op != AggregatorNode.Op.COUNT && tableDesc.getFieldType(node.aggregateField) == Type.STRING_TYPE) {
                throw new IllegalArgumentException("STRING ç±»åž‹ä¸å…è®¸ç›¸åº”åˆ†ç»„è¿ç®—ç¬¦ " + node.op);
            }
        }
    }

    /**
     * åˆ›å»ºä¸€ä¸ªæŠ•å½±æ¨¡å¼ï¼Œç¬¬ä¸€åˆ—ä¸ºåˆ†ç»„å­—æ®µï¼ˆå¦‚æžœæœ‰çš„è¯ï¼‰ï¼Œå‰©ä¸‹çš„åˆ—æ˜¯èšåˆå­—æ®µï¼Œé¡ºåºä¸Žå‚æ•° nodes ä¸€è‡´
     */
    public TableDesc getAggregateTableDesc(TableDesc tableDesc, int groupByField, List<AggregatorNode> nodes) {
        return getTableDesc(tableDesc, groupByField, nodes, groupByField == NO_GROUPING);
    }

    static TableDesc getTableDesc(TableDesc tableDesc, int groupByField, List<AggregatorNode> nodes, boolean noGrouping) {
        int n = noGrouping ? nodes.size() : nodes.size() + 1;
        String[] fieldNameAr = new String[n];
        Type[] typeAr = new Type[n];
        int i = 0;
        if (groupByField != -1) {
            fieldNameAr[i] = tableDesc.getFieldName(groupByField);
            typeAr[i] = tableDesc.getFieldType(groupByField);
            i++;
        }
        for (AggregatorNode node : nodes) {
            fieldNameAr[i] = node.toString(tableDesc);
            typeAr[i] = node.getType(tableDesc);
            i++;
        }
        return new TableDesc(fieldNameAr, typeAr);
    }


    /**
     * key æ˜¯å¾…èšåˆçš„å¯¹è±¡ï¼Œval æ˜¯ä¸€å±‚åµŒå¥—çš„ mapï¼Œæ­¤åµŒå¥— map çš„ key ä¸ºåˆ†ç»„çš„å€¼ï¼Œval ä¸ºèšåˆçš„ç»“æžœ
     */
    private final Map<AggregatorNode, Map<Field, Double>> resultMap = new HashMap<>();
    /**
     * æ­¤å±žæ€§ä»…ç”¨äºŽè®¡ç®— AVG æ—¶ç»Ÿè®¡å…ƒç»„æ•°é‡
     */
    private final Map<AggregatorNode, Map<Field, Integer>> countMap = new HashMap<>();


    /**
     * å°†æ–°è®°å½•åˆå¹¶åˆ°èšåˆä¸­ä»¥èŽ·å¾—ä¸åŒçš„ç»„å€¼ï¼›å¦‚æžœå°šæœªé‡åˆ°ç»„å€¼ï¼Œåˆ™åˆ›å»ºä¸€ä¸ªæ–°çš„ç»„èšåˆç»“æžœã€‚
     *
     * @param record åŒ…å«èšåˆå­—æ®µå’Œåˆ†ç»„å­—æ®µçš„è®°å½•
     */
    public void mergeRecordIntoGroup(Record record) {
        // HashMap çš„ Key å…è®¸ä¸ºç©ºï¼Œä½† ConcurrentHashMap ä¸å…è®¸
        Field groupByField = this.groupByField == NO_GROUPING ? null : record.getField(this.groupByField);
        for (AggregatorNode node : nodes) {
            resultMap.putIfAbsent(node, new HashMap<>());
            countMap.putIfAbsent(node, new HashMap<>());
            Map<Field, Double> rMap = resultMap.get(node);
            Map<Field, Integer> cMap = countMap.get(node);

            Field aggregatorField = record.getField(node.getAggregateField());
            switch (node.op) {
                case MIN -> {
                    rMap.putIfAbsent(groupByField, toDouble(aggregatorField.getObject()));
                    rMap.put(groupByField, Math.min(rMap.get(groupByField), toDouble(aggregatorField.getObject())));
                }
                case MAX -> {
                    rMap.putIfAbsent(groupByField, toDouble(aggregatorField.getObject()));
                    rMap.put(groupByField, Math.max(rMap.get(groupByField), toDouble(aggregatorField.getObject())));
                }
                case SUM, AVG -> {
                    rMap.put(groupByField, rMap.getOrDefault(groupByField, 0.0) + toDouble(aggregatorField.getObject()));
                    if (node.op == Op.AVG) {
                        cMap.put(groupByField, cMap.getOrDefault(groupByField, 0) + 1);
                    }
                }
                case COUNT -> {
                    rMap.put(groupByField, rMap.getOrDefault(groupByField, 0.0) + 1.0);
                }
                default -> {
                    throw new RuntimeException("ä¸æ”¯æŒçš„èšåˆæ“ä½œç¬¦ï¼š" + node.op);
                }
            }
        }
    }

    /**
     * åœ¨ç»„èšåˆç»“æžœä¸Šåˆ›å»ºä¸€ä¸ª OpIteratorï¼Œå¦‚æžœå­˜åœ¨èšåˆï¼Œé‚£ä¹ˆç¬¬ä¸€åˆ—åº”è¯¥æ˜¯èšåˆå­—æ®µï¼Œå‰©ä¸‹çš„åˆ—æŒ‰ç…§æž„é€ å‡½æ•°ä¸­ä¼ é€’çš„èšåˆå­—æ®µé¡ºåºè¿›è¡Œæž„é€ 
     * <P>å¦‚æžœæ²¡æœ‰åˆ†ç»„ï¼Œè¿­ä»£å™¨åº”è¯¥åªè¿”å›žä¸€è¡Œæ•°æ®</P>
     * <P>å¦åˆ™ï¼Œè¿”å›žçš„è¡Œæ•°ä¸Žç»„æ•°ä¸€è‡´</P>
     */
    public OpIterator iterator() {
        List<Record> records = new ArrayList<>();
        // åˆ†ç»„çš„ç»„æ•°ï¼Œå¦‚æžœæ²¡æœ‰åˆ†ç»„ï¼Œåº”è¯¥æ˜¯ 1ï¼Œä»–ä»¬çš„ key ä¸º null
        Set<Field> groups = resultMap.get(nodes.get(0)).keySet();
        for (Field group : groups) {
            Record record = new Record(tableDesc);
            int i = 0;
            if (groupByField != NO_GROUPING) {
                record.setField(i, group);
                i++;
            }
            for (AggregatorNode node : nodes) {
                Double value = resultMap.get(node).get(group);
                if (node.op == Op.AVG) {
                    record.setField(i, new DoubleField(value / countMap.get(node).get(group)));
                }

                else if (node.op == Op.COUNT) {
                    record.setField(i, new IntField(value.intValue()));
                }

                else {
                    if (tableDesc.getFieldType(i) == Type.INT_TYPE) {
                        record.setField(i, new IntField(value.intValue()));
                    } else {
                        record.setField(i, new DoubleField(value));
                    }
                }
                i++;
            }

            records.add(record);
        }
        return new RecordIterator(tableDesc, records);
    }

    public static double toDouble(Object obj) {
        return Double.parseDouble(obj.toString());
    }
}

