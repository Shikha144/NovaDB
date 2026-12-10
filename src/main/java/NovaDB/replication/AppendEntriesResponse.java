package novadb.replication;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * è¿½åŠ æ—¥å¿—è¯·æ±‚çš„å“åº”
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppendEntriesResponse implements Serializable {
    /**
     * å½“å‰ä»»æœŸ
     */
    private long term;

    /**
     * èŠ‚ç‚¹ ID
     */
    private String nodeId;

    /**
     * æ˜¯å¦æˆåŠŸ
     */
    private boolean success;
}

