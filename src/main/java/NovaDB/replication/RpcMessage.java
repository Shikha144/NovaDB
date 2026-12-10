package novadb.replication;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Raft é›†ç¾¤é—´æ¶ˆæ¯ä¼ é€’çš„è½½ä½“
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Data
public class RpcMessage implements Serializable {
    /**
     * æ ‡è¯†æ­¤æ¶ˆæ¯ä¸ºæ—¥å¿—è¿½åŠ  RPC è°ƒç”¨
     */
    public static final int APPEND_LOG_MESSAGE = 1;
    /**
     * æ ‡è¯†æ­¤æ¶ˆæ¯ä¸ºè¯·æ±‚æäº¤è°ƒç”¨
     */
    public static final int REQUEST_COMMIT_MESSAGE = 2;
    /**
     * æ ‡è¯†æ­¤æ¶ˆæ¯ä¸ºè¯·æ±‚æŠ•ç¥¨è°ƒç”¨
     */
    public static final int REQUEST_VOTE_MESSAGE = 3;

    /**
     * æ¶ˆæ¯ç±»åž‹
     */
    private int messageType;

    /**
     * æ¶ˆæ¯ IDï¼Œå”¯ä¸€æ ‡è¯†ä¸€æ¡æ¶ˆæ¯
     */
    private long id;

    /**
     * æ¶ˆæ¯ä¸»ä½“
     */
    private Object body;
}














