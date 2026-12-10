package novadb.optimizer;

import novadb.common.Pair;
import novadb.execution.Predicate;
import novadb.storage.Field;
import novadb.storage.IntField;

import java.util.ArrayList;
import java.util.List;

/**
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public class IntHistogram implements Histogram {

    private volatile int sum;
    private final double width;
    private final int max; // å³ä¾§å¼€åŒºé—´
    private final int min;
    private final int[] buckets;

    /**
     * åˆ›å»ºä¸€ä¸ªæ–°çš„ IntHistogramã€‚
     * <p>
     * æ­¤ IntHistogram åº”ç»´æŠ¤å®ƒæŽ¥æ”¶åˆ°çš„æ•´æ•°å€¼çš„ç›´æ–¹å›¾ã€‚å®ƒåº”è¯¥å°†ç›´æ–¹å›¾åˆ†æˆâ€œæ¡¶â€æ¡¶ã€‚
     * <p>
     * æ­£åœ¨ç»˜åˆ¶ç›´æ–¹å›¾çš„å€¼å°†é€šè¿‡â€œaddValue()â€å‡½æ•°ä¸€æ¬¡ä¸€ä¸ªåœ°æä¾›ã€‚
     * <p>
     * æ‚¨çš„å®žçŽ°åº”è¯¥ä½¿ç”¨ç©ºé—´å¹¶å…·æœ‰ç›¸å¯¹äºŽè¢«ç›´æ–¹å›¾åŒ–çš„å€¼çš„æ•°é‡è€Œè¨€éƒ½æ˜¯æ’å®šçš„æ‰§è¡Œæ—¶é—´ã€‚ä¾‹å¦‚ï¼Œæ‚¨ä¸åº”è¯¥ç®€å•åœ°å°†çœ‹åˆ°çš„æ¯ä¸ªå€¼å­˜å‚¨åœ¨æŽ’åºåˆ—è¡¨ä¸­ã€‚
     *
     * @param buckets å°†è¾“å…¥å€¼æ‹†åˆ†æˆçš„æ¡¶æ•°ã€‚
     * @param min     å°†ä¼ é€’ç»™æ­¤ç±»ä»¥è¿›è¡Œç›´æ–¹å›¾ç»˜åˆ¶çš„æœ€å°æ•´æ•°å€¼
     * @param max     å°†ä¼ é€’ç»™æ­¤ç±»ä»¥è¿›è¡Œç›´æ–¹å›¾ç»˜åˆ¶çš„æœ€å¤§æ•´æ•°å€¼
     */
    public IntHistogram(int buckets, int min, int max) {
        this.buckets = new int[Math.min(buckets, max - min)];
        this.min = min;
        this.max = max + 1;     // å³åŒºé—´å¼€æ”¾
        this.width = Math.max(1.0, (this.max - this.min) / (buckets * 1.0F));
    }

    /**
     * æ ¹æ®å€¼èŽ·å–å¯¹åº”çš„é€šï¼Œä¸€ä¸ªæ¡¶æ€»æ˜¯å·¦é—­å³å¼€çš„
     *
     * @param v å€¼
     * @return æ¡¶çš„ä¸‹æ ‡
     */
    private int getBucketIndex(int v) {
        int index = (int) ((v - min) / width);
        // ç”±äºŽä½¿ç”¨ double ä½œä¸ºæ¡¶å®½ï¼Œå¯èƒ½å­˜åœ¨ç²¾åº¦é—®é¢˜
        return Math.min(this.buckets.length - 1, Math.max(0, index));
    }

    @Override
    public void addValue(Field field) {
        int v = (int) field.getObject();
        if (v >= min && v < max) {
            this.buckets[getBucketIndex(v)]++;
            sum++;
        } else {
            addValue(new IntField(v >= max ? max - 1 : min));
        }
    }

    @Override
    public void deleteValue(Field field) {
        int v = (int) field.getObject();
        if (v >= min && v < max) {
            this.buckets[getBucketIndex(v)]--;
            sum--;
        } else {
            deleteValue(new IntField(v >= max ? max - 1 : min));
        }
    }

    @Override
    public double estimateSelectivity(Predicate.Op op, Field operand) {
        int v = (int) operand.getObject();
        switch (op) {
            case EQUALS -> {
                if (v < min || v >= max) {
                    return 0.0;
                }
                return (this.buckets[getBucketIndex(v)] / this.width) / this.sum;
            }
            case LESS_THAN -> {
                if (v < min || v >= max) {
                    return v < min ? 0.0 : 1.0;
                }
                int lessThanNums = 0;
                int bucketIndex = getBucketIndex(v);
                for (int i = 0; i < bucketIndex; i++) {
                    lessThanNums += buckets[i];
                }
                double leftBound = (bucketIndex) * width + min, proportion = (v - leftBound) / width;
                return (lessThanNums + proportion * buckets[bucketIndex]) / this.sum;
            }
            case LESS_THAN_OR_EQ -> {
                return estimateSelectivity(Predicate.Op.LESS_THAN, operand) + estimateSelectivity(Predicate.Op.EQUALS, operand);
            }
            case GREATER_THAN -> {
                return 1 - estimateSelectivity(Predicate.Op.LESS_THAN_OR_EQ, operand);
            }
            case GREATER_THAN_OR_EQ -> {
                return 1 - estimateSelectivity(Predicate.Op.LESS_THAN, operand);
            }
            case NOT_EQUALS -> {
                return 1 - estimateSelectivity(Predicate.Op.EQUALS, operand);
            }
        }
        throw new RuntimeException();
    }

    @Override
    public List<Pair<Field, Integer>> getHistogramPair() {
        List<Pair<Field, Integer>> pairs = new ArrayList<>();
        for (int i = 0; i < this.buckets.length; i++) {
            int avg = (int) (((width * i + min) + (width * i + min + width)) / 2);
            pairs.add(Pair.create(new IntField(avg), buckets[i]));
        }
        return pairs;
    }
}

