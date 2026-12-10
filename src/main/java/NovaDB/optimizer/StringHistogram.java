package novadb.optimizer;

import novadb.common.Pair;
import novadb.execution.Predicate;
import novadb.storage.DoubleField;
import novadb.storage.Field;
import novadb.storage.IntField;
import novadb.storage.StringField;

import java.util.List;

/**
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public class StringHistogram implements Histogram {

    private final IntHistogram histogram;

    /**
     * ä½¿ç”¨æŒ‡å®šæ•°é‡çš„æ¡¶åˆ›å»ºä¸€ä¸ªæ–°çš„ StringHistogramã€‚
     * <p>
     * æˆ‘ä»¬çš„å®žçŽ°æ˜¯æ ¹æ® IntHistogram ç¼–å†™çš„ï¼Œæ–¹æ³•æ˜¯å°†æ¯ä¸ª String è½¬æ¢ä¸ºæ•´æ•°ã€‚
     *
     * @param buckets æ¡¶çš„æ•°é‡
     */
    public StringHistogram(int buckets) {
        histogram = new IntHistogram(buckets, minVal(), maxVal());
    }


    private static String intToString(int v) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            int c = ((v) >> (i * 8)) & (0xFF);
            if (c == 0) {
                break;
            }
            sb.append((char) c);
        }
        return sb.reverse().toString();
    }


    /**
     * å°†å­—ç¬¦ä¸²è½¬æ¢ä¸ºæ•´æ•°ï¼Œå¦‚æžœè¿”å›žå€¼(s1) < è¿”å›žå€¼(s2)ï¼Œåˆ™s1 < s2
     */
    private static int stringToInt(String s) {
        int i;
        int v = 0;
        for (i = 3; i >= 0; i--) {
            if (s.length() > 3 - i) {
                int ci = s.charAt(3 - i);
                v += (ci) << (i * 8);
            }
        }

        // XXX: hack to avoid getting wrong results for
        // strings which don't output in the range min to max
        if (!(s.equals("") || s.equals("zzzz"))) {
            if (v < minVal()) {
                v = minVal();
            }

            if (v > maxVal()) {
                v = maxVal();
            }
        }

        return v;
    }

    /**
     * @return ç›´æ–¹å›¾ç´¢å¼•çš„æœ€å¤§å€¼
     */
    static int maxVal() {
        return stringToInt("zzzz");
    }

    /**
     * @return ç›´æ–¹å›¾ç´¢å¼•çš„æœ€å°å€¼
     */
    static int minVal() {
        return stringToInt("");
    }

    @Override
    public void addValue(Field field) {
        int v = stringToInt((String) field.getObject());
        histogram.addValue(new IntField(v));
    }

    @Override
    public void deleteValue(Field field) {
        int v = stringToInt((String) field.getObject());
        histogram.deleteValue(new IntField(v));
    }

    @Override
    public double estimateSelectivity(Predicate.Op op, Field operand) {
        int v = stringToInt((String) operand.getObject());
        return histogram.estimateSelectivity(op, new IntField(v));
    }


    @Override
    public List<Pair<Field, Integer>> getHistogramPair() {
        return histogram.getHistogramPair()
                .stream()
                .peek(p -> p.setKey(new StringField(intToString((int) p.getKey().getObject()))))
                .toList();
    }
}

