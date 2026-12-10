package novadb.storage;

import novadb.common.ByteArray;
import novadb.common.ByteList;
import novadb.execution.Predicate;
import lombok.Getter;

import java.nio.charset.StandardCharsets;

import static novadb.storage.Type.STRING_LEN;

/**
 * @Author happysnaker
 * @Date 2022/11/16
 * @Email happysnaker@foxmail.com
 */

public record StringField(String value) implements Field {
    public StringField(String value) {
        if (value.getBytes(StandardCharsets.UTF_8).length > STRING_LEN)
            throw new IllegalArgumentException("å­—ç¬¦ä¸²é•¿åº¦è¶…å‡ºé™åˆ¶");
        this.value = value;
    }

    @Override
    public Object getObject() {
        return value;
    }


    @Override
    public ByteArray serialized() {
        ByteArray byteAr = ByteArray.allocate(getType().getLen());
        byteAr.writeInt(value.getBytes(StandardCharsets.UTF_8).length);
        byteAr.writeString(value);
        return byteAr;
    }

    /**
     * å°†æŒ‡å®šå­—æ®µä¸Žæ­¤å­—æ®µçš„å€¼è¿›è¡Œæ¯”è¾ƒã€‚è¿”å›žè¯­ä¹‰ç”± Field.compare æŒ‡å®š
     *
     * @see Field#compare
     */
    public boolean compare(Predicate.Op op, Field val) {

        StringField otherVal = (StringField) val;

        int cmpVal = value.compareTo(otherVal.value);

        return switch (op) {
            case EQUALS -> cmpVal == 0;
            case NOT_EQUALS -> cmpVal != 0;
            case GREATER_THAN -> cmpVal > 0;
            case GREATER_THAN_OR_EQ -> cmpVal >= 0;
            case LESS_THAN -> cmpVal < 0;
            case LESS_THAN_OR_EQ -> cmpVal <= 0;
            case LIKE -> value.contains(otherVal.value);
        };

    }

    /**
     * @return è¯¥å­—æ®µçš„ç±»åž‹
     */
    public Type getType() {
        return Type.STRING_TYPE;
    }
}


