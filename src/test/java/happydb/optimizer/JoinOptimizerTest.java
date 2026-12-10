package novadb.optimizer;

import novadb.TestBase;
import novadb.TestUtil;
import novadb.common.Database;
import novadb.common.Debug;
import novadb.execution.Predicate;
import novadb.log.CheckPoint;
import novadb.storage.BufferPool;
import novadb.storage.IntField;
import org.junit.Assert;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @Author happysnaker
 * @Date 2022/11/27
 * @Email happysnaker@foxmail.com
 */
public class JoinOptimizerTest extends TestBase {

    @Test
    public void testEstimateCardinality() throws Exception {
        BufferPool.DEFAULT_PAGES = 1000;
        BufferPool.resetPageSize();
        Database.reset();

        // a è¡¨å…«åƒæ¡æ•°æ®ï¼Œä»Ž 0 åˆ° 7999
        var a = TestUtil.createSimpleAndInsert(800, "a", null);

        // b è¡¨ 100 æ¡æ•°æ®ï¼Œä»Ž 0 åˆ° 99
        var b = TestUtil.createSimpleAndInsert(100, "b", null);

        // c è¡¨ 2000 æ¡æ•°æ®ï¼Œä»Ž 0 åˆ° 99 å„ 20 è¡Œ
        var c = TestUtil.createSimpleAndInsert(2000, "c", r -> {
            r.setField(0, new IntField(((int) r.getField(0).getObject()) % 100));
            return r;
        });

        // d è¡¨ 5000 æ¡æ•°æ®ï¼Œä»Ž 0 åˆ° 1 å„ 2500 è¡Œ
        var d = TestUtil.createSimpleAndInsert(5000, "d", r -> {
            r.setField(0, new IntField(((int) r.getField(0).getObject()) % 2));
            return r;
        });

        LogicalJoinNode node = new LogicalJoinNode(
                "a", "b", "a.x", "b.x", Predicate.Op.GREATER_THAN_OR_EQ);
        LogicalPlan lp = new LogicalPlan();
        lp.setTableMap(Map.of("a", "a", "b", "b", "c", "c", "d", "d"));
        TableStateView stateView = TableStateView.getInstance();
        int card = new JoinOptimizer(lp, List.of(node)).estimateJoinCardinality(
                node, 8000, 100, true, true, stateView.getTableStateMap(Set.of("a", "b"))
        );
        Debug.log("å®žé™…åŸºæ•°ä¸º 795050ï¼Œé¢„ä¼°åŸºæ•°ä¸º %d", card);
        Assert.assertTrue(Math.abs(card - 795050) <= 100000);

        node = new LogicalJoinNode(
                "c", "d", "x", "x", Predicate.Op.EQUALS);
        card = new JoinOptimizer(lp, List.of(node)).estimateJoinCardinality(
                node, 2000, 5000, false, false, stateView.getTableStateMap(Set.of("c", "d"))
        );
        Debug.log("å®žé™…åŸºæ•°ä¸º 100000ï¼Œé¢„ä¼°åŸºæ•°ä¸º %d", card);
        // ä»–å¯èƒ½ä¼šé€‰æ‹©ä¸¤è€…ä¹‹é—´çš„æœ€å¤§å€¼
        Assert.assertTrue(Math.abs(card - 100000) <= 100000 - 5000);
    }

    @Test
    public void testOrderJoin() throws Exception {
        BufferPool.DEFAULT_PAGES = 1000;
        BufferPool.resetPageSize();
        CheckPoint.RATE = Integer.MAX_VALUE;
        Database.reset();

        // a è¡¨å…«åƒæ¡æ•°æ®ï¼Œä»Ž 1000 å¼€å§‹
        var a = TestUtil.createSimpleAndInsert(8000, "a", r -> {
            r.setField(0, new IntField(((int) r.getField(0).getObject()) + 1000));
            return r;
        });
        // b è¡¨ 100 æ¡æ•°æ®
        var b = TestUtil.createSimpleAndInsert(100, "b", null);
        // c è¡¨ 2000 æ¡æ•°æ®
        var c = TestUtil.createSimpleAndInsert(2000, "c", null);
        // d è¡¨ 5000 æ¡æ•°æ®ï¼Œä»Ž 8000 ç®—èµ·ï¼Œä¸é‡å¤
        var d = TestUtil.createSimpleAndInsert(5000, "d", r -> {
            r.setField(0, new IntField(((int) r.getField(0).getObject()) + 8000));
            return r;
        });


        // a.0 >= b.0 and a.0 = c.0 and b.0 < d.0 and c.0 = d.0
        LogicalJoinNode node1 = new LogicalJoinNode("a", "b", "x", "x", Predicate.Op.GREATER_THAN_OR_EQ);
        LogicalJoinNode node2 = new LogicalJoinNode("a", "c", "x", "x", Predicate.Op.EQUALS);
        LogicalJoinNode node3 = new LogicalJoinNode("b", "d", "x", "x", Predicate.Op.LESS_THAN);
        LogicalJoinNode node4 = new LogicalJoinNode("c", "d", "x", "x", Predicate.Op.EQUALS);

        LogicalPlan lp = new LogicalPlan();
        lp.setTableMap(Map.of("a", "a", "b", "b", "c", "c", "d", "d"));

        List<LogicalJoinNode> joins = List.of(node1, node2, node3, node4);

        List<LogicalJoinNode> orders = new JoinOptimizer(lp, joins).orderJoins(
                TableStateView.getInstance().getTableStateMap(Set.of("a", "b", "c", "d")),
                Map.of("a", 1.0, "b", 1.0, "c", 1.0, "d", 1.0)
        );
        Debug.log("æœ€ä¼˜å€¼å¹¶ä¸ç¡®å®šï¼Œä»–å–å†³äºŽå…·ä½“ä½¿ç”¨çš„ç®—æ³•");
        Debug.log("ä»ŽåŸºæ•°çœ‹ï¼Œæœ€ä¼˜å€¼ä¸º c = dã€d > bã€b <= aã€c = aï¼Œé¢„ä¼°å€¼ä¸ºï¼š");
        for (LogicalJoinNode order : orders) {
            System.out.println("order = " + order);
        }
        // æ— è®ºæ— ä½•ï¼Œä¸‹åˆ—è¿™ç§æƒ…å†µéƒ½æ˜¯æœ€ç³Ÿçš„é€‰æ‹©
        Assert.assertNotEquals(node2, orders.get(0));
        Assert.assertNotEquals(node4, orders.get(3));
    }
}

