package novadb.common;

import novadb.common.ByteArray;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * <p>æ­¤ç±»æä¾›å˜é•¿çš„ ByteArray å®žçŽ°ï¼Œæ­¤ç±»æ”¯æŒè°ƒç”¨ <strong>write</strong> æ–¹æ³•åŠ¨æ€çš„æ·»åŠ æ•°æ®ï¼Œæ•°ç»„çš„é•¿åº¦ä¼šè‡ªåŠ¨æ‰©å®¹</p>
 * <br>
 * ä¸è¿‡ï¼Œè¿™æœ‰ä¸€äº›é™åˆ¶ï¼š
 * <ul>
 *     <li>è°ƒç”¨ <strong>update</strong> æ–¹æ³•åœ¨æ•°ç»„é•¿åº¦å¤–æ›´æ–°æ•°æ®å°†ä¼šå¯¼è‡´é”™è¯¯ï¼Œè€Œä¸ä¼šå¼•èµ·æ‰©å®¹</li>
 *     <li>è°ƒç”¨ {@link #getByteArray()} çš„ç»“æžœæ˜¯æœªå®šä¹‰çš„ï¼Œæ•°ç»„å¯èƒ½æˆ–ç”±äºŽæ‰©å®¹è€Œå‘ç”Ÿå˜åŒ–ï¼Œè¿™æ„å‘³ç€å…±äº«æ•°ç»„å¯èƒ½å¹¶ä¸é€‚ç”¨</li>
 * </ul>
 * æ­¤ç±»çš„ç”¨é€”åœ¨äºŽï¼Œ<strong>åœ¨åºåˆ—å·å†™å…¥ç£ç›˜æ—¶ï¼Œå®ƒå¯èƒ½éžå¸¸æ–¹ä¾¿ï¼Œå› ä¸ºæ— éœ€æå‰è®¡ç®—æ•°ç»„çš„å¤§å°</strong>
 * @author Happysnaker
 * @Date 2022/5/12
 * @Email happysnaker@foxmail.com
 */
public class ByteList extends ByteArray {
    private int capacity;

    public ByteList(int capacity) {
        super(new byte[capacity], 0, 0);
        this.capacity = capacity;
    }

    public ByteList() {
        this(16);
    }

    @Override
    public ByteArray writeByteArray(ByteArray array) {
        // é¡ºåºå†™å…¥ï¼Œå®žé™…çš„é•¿åº¦å¢žåŠ 
        super.length += array.length();
        // éœ€è¦æ‰©å®¹
        if (super.length > this.capacity) {
            int newCap = Math.max(this.capacity << 1, super.length);
            super.byteArray = Arrays.copyOf(super.byteArray, newCap);
            this.capacity = newCap;
        }
        return super.writeByteArray(array);
    }
}

