package novadb.storage;

import novadb.common.ByteArray;
import novadb.execution.Predicate;

/**
 * @Author happysnaker
 * @Date 2022/11/16
 * @Email happysnaker@foxmail.com
 */
public record DoubleField(double value) implements Field {


    public Object getObject() {
        return value;
    }


    @Override
    public ByteArray serialized() {
        return new ByteArray(value);
    }

    /**
     * å°†æŒ‡å®šå­—æ®µä¸Žæ­¤å­—æ®µçš„å€¼è¿›è¡Œæ¯”è¾ƒã€‚è¿”å›žè¯­ä¹‰ç”± Field.compare æŒ‡å®š
     *
     * @see Field#compare
     */
    public boolean compare(Predicate.Op op, Field val) {
        if (val instanceof IntField) {
            val = new DoubleField((double) val.getObject());
        }
        DoubleField otherVal = (DoubleField) val;

        return switch (op) {
            case EQUALS, LIKE -> value == otherVal.value;
            case NOT_EQUALS -> value != otherVal.value;
            case GREATER_THAN -> value > otherVal.value;
            case GREATER_THAN_OR_EQ -> value >= otherVal.value;
            case LESS_THAN -> value < otherVal.value;
            case LESS_THAN_OR_EQ -> value <= otherVal.value;
        };
    }

    /**
     * è¿”å›žæ­¤å­—æ®µçš„ç±»åž‹ã€‚
     *
     * @return Type.DOUBLE_TYPE
     */
    public Type getType() {
        return Type.DOUBLE_TYPE;
    }
}

