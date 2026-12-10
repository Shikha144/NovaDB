package novadb.replication;

import novadb.common.DbSerializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * é¢†å¯¼äººè¦æ±‚ä»ŽèŠ‚ç‚¹æäº¤çš„è¯·æ±‚ï¼Œæ­¤è¯·æ±‚æ˜¯å¼‚æ­¥çš„ï¼Œé¢†å¯¼äººä¸ä¼šå…³å¿ƒä»ŽèŠ‚ç‚¹çš„å“åº”
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommitRequest implements Serializable {
    /**
     * é¢†å¯¼äººçš„ä»»æœŸ
     */
    private long term;

    /**
     * é¢†å¯¼äººçš„ ID
     */
    private String nodeId;


    /**
     * è¦æ±‚æäº¤çš„æ—¥å¿—ç´¢å¼•
     */
    private long leaderCommitIndex;

    /**
     * ä¸‹æ ‡ {@link #leaderCommitIndex} å¤„æ—¥å¿—çš„ä»»æœŸï¼Œç†è®ºä¸Šè¯´ï¼Œè¿™ä¸ªä»»æœŸæ€»æ˜¯ç­‰äºŽ Leader ä»»æœŸ
     */
    private long commitIndexLogTerm;
}

