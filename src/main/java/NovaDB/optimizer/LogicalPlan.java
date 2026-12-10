package novadb.optimizer;

import novadb.common.Database;
import novadb.exception.DbException;
import novadb.exception.ParseException;
import novadb.execution.*;
import novadb.index.IndexType;
import novadb.storage.Record;
import novadb.storage.TableDesc;
import novadb.transaction.TransactionId;
import lombok.Getter;
import lombok.Setter;

import java.util.*;

import static novadb.execution.Aggregator.NO_GROUPING;

/**
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public class LogicalPlan {
    /**
     * è¡¨åˆ«åæ˜ å°„åˆ°çœŸå®žåï¼Œ@setter ç”¨äºŽæµ‹è¯•
     */
    @Getter
    @Setter
    private Map<String, String> tableMap;

    /**
     * æŸ¥è¯¢è®¡åˆ’è¿žæŽ¥åˆ—è¡¨ï¼Œä¸æ”¯æŒè¡¨è¾¾å¼
     */
    @Getter
    private List<LogicalJoinNode> joins;

    /**
     * æŸ¥è¯¢è®¡åˆ’ä¸­å•è¡¨çš„è¿‡æ»¤åˆ—è¡¨ï¼Œåªå…è®¸å­—æ®µå¯¹å¸¸æ•°è¿‡æ»¤ï¼Œä¸æ”¯æŒè¡¨è¾¾å¼
     */
    @Getter
    private List<LogicalFilterNode> filters;

    /**
     * é€‰æ‹©åˆ—è¡¨ï¼Œä¿å­˜äº† a.x å½¢å¼å­—æ®µåï¼Œä»¥åŠç”¨æˆ·é¢„ä¼°è¾“å‡ºçš„å­—æ®µå
     */
    @Getter
    private List<LogicalSelectListNode> selectList;

    /**
     * å¾…èšåˆçš„åˆ—
     */
    @Getter
    private List<AggregatorNode> aggregators;

    /**
     * åˆ†ç»„å­—æ®µï¼Œæ²¡æœ‰åˆ™ null
     */
    @Getter
    private String groupByFieldName;

    /**
     * æŽ’åºå­—æ®µï¼Œæ²¡æœ‰åˆ™ null
     */
    @Getter
    private String orderByFieldName;

    /**
     * å¦‚æžœæœ‰æŽ’åºï¼Œåˆ™æ­¤å­—æ®µè¡¨ç¤ºå‡åºè¿˜æ˜¯é™åºï¼Œé»˜è®¤å‡åº
     */
    @Getter
    private boolean isAsc = true;


    /**
     * ç”±è¡¨çš„åˆ«åè¿”å›žè¡¨çš„çœŸå®žå
     *
     * @param alias åˆ«å
     * @return çœŸå®žåï¼Œæ²¡æœ‰åˆ™ null
     */
    public String getTableName(String alias) {
        return tableMap.get(alias);
    }


    /**
     * å°†æŸ¥è¯¢é€»è¾‘è®¡åˆ’è½¬æ¢ä¸ºç‰©ç†è®¡åˆ’
     *
     * @param tid äº‹åŠ¡ ID
     * @return è¿”å›žæŸ¥è¯¢ç»“æžœ
     * @throws DbException
     * @throws ParseException
     */
    public Project toPhysicalPlan(TransactionId tid) throws DbException, ParseException {
        Map<String, OpIterator> subPlanMap = new HashMap<>();
        Map<String, Double> filterSelectivity = new HashMap<>();

        // è§£æžæ¯ä¸ªå•è¡¨çš„è®¡åˆ’
        if (this.filters == null) {
            this.filters = new ArrayList<>();
        }
        for (String tableAlias : tableMap.keySet()) {
            decideBestSubPlan(subPlanMap, filterSelectivity, tableAlias,
                    new ArrayList<>(filters.stream().filter(f -> f.tableAlias.equals(tableAlias)).toList()), tid);
        }

        // è§£æžè¿žæŽ¥æŸ¥è¯¢
        if (this.joins == null) {
            this.joins = new ArrayList<>();
        }
        Map<String, String> equivMap = new HashMap<>(); // å¦‚æžœ a&b è¿žæŽ¥ï¼Œé‚£ä¹ˆ b åº”è¯¥çœ‹æˆ a å³ b->a
        JoinOptimizer jo = new JoinOptimizer(this, joins);
        joins = jo.orderJoins(TableStateView.getInstance().getTableStateMap(new HashSet<>(tableMap.values())), filterSelectivity);
        String finalPutTable = null;
        for (LogicalJoinNode lj : joins) {
            OpIterator plan1;
            OpIterator plan2;
            String t1name, t2name;

            if (equivMap.get(lj.getT1Alias()) != null)
                t1name = equivMap.get(lj.getT1Alias());
            else
                t1name = lj.getT1Alias();

            if (equivMap.get(lj.getT2Alias()) != null)
                t2name = equivMap.get(lj.getT2Alias());
            else
                t2name = lj.getT2Alias();

            plan1 = subPlanMap.get(t1name);
            plan2 = subPlanMap.get(t2name);

            if (plan1 == plan2)
                throw new ParseException("æœ€å¤šåªå…è®¸ä¸€æ¬¡å¤šè¡¨è¿žæŽ¥");

            if (plan1 == null)
                throw new ParseException("Unknown table in WHERE clause " + lj.getT1Alias());
            if (plan2 == null)
                throw new ParseException("Unknown table in WHERE clause " + lj.getT2Alias());

            OpIterator j;
            j = JoinOptimizer.instantiateJoin(lj, plan1, plan2);
            subPlanMap.put(t1name, j);
            finalPutTable = t1name;

            // t2 ç”¨ t1 ä»£æ›¿
            if (!t2name.equals(t1name)) {
                subPlanMap.remove(t2name);
                equivMap.put(t2name, t1name);
            }
            // æ‰€æœ‰ç”¨ t2 ä»£æ›¿çš„ä¹Ÿè¦æ”¹æˆç”¨ t1 ä»£æ›¿
            for (Map.Entry<String, String> s : equivMap.entrySet()) {
                String val = s.getValue();
                if (val.equals(t2name)) {
                    s.setValue(t1name);
                }

            }
        }


        if (subPlanMap.size() > 1 && finalPutTable == null) {
            throw new ParseException("å¼‚å¸¸é”™è¯¯ï¼Œåœ¨è¿žæŽ¥æŸ¥è¯¢ä¸­æ²¡æœ‰ä¸¤è¡¨ä¹‹é—´çš„è¿žæŽ¥é™å®šè¯");
        }
        OpIterator node = subPlanMap.entrySet().iterator().next().getValue();
        if (finalPutTable != null) {
            node = subPlanMap.get(finalPutTable);
        }

        // è§£æžåˆ†ç»„èšåˆ
        if (this.aggregators == null) {
            this.aggregators = new ArrayList<>();
        }
        if (groupByFieldName != null || !aggregators.isEmpty()) {
            TableDesc td = node.getTableDesc();
            int groupField = groupByFieldName == null ? NO_GROUPING : td.fieldNameToIndex(groupByFieldName);
            for (AggregatorNode aggregator : aggregators) {
                aggregator.setAggregateField(td.fieldNameToIndex(aggregator.getAggregateFieldName()));
            }
            node = new Aggregate(node, groupField, getAggregators());
        }

        if (orderByFieldName != null) {
            TableDesc td = node.getTableDesc();
            node = new OrderBy(td.fieldNameToIndex(orderByFieldName), isAsc(), node);
        }
        return new Project(node, selectList, groupByFieldName);
    }

    /**
     * æ ¹æ®ç»™å®šçš„è¿‡æ»¤æ¡ä»¶ï¼Œå†³å®šå‡ºæœ€ä½³çš„é¡ºåºå°†å…¶ç»„åˆï¼Œå¹¶æ·»åŠ è‡³ planMap ä¸­ä»¥åŠ filterSelectivity ä¸­ã€‚
     * <p>
     * æ‰€è°“çš„æœ€ä½³é¡ºåºæŒ‡ï¼š
     *     <ul>
     *         <li>
     *             <strong>å¯¹äºŽ ANDï¼Œæœ‰ç´¢å¼•çš„ä¼˜å…ˆè€ƒè™‘ï¼Œå¦‚æžœéƒ½å…·å¤‡ç´¢å¼•åˆ™æŒ‰ç…§åŸºæ•°ä»Žå°åˆ°å¤§æ‰§è¡Œ</strong>
     *         </li>
     *         <li>
     *             å¯¹äºŽ ORï¼Œå°†æŒ‰ç…§é¡ºåºè¿›è¡ŒåŒ¹é…ï¼Œæœ‰ç´¢å¼•åˆ™èµ°ç´¢å¼•
     *         </li>
     *     </ul>
     *
     * </P>
     *
     * @param planMap           å°†æ”¾å…¥çš„è®¡åˆ’ map
     * @param filterSelectivity å¾…å¡«å…¥çš„é€‰æ‹©æ€§ map
     * @param tableAlias        è¡¨åˆ«å
     * @param filters           å…³äºŽæ­¤è¡¨çš„è¿‡æ»¤èŠ‚ç‚¹
     */
    public void decideBestSubPlan(Map<String, OpIterator> planMap, Map<String, Double> filterSelectivity,
                                   String tableAlias, List<LogicalFilterNode> filters, TransactionId tid) throws DbException {
        if (filters.isEmpty()) {
            planMap.put(tableAlias, new BTreeSeqScan(tid, getTableName(tableAlias), tableAlias, null));
            filterSelectivity.put(tableAlias, 1.0);
            return;
        }
        TableDesc td = Database.getCatalog().getTableDesc(getTableName(tableAlias));
        TableState state = TableStateView.getInstance().getTableState(getTableName(tableAlias));
        sortFilters(filters, state, td);
        for (LogicalFilterNode filter : filters) {
            int field = td.fieldNameToIndex(filter.getFieldPureName());
            Predicate predicate = new Predicate(field, filter.getOp(), filter.parseConstant(td));
            Set<IndexType> indexTypes = IndexType.intToIndexSet(td.getIndexType(field));

            if (planMap.get(tableAlias) == null) {
                planMap.put(tableAlias, getBestFilterOpIterator(indexTypes, predicate, tid, tableAlias));
            } else {
                if (filter.isAnd()) {
                    planMap.put(tableAlias, new Filter(predicate, planMap.get(tableAlias)));
                } else {
                    planMap.put(tableAlias, new UnionOnOr(
                            planMap.get(tableAlias), getBestFilterOpIterator(indexTypes, predicate, tid, tableAlias)));
                }
            }

            double selectivity = state.estimateSelectivity(field, predicate.getOp(), predicate.getOperand());
            if (filter.isAnd()) {
                filterSelectivity.put(tableAlias, filterSelectivity.getOrDefault(tableAlias, 1.0) * selectivity);
            } else {
                filterSelectivity.put(tableAlias, Math.max(filterSelectivity.getOrDefault(tableAlias, 0.0), selectivity));
            }
        }
    }

    /**
     * å¯¹ Filters è¿›è¡ŒæŽ’åºï¼Œè¯·å‚è€ƒ {@link #decideBestSubPlan(Map, Map, String, List, TransactionId)}
     * @param filters è¿‡æ»¤èŠ‚ç‚¹
     * @param state è¡¨çŠ¶æ€
     * @param td çœŸå®žè¡¨æ¨¡å¼
     */
    public static void sortFilters(List<LogicalFilterNode> filters, TableState state, TableDesc td) {
        filters.sort((f1, f2) -> {
            if (f1.isAnd() && f2.isAnd()) {
                int field1 = td.fieldNameToIndex(f1.fieldPureName);
                int field2 = td.fieldNameToIndex(f2.fieldPureName);
                boolean hasIndex1 = !IndexType.intToIndexSet(td.getIndexType(field1)).isEmpty();
                boolean hasIndex2 = !IndexType.intToIndexSet(td.getIndexType(field2)).isEmpty();
                if ((hasIndex1 && hasIndex2) || (!hasIndex1 && !hasIndex2)) {
                    return Double.compare(
                            state.estimateSelectivity(field1, f1.getOp(), f1.parseConstant(td)),
                            state.estimateSelectivity(field2, f2.getOp(), f2.parseConstant(td))
                    );
                } else {
                    return hasIndex1 ? -1 : 1;
                }
            } else if (!f1.isAnd() && !f1.isAnd()) {
                return 0;
            } else {
                return f1.isAnd() ? -1 : 1;
            }
        });
    }

    /**
     * æ ¹æ® Predicate ç»™å‡ºæœ€ä¼˜çš„æ‰§è¡Œè®¡åˆ’
     *
     * @param indexTypes
     * @param predicate
     * @param tid
     * @param tableAlias
     * @return
     */
    public OpIterator getBestFilterOpIterator(Set<IndexType> indexTypes, Predicate predicate, TransactionId tid, String tableAlias) {
        if (predicate.getOp() == Predicate.Op.EQUALS && indexTypes.contains(IndexType.HASH)) {
            // using hash
            return new HashSeqScan(tid, getTableName(tableAlias), tableAlias, predicate);
        } else if (indexTypes.contains(IndexType.BTREE)) {
            return new BTreeSeqScan(tid, getTableName(tableAlias), tableAlias, predicate);
        } else {
            return new Filter(predicate, new BTreeSeqScan(tid, getTableName(tableAlias), tableAlias, null));
        }
    }


    // ================= ä¸€äº›åŠ¨æ€æž„é€ æ–¹æ³• =================

    public void addFilter(String fieldName, String opName, String constant, boolean isAnd) throws ParseException {
        if (this.filters == null) {
            this.filters = new ArrayList<>();
        }
        fieldName = disambiguateName(fieldName);
        opName = opName.toUpperCase(Locale.ROOT);
        if (Predicate.OP_MAP.get(opName) == null) {
            throw new ParseException("æœªçŸ¥çš„æ“ä½œç¬¦ " + opName);
        }
        this.filters.add(new LogicalFilterNode(
                getTableAlias(fieldName), getFieldName(fieldName), Predicate.OP_MAP.get(opName), constant, isAnd));
    }


    public void addJoin(String fieldName1, String opName, String fieldName2) throws ParseException {
        if (this.joins == null) {
            this.joins = new ArrayList<>();
        }
        opName = opName.toUpperCase(Locale.ROOT);
        if (Predicate.OP_MAP.get(opName) == null) {
            throw new ParseException("æœªçŸ¥çš„æ“ä½œç¬¦ " + opName);
        }

        fieldName1 = disambiguateName(fieldName1);
        fieldName2 = disambiguateName(fieldName2);
        this.joins.add(new LogicalJoinNode(
                getTableAlias(fieldName1), getTableAlias(fieldName2),
                getFieldName(fieldName1), getFieldName(fieldName2), Predicate.OP_MAP.get(opName)
        ));
    }


    public void addTable(String tableAlias, String tableName) throws ParseException {
        if (this.tableMap == null) {
            this.tableMap = new HashMap<>();
        }
        try {
            Database.getCatalog().getTableDesc(tableName);
        } catch (NoSuchElementException e) {
            throw new ParseException("ä¸å­˜åœ¨çš„è¡¨ " + tableName);
        }
        this.tableMap.put(tableAlias, tableName);
    }


    public void addSelect(String fieldName, String aggOp, String as) throws ParseException {
        if (this.selectList == null) {
            this.selectList = new ArrayList<>();
        }
        fieldName = disambiguateName(fieldName);
        if (fieldName.equals("*"))
            fieldName = "null.*";
        selectList.add(new LogicalSelectListNode(fieldName, aggOp, as));
    }


    public void addAggregate(String aggOp, String aggFieldName) throws ParseException {
        if (this.aggregators == null) {
            this.aggregators = new ArrayList<>();
        }

        aggOp = aggOp.toUpperCase(Locale.ROOT);
        if (AggregatorNode.OP_MAP.get(aggOp) == null) {
            throw new ParseException("æœªçŸ¥çš„æ“ä½œç¬¦ " + aggOp);
        }
        aggFieldName = disambiguateName(aggFieldName);
        this.aggregators.add(new AggregatorNode(aggFieldName, AggregatorNode.OP_MAP.get(aggOp)));
    }


    public void addGroupBy(String groupByFieldName) throws ParseException {
        this.groupByFieldName = disambiguateName(groupByFieldName);
    }


    public void addOrder(String orderByFieldName, boolean asc) throws ParseException {
        this.orderByFieldName = disambiguateName(orderByFieldName);
        this.isAsc = asc;
    }


    private String getTableAlias(String quantifiedName) {
        return quantifiedName.split("[.]")[0];
    }

    private String getFieldName(String quantifiedName) {
        return quantifiedName.split("[.]")[1];
    }


    /**
     * ç»™å®šä¸€ä¸ªå­—æ®µçš„åç§°ï¼Œå°è¯•é€šè¿‡æŸ¥çœ‹é€šè¿‡æ·»åŠ çš„æ‰€æœ‰è¡¨æ¥æ‰¾å‡ºå®ƒå±žäºŽå“ªä¸ªè¡¨
     *
     * @return tableAlias.name å½¢å¼çš„å®Œå…¨é™å®šåç§°ã€‚
     * å¦‚æžœ name å‚æ•°å·²ç»ç”¨è¡¨åé™å®šï¼Œåˆ™ä¼šç›´æŽ¥è¿”å›žã€‚
     * å¦‚æžœ name æ˜¯ *ï¼ˆåªå‡ºçŽ°åœ¨ select ä¸­ï¼‰ï¼Œåˆ™ç›´æŽ¥è¿”å›žã€‚
     * @throws ParseException å¦‚æžœæ‰¾ä¸åˆ°å¯¹åº”çš„è¡¨ï¼Œæˆ–è€…æ‰¾åˆ°äº†å¤šä¸ªï¼ˆè¯­ä¹‰ä¸æ˜Žç¡®ï¼‰
     */
    private String disambiguateName(String name) throws ParseException {
        String[] fields = name.split("[.]");

        if (fields.length > 2) {
            throw new ParseException("ä¸æ­£ç¡®çš„å­—æ®µåç§° " + name);
        }

        if (fields.length == 2 && (!fields[0].equals("null"))) {
            return name;
        }

        if (fields.length == 2) {
            name = fields[1];
        }

        if (name.equals("*")) {
            return name;
        }

        String tableName = null;

        for (String value : tableMap.values()) {
            try {
                Database.getCatalog().getTableDesc(value).fieldNameToIndex(name);
                // å¦‚æžœæ²¡æœ‰æŠ›å‡ºå¼‚å¸¸ï¼Œè¯´æ˜Žæ‰¾åˆ°äº†

                if (tableName != null) {
                    throw new ParseException("å­—æ®µ " + name + " ä¸æ˜Žç¡®");
                }
                tableName = value;
            } catch (NoSuchElementException ignore) {
            }
        }

        if (tableName != null)
            return tableName + "." + name;
        else
            throw new ParseException("å­—æ®µ " + name + " æ²¡æœ‰å‡ºçŽ°åœ¨ä»»ä½•è¡¨æ ¼ä¸­ã€‚");

    }
}

