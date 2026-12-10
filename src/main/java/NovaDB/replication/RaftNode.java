package novadb.replication;

import novadb.common.Database;
import novadb.common.Debug;
import novadb.common.Pair;
import novadb.exception.DbException;
import lombok.Getter;

import java.io.IOException;

/**
 * RaftNode ä»£è¡¨ Raft é›†ç¾¤ä¸­çš„å…·ä½“çš„èŠ‚ç‚¹
 *
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
public abstract class RaftNode {
    /**
     * èŠ‚ç‚¹ IDï¼Œä»¥ "host:port" å½¢å¼å”¯ä¸€æ ‡è¯†
     */
    @Getter
    protected final String nodeId;
    /**
     * èŠ‚ç‚¹ä»»æœŸï¼Œæ¯ä¸ªèŠ‚ç‚¹åœ¨ä¸åˆ·æ–°çŠ¶æ€çš„æƒ…å†µä¸‹æœ€å¤šä¸€ä¸ªä»»æœŸ
     */
    @Getter
    protected final long term;
    /**
     * èŠ‚ç‚¹å½“å‰çŠ¶æ€
     */
    @Getter
    protected final NodeStatus status;
    /**
     * èŠ‚ç‚¹çš„é€‰ç¥¨
     */
    @Getter
    protected String voteFor;

    protected final RaftLogManager lm;

    @Getter
    protected final RpcClientHandler client;

    public RaftNode(String nodeId, long term, NodeStatus status, String voteFor) {
        this.nodeId = nodeId;
        this.term = term;
        this.status = status;
        this.voteFor = voteFor;
        this.lm = Database.getRaftLogManager();
        this.client = RpcClientHandler.getRpcClientHandler();
    }


    /**
     * æŽ¥å—ä¸»èŠ‚ç‚¹çš„åŒæ­¥æ—¥å¿—è¯·æ±‚
     * <ul>
     * <li>å¦‚æžœå¯¹æ–¹ä»»æœŸå°äºŽæŽ¥æ”¶è€…å½“å‰ä»»æœŸï¼Œè¿”å›žå‡ï¼Œå¹¶å‘ŠçŸ¥é¢†å¯¼äººå½“å‰çš„ä»»æœŸï¼Œè®©é¢†å¯¼äººè½¬ä¸º Followerã€‚</li>
     * <li>å¦‚æžœå¯¹æ–¹ä»»æœŸå¤§äºŽè‡ªèº«ï¼Œæˆ–è€…è‡ªèº«ä¸æ˜¯ Follower(ä»»æœŸç­‰äºŽè‡ªå·±)ï¼Œåˆ™è½¬ä¸º Follower è¿½éšå¯¹æ–¹ï¼Œé‡è¯•æ–¹æ³•ã€‚</li>
     * <li>å¦‚æžœè‡ªèº« prevLogIndex å¤„çš„ Log çš„ä»»æœŸä¸Žå¯¹æ–¹å‘é€è¿‡æ¥çš„ä¸ç¬¦åˆï¼Œè¿”å›žå‡ã€‚</li>
     * <li>å‘ RaftLogManager ä¸­é¡ºåºè¿½åŠ æ—¥å¿—ï¼Œå¦‚æžœ RaftLogManager ä¸­æŸæ¡æ—¥å¿—ä¸Ž Leader å‘é€çš„æ—¥å¿—çš„ä»»æœŸä¸ç¬¦åˆï¼Œåˆ™ä¸¢å¼ƒæ­¤æ¡æ—¥å¿—åŠä¹‹åŽçš„æ—¥å¿—ï¼Œä»¥ Leader å‘é€è¿‡æ¥çš„æ—¥å¿—è¦†ç›–ã€‚è¿”å›žçœŸã€‚</li>
     * <li>å¦‚æžœå¯¹æ–¹çš„ commitIndex å¤§äºŽè‡ªèº«çš„ commitIndexï¼Œåˆ™æ›´æ–°è‡ªèº« commitIndex ä¸º <code>Math.min(leaderCommitIndex, maxIndex)</code>ï¼ŒåŒæ—¶é€’å¢ž lastApplied å¹¶å°†æ—¥å¿—åº”ç”¨åˆ°çŠ¶æ€æœºä¸­ã€‚</li>
     * <li>é‡ç½®è®¡æ—¶å™¨ã€‚é‡ç½®è®¡æ—¶å™¨å¯ä»¥ä½¿ç”¨ä¸€ä¸ªç®€å•çš„æ–¹æ³•ï¼Œå³åˆ·æ–°çŠ¶æ€ä¸º Followerã€‚</li>
     * </ul>
     *
     * @param request è¯·æ±‚
     * @return ç­”å¤
     */
    public synchronized AppendEntriesResponse appendLogEntries(AppendEntriesRequest request) throws DbException, IOException {
        if (request.getTerm() < this.term) {
            return new AppendEntriesResponse(term, getNodeId(), false);
        }
        if (request.getEntries() == null) {
            // å¿ƒè·³
            RaftConfig.flushStatus(this, NodeStatus.FOLLOWER, request.getTerm(), request.getNodeId());
            return new AppendEntriesResponse(term, getNodeId(), true);
        }
        // æ—¥å¿—éžç©ºï¼Œéœ€è¦è¿›è¡Œæ—¥å¿—åŒæ­¥
        if (status != NodeStatus.FOLLOWER || request.getTerm() > this.term) {
            return (AppendEntriesResponse) RaftConfig.flushStatus(this, NodeStatus.FOLLOWER, request.getTerm(),
                    request.getNodeId(), node -> {
                        try {
                            return node.appendLogEntries(request);
                        } catch (DbException | IOException e) {
                            throw new RuntimeException(e);
                        }
                    });
        }
        if (request.getPrevLogIndex() != -1) {
            LogEntry prevLog = lm.getLogEntry(request.getPrevLogIndex());
            if (prevLog == null || prevLog.getTerm() != request.getPrevLogTerm()) {
                return new AppendEntriesResponse(term, getNodeId(), false);
            }
        }


        int nextIndex = request.getPrevLogIndex() + 1;
        for (LogEntry entry : request.entries) {
            LogEntry match = lm.getLogEntry(nextIndex);
            if (match == null || match.getTerm() != entry.getTerm()) {
                break;
            }
            nextIndex++;
        }
        // å¼ºåˆ¶è¦†ç›–
        Debug.log("Force sync log and next index is " + nextIndex);
        lm.forceAppendEntries(
                request.entries.subList(nextIndex - request.getPrevLogIndex() - 1, request.entries.size()),
                nextIndex, request.getLeaderCommitIndex());

        RaftConfig.flushStatus(this, NodeStatus.FOLLOWER, request.getTerm(), request.getNodeId());
        return new AppendEntriesResponse(term, getNodeId(), true);
    }


    /**
     * é¢†å¯¼äººå‘èµ·æäº¤è¯·æ±‚ï¼Œè¦æ±‚ä»ŽèŠ‚ç‚¹å¿«é€ŸæŽ¨è¿›ä¸€äº›æ—¥å¿—ï¼Œæ­¤æ–¹æ³•æ˜¯å¼‚æ­¥è°ƒç”¨ï¼Œé¢†å¯¼äººé€šå¸¸ä¸ä¼šå…³æ³¨æ­¤æ–¹æ³•çš„è¿”å›žå€¼ã€‚
     * <ul>
     * <li>å¦‚æžœå¯¹æ–¹ä»»æœŸå°äºŽæŽ¥æ”¶è€…å½“å‰ä»»æœŸï¼Œç›´æŽ¥è¿”å›žï¼Œä»€ä¹ˆä¹Ÿä¸åšï¼Œ</li>
     * <li>å¦‚æžœå¯¹æ–¹ä»»æœŸå¤§äºŽè‡ªèº«ï¼Œåˆ™è½¬ä¸º Follower è¿½éšå¯¹æ–¹ï¼Œé‡è¯•æ–¹æ³•ã€‚</li>
     * <li>å¦‚æžœå¾…æäº¤çš„æ—¥å¿—ä»»æœŸä¸Žå¯¹æ–¹çš„ä¸ä¸€è‡´ï¼Œé™é»˜è¿”å›žã€‚</li>
     * <li>å¦åˆ™ï¼Œå¦‚æžœå¯¹æ–¹ commitIndex æ¯”è‡ªèº«å¤§ï¼Œåˆ™æ›´æ–°è‡ªèº« commitIndexï¼Œå¹¶æŽ¨è¿› lastAppliedã€‚</li>
     * </ul>
     *
     * @param request è¯·æ±‚
     * @return ä»»æ„è¿”å›žå€¼ï¼Œé¢†å¯¼äººå¯èƒ½ä¸ä¼šå…³æ³¨è¿”å›žå€¼
     */
    public synchronized Object requestCommit(CommitRequest request) throws DbException {
        if (request.getTerm() < this.term || request.getLeaderCommitIndex() == -1) {
            return false;
        }
        if (status != NodeStatus.FOLLOWER || request.getTerm() > this.term) {
            return RaftConfig.flushStatus(this, NodeStatus.FOLLOWER, request.getTerm(), request.getNodeId(), node -> {
                try {
                    return node.requestCommit(request);
                } catch (DbException e) {
                    throw new RuntimeException(e);
                }
            });
        }
        LogEntry entry = lm.getLogEntry((int) request.getLeaderCommitIndex());
        if (entry == null || entry.getTerm() != request.getCommitIndexLogTerm()) {
            return false;
        }
        lm.setCommitIndex(request.getLeaderCommitIndex());
        lm.commit();
        return true;
    }


    /**
     * è¯·æ±‚æŠ•ç¥¨ RPC
     * <ul>
     * <li>å¦‚æžœå¯¹æ–¹ term å°äºŽè‡ªèº«ï¼Œè¿”å›žå‡ã€‚</li>
     * <li>å¦‚æžœå¯¹æ–¹ term ç­‰äºŽè‡ªèº«ï¼Œä½†è‡ªèº«é€‰ç¥¨ç»™äº†åˆ«äººï¼Œè¿”å›žå‡ã€‚</li>
     * <li>å¦åˆ™ï¼Œæ¯”è¾ƒå¯¹æ–¹æœ€æ–°æ—¥å¿—çš„ä»»æœŸä¸Žè‡ªèº«æœ€æ–°æ—¥å¿—çš„ä»»æœŸï¼Œå¦‚æžœå°äºŽè‡ªèº«ï¼Œè¿”å›žå‡ã€‚</li>
     * <li>å¦åˆ™ï¼Œæ¯”è¾ƒå¯¹æ–¹æœ€æ–°æ—¥å¿—çš„ä¸‹æ ‡ä¸Žè‡ªèº«æœ€æ–°æ—¥å¿—çš„ä¸‹æ ‡ï¼Œå¦‚æžœå°äºŽè‡ªèº«ï¼Œè¿”å›žå‡ã€‚</li>
     * <li>å¦åˆ™ï¼Œæ›´æ–°è‡ªèº«ä»»æœŸï¼Œå¹¶å°†çŠ¶æ€æ”¹ä¸º Followerï¼Œè¿”å›žçœŸã€‚</li>
     * </ul>
     *
     * @param request è¯·æ±‚
     * @return ç­”å¤
     */
    public synchronized VoteResponse requestVote(VoteRequest request) throws DbException {
        if (request.getTerm() < this.term) {
            return new VoteResponse(this.term, getNodeId(), false);
        }
        if (request.getTerm() == this.term && (this.voteFor != null && !this.voteFor.equals(request.getNodeId()))) {
            return new VoteResponse(this.term, getNodeId(), false);
        }
        LogEntry last = lm.getLastLogEntry();
        if (request.getLastLogIndex() != -1 && last != null && request.getLastLogTerm() < last.getTerm()) {
            return new VoteResponse(this.term, getNodeId(), false);
        }
        if (last != null && request.getLastLogIndex() < last.getIndex()) {
            return new VoteResponse(this.term, getNodeId(), false);
        }
        RaftConfig.flushStatus(this, NodeStatus.FOLLOWER, request.getTerm(), request.getNodeId());
        return new VoteResponse(this.term, getNodeId(), true);
    }


    /**
     * ä»»ä½•èŠ‚ç‚¹éƒ½éœ€è¦è¿›è¡Œä¸€äº›åˆå§‹åŒ–å·¥ä½œ
     *
     * @throws DbException ä»»ä½•å¼‚å¸¸
     */
    public abstract void init() throws DbException;


    /**
     * é”€æ¯ä¸€ä¸ªèŠ‚ç‚¹
     *
     * @throws DbException ä»»ä½•å¼‚å¸¸
     */
    public abstract void destroy() throws DbException;


    protected static Pair<String, Integer> toAddress(String nodeId) {
        String[] strings = nodeId.split(":");
        return Pair.create(strings[0].trim(), Integer.parseInt(strings[1]));
    }
}

