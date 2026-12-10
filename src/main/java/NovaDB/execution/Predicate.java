package novadb.execution;

import novadb.storage.Field;
import novadb.storage.Record;
import lombok.Getter;

import java.io.Serializable;
import java.util.Map;

/**
 * è°“è¯å°†å…ƒç»„ä¸ŽæŒ‡å®šçš„å­—æ®µå€¼è¿›è¡Œæ¯”è¾ƒã€‚
 *
 * @Author happysnaker
 * @Date 2022/11/16
 * @Email happysnaker@foxmail.com
 */
public record Predicate(@Getter int field, @Getter novadb.execution.Predicate.Op op,
                        @Getter Field operand) implements Serializable {
    /**
     * å­˜å‚¨å­—ç¬¦ä¸²åˆ° Op çš„æ˜ å°„
     */
    public final static Map<String, Op> OP_MAP = Map.of(
            "=", Op.EQUALS,
            ">", Op.GREATER_THAN,
            ">=", Op.GREATER_THAN_OR_EQ,
            "<", Op.LESS_THAN,
            "<=", Op.LESS_THAN_OR_EQ,
            "!=", Op.NOT_EQUALS,
            "<>", Op.NOT_EQUALS,
            "LIKE", Op.LIKE
    );

    /**
     * Field.compare ä¸­ç”¨äºŽè¿”å›žç çš„å¸¸é‡
     */
    public enum Op implements Serializable {
        EQUALS, GREATER_THAN, LESS_THAN, LESS_THAN_OR_EQ, GREATER_THAN_OR_EQ, LIKE, NOT_EQUALS;

        public String toString() {
            for (Map.Entry<String, Op> it : OP_MAP.entrySet()) {
                if (this == it.getValue()) {
                    return it.getKey();
                }
            }
            throw new IllegalStateException("impossible to reach here");
        }

        /**
         * è¿”å›žè°ƒæ¢ä¸¤è¾¹å­—æ®µåŽçš„æ“ä½œç¬¦
         */
        public Op getReverseOp() {
            return switch (this) {
                case GREATER_THAN -> LESS_THAN_OR_EQ;
                case GREATER_THAN_OR_EQ -> LESS_THAN;
                case EQUALS, LIKE, NOT_EQUALS -> this;
                case LESS_THAN -> GREATER_THAN_OR_EQ;
                case LESS_THAN_OR_EQ -> GREATER_THAN;
            };
        }
    }

    /**
     * æž„é€ å‡½æ•°ã€‚ç¤ºä¾‹ï¼š
     * <P>ä¾‹å¦‚å¯¹äºŽ SQL SELECT * FROM t WHERE x >= 2 è€Œè¨€ï¼Œ
     * x æ˜¯å¾…æ¯”è¾ƒçš„å­—æ®µï¼Œ>= æ˜¯æ“ä½œç¬¦ï¼Œ2 æ˜¯ operand æ“ä½œæ•°</P>
     * <P>åœ¨ {@link #filter(Record)} ä¸­ï¼Œä¼šä¼ å…¥ä¸€ä¸ªè®°å½•è¿›è¡Œé¢„è¨€ï¼Œä¾‹å¦‚å¦‚æžœè®°å½•çš„ x = 3ï¼Œé‚£ä¹ˆè¿”å›žçœŸ</P>
     *
     * @param field   ä¼ é€’ç»™è¦æ¯”è¾ƒçš„å…ƒç»„çš„å­—æ®µä¸‹æ ‡ã€‚
     * @param op      ç”¨äºŽæ¯”è¾ƒçš„æ“ä½œ
     * @param operand æ“ä½œæ•°
     */
    public Predicate {
    }

    /**
     * è¿ç”¨è¿ç®—ç¬¦è¿›è¡Œè¿‡æ»¤ï¼Œå¦‚æžœè®°å½•æ»¡è¶³è°“è¯ï¼Œåˆ™ä¸ºçœŸ
     */
    public boolean filter(Record record) {
        return record.getField(field).compare(op, operand);
    }
}
