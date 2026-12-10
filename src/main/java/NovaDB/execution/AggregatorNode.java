package novadb.execution;

import novadb.storage.TableDesc;
import novadb.storage.Type;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.io.Serializable;
import java.util.Map;

/**
 * èšåˆå™¨
 *
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AggregatorNode {
    /**
     * èšåˆå­—æ®µåç§°ï¼Œa.x å½¢å¼
     */
    String aggregateFieldName;
    /**
     * èšåˆå­—æ®µä¸‹æ ‡ï¼Œåœ¨è¡¨è¿žæŽ¥ä¹‹å‰ï¼Œè¿™ä¸ªä¸‹æ ‡å¯èƒ½æ˜¯ä¸ç¡®å®šçš„ï¼Œä»–å¿…é¡»è¦æ ¹æ® aggregateFieldName å­—æ®µç¡®å®š
     */
    int aggregateField;
    /**
     * èšåˆè¿ç®—ç¬¦
     */
    Op op;

    // for test
    public AggregatorNode(int aggregateField, Op op) {
        this.aggregateField = aggregateField;
        this.op = op;
    }

    public AggregatorNode(String aggregateFieldName, Op op) {
        this.aggregateFieldName = aggregateFieldName;
        this.op = op;
    }

    public String toString(TableDesc tableDesc) {
        return String.format("%s(%s)", op.toString(), tableDesc.getFieldName(aggregateField));
    }

    public Type getType(TableDesc tableDesc) {
        if (op == Op.AVG)
            return Type.DOUBLE_TYPE;
        if (op == Op.COUNT)
            return Type.INT_TYPE;
        return tableDesc.getFieldType(aggregateField);
    }

    public static Map<String, Op> OP_MAP = Map.of(
            "MIN", Op.MIN,
            "MAX", Op.MAX,
            "SUM", Op.SUM,
            "AVG", Op.AVG,
            "COUNT", Op.COUNT
    );

    /**
     * èšåˆè¿ç®—ç¬¦
     */
    public enum Op implements Serializable {
        MIN, MAX, SUM, AVG, COUNT;

        public String toString() {
            for (Map.Entry<String, Op> it : OP_MAP.entrySet()) {
                if (this == it.getValue()) {
                    return it.getKey();
                }
            }
            throw new IllegalStateException("impossible to reach here");
        }
    }
}

