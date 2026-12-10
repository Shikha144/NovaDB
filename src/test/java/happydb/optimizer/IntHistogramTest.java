package novadb.optimizer;

import novadb.TestBase;
import novadb.common.Debug;
import novadb.common.Pair;
import novadb.execution.Predicate;
import novadb.execution.Predicate.Op;
import novadb.storage.Field;
import novadb.storage.IntField;
import org.junit.Assert;
import org.junit.Test;

/**
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public class IntHistogramTest extends TestBase {


    @Test
    public void orderOfGrowthTest() {
        // ä¸è¦ä¸ºè¿™ä¸ªæµ‹è¯•è¶…æ—¶è€Œçƒ¦æ¼ã€‚ä¸ŽæŸäº›ä½Žæ•ˆç®—æ³•ç›¸æ¯”ï¼Œæ‰“å°è°ƒè¯•è¯­å¥éœ€è¦ >> æ—¶é—´ã€‚
        IntHistogram h = new IntHistogram(10000, 0, 100);

        // ä¸ºç›´æ–¹å›¾æä¾›æ¯”æˆ‘ä»¬çš„ 128mb åˆ†é…å †ï¼ˆ4 å­—èŠ‚æ•´æ•°ï¼‰æ›´å¤šçš„æ•´æ•°å¦‚æžœå¤±è´¥ï¼Œæœ‰äººå­˜å‚¨æ¯ä¸ªå€¼......
        for (int c = 0; c < 33554432; c++) {
            h.addValue(new IntField((c * 23) % 101));
        }

        // å°è¯•æ‰“å°å‡ºæ‰€æœ‰å€¼ï¼›ç¡®ä¿â€œestimateSelectivity()â€å¯¼è‡´ä»»ä½•é—®é¢˜
        double selectivity = 0.0;
        for (int c = 0; c < 101; c++) {
            selectivity += h.estimateSelectivity(Predicate.Op.EQUALS, new IntField(c));
        }
        Debug.log(selectivity);
        Assert.assertTrue(selectivity > 0.99);
    }


    @Test
    public void negativeRangeTest() {
        IntHistogram h = new IntHistogram(10, -60, -10);

        for (int c = -60; c <= -10; c++) {
            h.addValue(new IntField(c));
            h.estimateSelectivity(Predicate.Op.EQUALS, new IntField(c));
        }

        Assert.assertTrue(h.estimateSelectivity(Op.EQUALS, new IntField(-33)) < 0.3);
        Assert.assertTrue(h.estimateSelectivity(Op.EQUALS, new IntField(-33)) > 0.001);
    }


    @Test
    public void opEqualsTest() {
        IntHistogram h = new IntHistogram(10, 1, 10);

        // Set some values
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));

        // This really should return "1.0"; but,
        // be conservative in case of alternate implementations
        Assert.assertTrue(h.estimateSelectivity(Op.EQUALS, new IntField(3)) > 0.8);
        Assert.assertTrue(h.estimateSelectivity(Op.EQUALS, new IntField(8)) < 0.001);
    }

    @Test
    public void opGreaterThanTest() {
        IntHistogram h = new IntHistogram(10, 1, 10);

        // Set some values
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(1));
        h.addValue(new IntField(10));

        // Be conservative in case of alternate implementations
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN, new IntField(-1)) > 0.999);
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN, new IntField(2)) > 0.6);
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN, new IntField(4)) < 0.4);
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN, new IntField(12)) < 0.001);
    }

    /**
     * Make sure that LESS_THAN binning does something reasonable.
     */
    @Test
    public void opLessThanTest() {
        IntHistogram h = new IntHistogram(10, 1, 10);

        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(1));
        h.addValue(new IntField(10));

        // Be conservative in case of alternate implementations
        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN, new IntField(-1)) < 0.001);
        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN, new IntField(2)) < 0.4);
        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN, new IntField(4)) > 0.6);
        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN, new IntField(12)) > 0.999);
    }

    /**
     * Make sure that GREATER_THAN_OR_EQ binning does something reasonable.
     */
    @Test
    public void opGreaterThanOrEqualsTest() {
        IntHistogram h = new IntHistogram(10, 1, 10);

        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(1));
        h.addValue(new IntField(10));

        // Be conservative in case of alternate implementations
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN_OR_EQ, new IntField(-1)) > 0.999);
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN_OR_EQ, new IntField(2)) > 0.6);
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN_OR_EQ, new IntField(3)) > 0.6);
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN_OR_EQ, new IntField(4)) < 0.5);
        Assert.assertTrue(h.estimateSelectivity(Op.GREATER_THAN_OR_EQ, new IntField(12)) < 0.001);
    }

    @Test
    public void opLessThanOrEqualsTest() {
        IntHistogram h = new IntHistogram(10, 1, 10);

        // Set some values
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(1));
        h.addValue(new IntField(10));

        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN_OR_EQ, new IntField(-1)) < 0.001);
        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN_OR_EQ, new IntField(2)) < 0.4);
        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN_OR_EQ, new IntField(3)) > 0.45);
        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN_OR_EQ, new IntField(4)) > 0.6);
        Assert.assertTrue(h.estimateSelectivity(Op.LESS_THAN_OR_EQ, new IntField(12)) > 0.999);
    }

    /**
     * è¿™ä¸ªæµ‹è¯•å°†æ‰“å°ç›´æ–¹å›¾å¯¹
     */
    @Test
    public void testGetHistogramPair() {
        IntHistogram h = new IntHistogram(10, -10, 10);

        // Set some values
        h.addValue(new IntField(1));
        h.addValue(new IntField(-2));
        h.addValue(new IntField(-7));
        h.addValue(new IntField(-8));
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(10));

        int sum = 0;
        for (Pair<Field, Integer> p : h.getHistogramPair()) {
            Debug.log(p);
            sum += p.val;
        }
        Assert.assertEquals(8, sum);
    }


    @Test
    public void opNotEqualsTest() {
        IntHistogram h = new IntHistogram(10, 1, 10);

        // Set some values
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));
        h.addValue(new IntField(3));

        // Be conservative in case of alternate implementations
        Assert.assertTrue(h.estimateSelectivity(Op.NOT_EQUALS, new IntField(3)) < 0.001);
        Assert.assertTrue(h.estimateSelectivity(Op.NOT_EQUALS, new IntField(8)) > 0.01);
    }
}

