package novadb.replication;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * è¿½åŠ æ—¥å¿—è¯·æ±‚
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppendEntriesRequest implements Serializable {
    /**
     * é¢†å¯¼äººçš„ä»»æœŸ
     */
    private long term;

    /**
     * é¢†å¯¼äººçš„ ID
     */
    private String nodeId;

    /**
     * å‰ä¸€ä¸ªæ—¥å¿—çš„ç´¢å¼•ä¸‹æ ‡
     */
    private int prevLogIndex = -1;

    /**
     * å‰ä¸€ä¸ªæ—¥å¿—äº§ç”Ÿæ—¶é¢†å¯¼äººçš„ä»»æœŸ
     */
    private long prevLogTerm;

    /**
     * é¢†å¯¼äººå½“å‰çš„æäº¤ç´¢å¼•
     */
    private long leaderCommitIndex;

    /**
     * å¾…åŒæ­¥çš„æ—¥å¿—
     */
    List<LogEntry> entries;
}

