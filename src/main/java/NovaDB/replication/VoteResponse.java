package novadb.replication;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoteResponse implements Serializable {
    /**
     * å½“å‰ä»»æœŸ
     */
    private long term;

    /**
     * èŠ‚ç‚¹ ID
     */
    private String nodeId;

    /**
     * æ ‡è¯†æ˜¯å¦èµ¢å¾—æŠ•ç¥¨
     */
    private boolean success;
}

