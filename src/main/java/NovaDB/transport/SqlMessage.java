package novadb;

import lombok.*;

import java.io.Serializable;

/**
 * @author Happysnaker
 * @description
 * @date 2022/5/16
 * @email happysnaker@foxmail.com
 */
@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SqlMessage implements Serializable {
    /**
     * å®¢æˆ·ç«¯æ‰§è¡Œæ—¶çš„äº‹åŠ¡ IDï¼Œå½“ ID ä¸º 0 æ—¶è¡¨ç¤ºæœªå¼€å¯äº‹åŠ¡
     */
    private long xid = -1;

    /**
     * å®¢æˆ·ç«¯æ‰§è¡Œçš„ sql è¯­å¥ï¼ŒæœåŠ¡å™¨å“åº”çš„æ•°æ®ï¼ˆå‰ææ˜¯æ²¡æœ‰é”™è¯¯ï¼‰
     */
    private String message = "ok";

    /**
     * æœåŠ¡å™¨å¯èƒ½å“åº”çš„é”™è¯¯ä¿¡æ¯ï¼Œå¦‚æžœä¸º null åˆ™ä»£è¡¨æ²¡æœ‰é”™è¯¯å‘ç”Ÿ
     */
    private String error;

    /**
     * å“åº”çš„è®°å½•æ•°ç›®
     */
    private int numRows;

    /**
     * æ‰§è¡Œç”¨æ—¶
     */
    private long executionTime;

    /**
     * æœåŠ¡å™¨ ID
     */
    private String serverId;
}

