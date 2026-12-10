package novadb.replication;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * æŠ•ç¥¨ RPC çš„è¯·æ±‚å‚æ•°
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoteRequest  implements Serializable {
    /**
     * å€™é€‰äººçš„ä»»æœŸ
     */
    private long term;

    /**
     * å€™é€‰äººçš„ ID
     */
    private String nodeId;

    /**
     * å€™é€‰äººæœ€æ–°æ—¥å¿—çš„ä¸‹æ ‡
     */
    private int lastLogIndex;

    /**
     * å€™é€‰äººæœ€æ–°æ—¥å¿—çš„ä»»æœŸ
     */
    private long lastLogTerm;
}

