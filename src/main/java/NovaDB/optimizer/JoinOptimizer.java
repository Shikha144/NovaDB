package novadb.optimizer;

import novadb.common.Catalog;
import novadb.common.Database;
import novadb.common.Pair;
import novadb.exception.ParseException;
import novadb.execution.*;
import novadb.index.IndexType;
import novadb.storage.*;

import java.util.*;

/**
 * æŸ¥è¯¢ä¼˜åŒ–å™¨ï¼Œå†³å®šå‡ºæœ€ä¼˜çš„è¿žæŽ¥é¡ºåº
 *
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public class JoinOptimizer {
    private final LogicalPlan p;
    private final List<LogicalJoinNode> joins;

    /**
     * @param p     æ­£åœ¨ä¼˜åŒ–çš„é€»è¾‘è®¡åˆ’
     * @param joins æ­£åœ¨æ‰§è¡Œçš„è¿žæŽ¥åˆ—è¡¨
     */
    public JoinOptimizer(LogicalPlan p, List<LogicalJoinNode> joins) {
        this.p = p;
        this.joins = joins;
    }

    /**
     * è¿”å›žè®¡ç®—ç»™å®šé€»è¾‘è¿žæŽ¥çš„æœ€ä½³è¿­ä»£å™¨ï¼Œç»™å®šæŒ‡å®šçš„ç»Ÿè®¡ä¿¡æ¯ï¼Œä»¥åŠæä¾›çš„å·¦å³å­è®¡åˆ’ã€‚
     *
     * @param lj    æ­£åœ¨è€ƒè™‘çš„è¿žæŽ¥
     * @param plan1 å·¦è¿žæŽ¥èŠ‚ç‚¹çš„å­©å­
     * @param plan2 å³è¿žæŽ¥èŠ‚ç‚¹çš„å­©å­
     */
    public static OpIterator instantiateJoin(LogicalJoinNode lj, OpIterator plan1, OpIterator plan2) throws ParseException {


        int field1, field2;
        OpIterator j;

        try {
            field1 = plan1.getTableDesc().fieldNameToIndex(lj.getF1QuantifiedName());
        } catch (NoSuchElementException e) {
            throw new ParseException("Unknown field " + lj.getF1QuantifiedName());
        }

        try {
            field2 = plan2.getTableDesc().fieldNameToIndex(lj.getF2QuantifiedName());
        } catch (NoSuchElementException e) {
            throw new ParseException("Unknown field " + lj.getF2QuantifiedName());
        }


        JoinPredicate p = new JoinPredicate(field1, lj.getOp(), field2);

        if (lj.getOp() == Predicate.Op.EQUALS) {
            j = new HashEqualJoin(p, plan1, plan2);
        } else {
            j = new NormalJoin(p, plan1, plan2);
        }
        return j;

    }

    /**
     * ä¼°è®¡è¿žæŽ¥çš„æˆæœ¬ã€‚
     *
     * @param j     è¡¨ç¤ºæ­£åœ¨æ‰§è¡Œçš„è¿žæŽ¥æ“ä½œçš„ LogicalJoinNodeã€‚
     * @param card1 æŸ¥è¯¢å·¦ä¾§çš„ä¼°è®¡åŸºæ•°
     * @param card2 æŸ¥è¯¢å³ä¾§çš„ä¼°è®¡åŸºæ•°
     * @param cost1 æŸ¥è¯¢å·¦ä¾§è¡¨çš„ä¸€æ¬¡å®Œæ•´æ‰«æçš„ä¼°è®¡æˆæœ¬
     * @param cost2 æŸ¥è¯¢å³ä¾§è¡¨çš„ä¸€æ¬¡å®Œæ•´æ‰«æçš„ä¼°è®¡æˆæœ¬
     * @return æ ¹æ® cost1 å’Œ cost2 ä¼°è®¡æ­¤æŸ¥è¯¢çš„æˆæœ¬
     */
    public double estimateJoinCost(LogicalJoinNode j, int card1, int card2,
                                   double cost1, double cost2) {
        // å¦‚æžœæ˜¯ç­‰å€¼çš„è¯ï¼Œä½¿ç”¨å“ˆå¸Œè¿žæŽ¥æ³•: ä¸¤è¡¨ç‹¬ç«‹åŠ è½½ä¸€æ¬¡ï¼Œæ¯æ¬¡éƒ½èƒ½åœ¨ o1 æ—¶é—´åŒ¹é…ï¼Œä½†æ˜¯æˆ‘ä»¬é¢„å…ˆåŠ è½½äº†è¡¨1åˆ°å“ˆå¸Œè¡¨ä¸­ï¼Œè¿™éœ€è¦é¢å¤–çš„å¸¸æ•°ï¼Œå‡è®¾ä¸º 1.5
        // å¾ªçŽ¯åµŒå¥—æ³•å¤–è¡¨éœ€è¦æ‰«æä¸€æ¬¡ï¼Œå†…è¡¨éœ€è¦æ‰«æ card1 æ¬¡ï¼Œæ—¶é—´å¤æ‚åº¦ä¸º card1 * card2
        return (j != null && j.getOp() == Predicate.Op.EQUALS) ?
                cost1 + cost2 + card1 * 1.5 + card2 : cost1 + card1 * cost2 + card1 * card2;

    }

    /**
     * ä¼°è®¡è¿žæŽ¥çš„åŸºæ•°ã€‚è”æŽ¥çš„åŸºæ•°æ˜¯è”æŽ¥ç”Ÿæˆçš„å…ƒç»„æ•°ã€‚
     *
     * @param j        è¡¨ç¤ºæ­£åœ¨æ‰§è¡Œçš„è¿žæŽ¥æ“ä½œçš„ LogicalJoinNodeã€‚
     * @param card1    è”æŽ¥ä¸­å·¦ä¾§è¡¨çš„åŸºæ•°
     * @param card2    è¿žæŽ¥ä¸­å³ä¾§è¡¨çš„åŸºæ•°
     * @param t1Unique å·¦è¾¹çš„è¡¨è¿žæŽ¥åˆ—æ˜¯å”¯ä¸€å—ï¼Ÿ
     * @param t2Unique å³è¾¹çš„è¡¨è¿žæŽ¥åˆ—æ˜¯å”¯ä¸€å—ï¼Ÿ
     * @param stateMap ç”±çœŸå®žè¡¨åæ˜ å°„
     * @return è¿žæŽ¥çš„åŸºæ•°
     */
    public int estimateJoinCardinality(LogicalJoinNode j, int card1, int card2,
                                       boolean t1Unique, boolean t2Unique, Map<String, TableState> stateMap) {
        Map<String, String> tableMap = p.getTableMap();
        String t1 = tableMap.get(j.getT1Alias());
        String t2 = tableMap.get(j.getT2Alias());
        Catalog catalog = Database.getCatalog();
        return estimateTableJoinCardinality(j.getOp(),
                card1, card2,
                t1, t2,
                catalog.getTableDesc(t1).fieldNameToIndex(j.getF1PureName()),
                catalog.getTableDesc(t2).fieldNameToIndex(j.getF2PureName()),
                t1Unique, t2Unique, stateMap);
    }

    /**
     * æ ¹æ®ç›´æ–¹å¯¹é¢„ä¼°èŒƒå›´æŸ¥è¯¢ä¸‹çš„è¿žæŽ¥åŸºæ•°
     *
     * @param op         èŒƒå›´æŸ¥è¯¢è°“è¯ï¼Œleft op right
     * @param left       å·¦è¡¨å­—æ®µç›´æ–¹å¯¹
     * @param right      å³è¡¨çŠ¶æ€
     * @param rightField å³è¡¨å­—æ®µä¸‹æ ‡
     * @return é¢„ä¼°çš„åŸºæ•°
     */
    public static int estimateTableJoinCardinality(Predicate.Op op,
                                                   List<Pair<Field, Integer>> left,
                                                   TableState right, int rightField) {
        int ans = 0;
        for (Pair<Field, Integer> pair : left) {
            ans += pair.getVal() * right.estimateTableCardinality(
                    right.estimateSelectivity(rightField, op.getReverseOp(), pair.getKey())
            );
        }
        return ans;
    }

    /**
     * ä¼°è®¡ä¸¤ä¸ªè¡¨çš„è¿žæŽ¥åŸºæ•°ã€‚
     */
    public static int estimateTableJoinCardinality(Predicate.Op joinOp,
                                                   int card1, int card2,
                                                   String tableName1, String tableName2,
                                                   int field1, int field2,
                                                   boolean t1Unique,
                                                   boolean t2Unique,
                                                   Map<String, TableState> stateMap) {
        return switch (joinOp) {
            // ç­‰å€¼æƒ…å†µä¼°è®¡è¿žæŽ¥è¡¨çš„å¤§å°
            case EQUALS, LIKE -> {
                if (t1Unique && t2Unique) {
                    yield Math.min(card1, card2);
                } else if (!t1Unique && !t2Unique) {
                    yield Math.min(
                            estimateTableJoinCardinality(joinOp,
                                    stateMap.get(tableName1).getHistogramPair(field1), stateMap.get(tableName2), field2),
                            estimateTableJoinCardinality(joinOp.getReverseOp(),
                                    stateMap.get(tableName2).getHistogramPair(field2), stateMap.get(tableName1), field1)
                    );
                } else {
                    yield t1Unique ? card2 : card1;
                }
            }
            case NOT_EQUALS -> {
                yield card1 * card2 - estimateTableJoinCardinality(Predicate.Op.EQUALS, card1, card2,
                        tableName1, tableName2, field1, field2, t1Unique, t2Unique, stateMap);
            }
            // èŒƒå›´æŸ¥è¯¢
            default -> {
                // åŸºäºŽç›´æ–¹å›¾å¯¹çš„åŒ¹é…ï¼Œå‰ææ˜¯è®°å½•å‡åŒ€åˆ†å¸ƒï¼Œå¦åˆ™å¯èƒ½ä¼šæœ‰è¯¯å·®
                yield Math.max(
                        estimateTableJoinCardinality(joinOp,
                                stateMap.get(tableName1).getHistogramPair(field1), stateMap.get(tableName2), field2),
                        estimateTableJoinCardinality(joinOp.getReverseOp(),
                                stateMap.get(tableName2).getHistogramPair(field2), stateMap.get(tableName1), field1)
                );
            }
        };
    }

    /**
     * æžšä¸¾æŒ‡å®šå‘é‡çš„ç»™å®šå¤§å°çš„æ‰€æœ‰å­é›†çš„è¾…åŠ©æ–¹æ³•ã€‚
     *
     * @param v    éœ€è¦å…¶å­é›†çš„å‘é‡
     * @param size æ„Ÿå…´è¶£å­é›†çš„å¤§å°
     * @return æŒ‡å®šå¤§å°çš„æ‰€æœ‰å­é›†çš„é›†åˆ
     */
    public <T> Set<Set<T>> enumerateSubsets(List<T> v, int size) {
        Set<Set<T>> ans = new HashSet<>();
        dfs(v, size, 0, ans, new HashSet<>());
        return ans;
    }

    private <T> void dfs(List<T> v, int size, int cur, Set<Set<T>> ans, Set<T> set) {
        if (set.size() == size) {
            ans.add(new HashSet<>(set));
            return;
        }
        // å½“å‰å¤§å° + å‰©ä½™å¤§å° < æ‰€éœ€å¤§å°ï¼Œç›´æŽ¥è¿”å›ž
        if (set.size() + (v.size() - cur) < size) {
            return;
        }
        // å¯ä»¥é€‰ curï¼Œä¹Ÿå¯ä»¥ä¸é€‰ cur
        // ä¸é€‰
        dfs(v, size, cur + 1, ans, set);
        // é€‰
        set.add(v.get(cur));
        dfs(v, size, cur + 1, ans, set);
        set.remove(v.get(cur));
    }

    /**
     * åœ¨æŒ‡å®šçš„è¡¨ä¸Šè®¡ç®—é€»è¾‘ä¸Šåˆç†æœ‰æ•ˆçš„è¿žæŽ¥ã€‚æœ‰å…³åº”å¦‚ä½•å®žæ–½çš„æç¤ºï¼Œè¯·å‚é˜… PS4ã€‚
     *
     * @param stats             è¿žæŽ¥ä¸­æ¶‰åŠçš„æ¯ä¸ªè¡¨çš„ç»Ÿè®¡ä¿¡æ¯ï¼Œç”±åŸºè¡¨åå¼•ç”¨ï¼Œè€Œä¸æ˜¯åˆ«å
     * @param filterSelectivity è¿žæŽ¥ä¸­æ¯ä¸ªè¡¨çš„è¿‡æ»¤è°“è¯çš„é€‰æ‹©æ€§ï¼Œç”±è¡¨åˆ«åå¼•ç”¨ï¼ˆå¦‚æžœæ²¡æœ‰åˆ«åï¼Œåˆ™ä¸ºåŸºè¡¨åç§°ï¼‰
     * @return ä¸€ä¸ª List<LogicalJoinNode>ï¼Œå®ƒä»¥æ‰§è¡Œå®ƒä»¬çš„å·¦æ·±é¡ºåºå­˜å‚¨è¿žæŽ¥ï¼Œå®ƒä¸åº”è¯¥ä¸º null(å¯ä»¥ä¸ºç©º)
     * @throws ParseException å½“ç»Ÿè®¡æˆ–è¿‡æ»¤å™¨é€‰æ‹©æ€§åœ¨è¿žæŽ¥ä¸­ç¼ºå°‘è¡¨æ—¶ï¼Œæˆ–è€…å‘ç”Ÿå¦ä¸€ä¸ªå†…éƒ¨é”™è¯¯æ—¶
     */
    public List<LogicalJoinNode> orderJoins(
            Map<String, TableState> stats,
            Map<String, Double> filterSelectivity)
            throws ParseException {
        if (this.joins == null || this.joins.isEmpty())
            return new ArrayList<>();

//        if (stats != null)
//            return joins;


        CostCard ret = null;
        Map<Set<LogicalJoinNode>, CostCard> dp = new HashMap<>();
        for (int i = 1; i <= this.joins.size(); i++) {
            Set<Set<LogicalJoinNode>> subsets = enumerateSubsets(joins, i);

            // æžšä¸¾æ¯ä¸€ä¸ªå¤§å°ä¸º i çš„é›†åˆ
            for (Set<LogicalJoinNode> set : subsets) {

                // æ€»æ˜¯ä»Ž i - 1 è½¬ç§»è¿‡æ¥çš„ï¼Œå°è¯•åˆ é™¤ä»»æ„ä¸€ä¸ªï¼Œä»Žå‰©ä½™çš„ i - 1 è½¬å–»è¿‡æ¥
                for (LogicalJoinNode logicalJoinNode : set) {
                    CostCard betterCostCard = computeCostAndCardOfSubPlan(stats, filterSelectivity,
                            logicalJoinNode, set, dp);

                    if (betterCostCard != null) {
                        dp.put(set, betterCostCard);
                    }
                }
            }

            if (i == this.joins.size()) {
                ret = dp.get(subsets.iterator().next());
            }
        }
        assert ret != null;
        return ret.getPlan();
    }


    /**
     * è¿™æ˜¯ä¸€ä¸ªè¾…åŠ©æ–¹æ³•ï¼Œå®ƒè®¡ç®—å°† joinToRemove è¿žæŽ¥åˆ° joinSet
     * ï¼ˆjoinSet åº”è¯¥åŒ…å« joinToRemoveï¼‰çš„æˆæœ¬å’ŒåŸºæ•°ï¼Œå‡è®¾æ‰€æœ‰å¤§å°ä¸º joinSet.size() - 1 çš„å­é›†éƒ½å·²ç»è®¡ç®—å¹¶å­˜å‚¨åœ¨ PlanCache pc ä¸­ã€‚
     *
     * @param stats             æ‰€æœ‰è¡¨çš„è¡¨ç»Ÿè®¡ä¿¡æ¯ï¼Œç”±è¡¨åè€Œä¸æ˜¯åˆ«åå¼•ç”¨ï¼ˆå‚è§{@link #orderJoins}ï¼‰
     * @param filterSelectivity è¿‡æ»¤å™¨å¯¹æ¯ä¸ªè¡¨çš„é€‰æ‹©æ€§ï¼ˆå¦‚æžœæ²¡æœ‰ç»™å‡ºåˆ«åï¼Œè¡¨ç”±åˆ«åæˆ–åç§°æ ‡è¯†ï¼‰
     * @param joinToRemove      è¦ä»Ž joinSet ä¸­ç§»é™¤çš„è¿žæŽ¥
     * @param joinSet           æ­£åœ¨è€ƒè™‘çš„è¿žæŽ¥é›†
     * @param dp                è®°å¿†åŒ–æœç´¢çš„å¤‡å¿˜å½•
     * @return A {@link CostCard} æè¿°æˆæœ¬ã€åŸºæ•°ã€æœ€ä¼˜å­è®¡åˆ’çš„å¯¹è±¡
     * @throws ParseException å½“ statsã€filterSelectivity æˆ– pc å¯¹è±¡ç¼ºå°‘è¿žæŽ¥ä¸­æ¶‰åŠçš„è¡¨æ—¶
     */
    private CostCard computeCostAndCardOfSubPlan(
            Map<String, TableState> stats,
            Map<String, Double> filterSelectivity,
            LogicalJoinNode joinToRemove, Set<LogicalJoinNode> joinSet,
            Map<Set<LogicalJoinNode>, CostCard> dp) throws ParseException {

        double bestCostSoFar = dp.getOrDefault(joinSet,
                new CostCard(Double.MAX_VALUE, 0, null)).getCost();
        LogicalJoinNode j = joinToRemove;

        List<LogicalJoinNode> prevBest;

        if (this.p.getTableName(j.getT1Alias()) == null)
            throw new ParseException("Unknown table " + j.getT1Alias());
        if (this.p.getTableName(j.getT2Alias()) == null)
            throw new ParseException("Unknown table " + j.getT2Alias());

        String table1Name = this.p.getTableName(j.getT1Alias());
        String table2Name = this.p.getTableName(j.getT2Alias());

        String table1Alias = j.getT1Alias();
        String table2Alias = j.getT2Alias();

        // ä»Ž joinSet ä¸­ç§»é™¤ joinToRemove
        Set<LogicalJoinNode> before = new HashSet<>(joinSet);
        before.remove(j);

        double t1cost, t2cost;
        int t1card, t2card;
        boolean leftPkey, rightPkey;

        if (before.isEmpty()) {
            prevBest = new ArrayList<>();
            t1cost = stats.get(table1Name).estimateScanCost();
            t1card = stats.get(table1Name).estimateTableCardinality(filterSelectivity.get(j.getT1Alias()));
            leftPkey = isUniqueKey(j.getT1Alias(), j.getF1PureName());

            t2cost = table2Alias == null ? 0 : stats.get(table2Name).estimateScanCost();
            t2card = table2Alias == null ? 0 : stats.get(table2Name)
                    .estimateTableCardinality(filterSelectivity.get(j.getT2Alias()));
            rightPkey = table2Alias != null && isUniqueKey(table2Alias, j.getF2PureName());
        } else {
            // news ä¸ä¸ºç©ºâ€”â€”å›¾ join j åˆ° news çš„æœ€ä½³æ–¹å¼
            prevBest = dp.get(before) == null ? null : dp.get(before).getPlan();

            // å¦‚æžœå­é›†åŒ…å«å‰ç§¯ï¼Œæˆ‘ä»¬å¯èƒ½æ²¡æœ‰ç¼“å­˜ç­”æ¡ˆ
            if (prevBest == null) {
                return null;
            }

            double prevBestCost = dp.get(before).getCost();
            int bestCard = dp.get(before).getCard();

            // ä¼°è®¡å³å­æ ‘çš„æˆæœ¬ï¼Œä¹‹å‰çš„è¿žæŽ¥ä¸­åŒ…å« t1ï¼Œåˆ™è¿™æ¬¡ä¸Ž t2 è¿žæŽ¥
            if (doesJoin(prevBest, table1Alias)) {
                t1cost = prevBestCost;
                t1card = bestCard;
                leftPkey = hasUniqueKey(prevBest);

                t2cost = j.getT2Alias() == null ? 0 : stats.get(table2Name)
                        .estimateScanCost();
                t2card = j.getT2Alias() == null ? 0 : stats.get(table2Name)
                        .estimateTableCardinality(filterSelectivity.get(j.getT2Alias()));
                rightPkey = j.getT2Alias() != null && isUniqueKey(j.getT2Alias(), j.getF2PureName());
            } else if (doesJoin(prevBest, j.getT2Alias())) {
                t2cost = prevBestCost;
                t2card = bestCard;
                rightPkey = hasUniqueKey(prevBest);

                t1cost = stats.get(table1Name).estimateScanCost();
                t1card = stats.get(table1Name)
                        .estimateTableCardinality(filterSelectivity.get(j.getT1Alias()));
                leftPkey = isUniqueKey(j.getT1Alias(), j.getF1PureName());

            } else {
                return null;
            }
        }

        // å½“ left æ˜¯ before çš„æƒ…å†µ
        double cost1 = estimateJoinCost(j, t1card, t2card, t1cost, t2cost);

        // å½“ right æ˜¯ before çš„æƒ…å†µ
        LogicalJoinNode j2 = j.swapInnerOuter();
        double cost2 = estimateJoinCost(j2, t2card, t1card, t2cost, t1cost);
        if (cost2 < cost1) {
            boolean tmp;
            j = j2;
            cost1 = cost2;
            tmp = rightPkey;
            rightPkey = leftPkey;
            leftPkey = tmp;
        }
        if (cost1 >= bestCostSoFar)
            return null;

        CostCard cc = new CostCard();

        cc.card = estimateJoinCardinality(j, t1card, t2card, leftPkey,
                rightPkey, stats);
        cc.cost = cost1;
        cc.plan = new ArrayList<>(prevBest);
        cc.plan.add(j);
        return cc;
    }

    /**
     * joinList ä¸­æ˜¯å¦åŒ…å« table
     */
    private boolean doesJoin(List<LogicalJoinNode> joinList, String table) {
        for (LogicalJoinNode j : joinList) {
            if (j.getT1Alias().equals(table)
                    || (j.getT2Alias() != null && j.getT2Alias().equals(table)))
                return true;
        }
        return false;
    }

    /**
     * å¦‚æžœå­—æ®µæ˜¯æŒ‡å®šè¡¨çš„å”¯ä¸€é”®ï¼Œåˆ™è¿”å›ž trueï¼Œå¦åˆ™è¿”å›ž false
     *
     * @param tableAlias æŸ¥è¯¢ä¸­è¡¨çš„åˆ«å
     * @param field      çº¯å­—æ®µå
     */
    private boolean isUniqueKey(String tableAlias, String field) {
        String table = p.getTableName(tableAlias);
        TableDesc tableDesc = Database.getCatalog().getTableDesc(table);
        int indexType = tableDesc.getIndexType(tableDesc.fieldNameToIndex(field));
        Set<IndexType> typeSet = IndexType.intToIndexSet(indexType);
        return typeSet.contains(IndexType.BTREE_UNIQUE) || typeSet.contains(IndexType.HASH_UNIQUE);
    }

    /**
     * å¦‚æžœç»™å®šè¿žæŽ¥ä¸­å­˜åœ¨ç”±å”¯ä¸€é”®é©±åŠ¨çš„è¿žæŽ¥ï¼Œåˆ™è¿”å›žçœŸ
     */
    private boolean hasUniqueKey(List<LogicalJoinNode> joinList) {
        for (LogicalJoinNode j : joinList) {
            if (isUniqueKey(j.getT1Alias(), j.getF1PureName())
                    || (j.getT2Alias() != null && isUniqueKey(j.getT2Alias(), j.getF2PureName())))
                return true;
        }
        return false;
    }
}
