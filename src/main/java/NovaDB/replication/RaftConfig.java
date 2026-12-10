package novadb.replication;

import novadb.common.Database;
import novadb.common.Debug;
import novadb.common.Pair;
import novadb.exception.DbException;
import novadb.transaction.TransactionId;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * RaftConfig æ˜¯ä¸€ä¸ªå•ä¾‹ç±»ï¼Œå­˜å‚¨ç€å…¨å±€ Raft èŠ‚ç‚¹ä¿¡æ¯
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
public class RaftConfig {
    /**
     * è‡ªèº«èŠ‚ç‚¹ IDï¼Œ(host:port) å½¢å¼
     */
    public static String selfNodeId;

    /**
     * å­˜å‚¨ç€å…¶ä»–èŠ‚ç‚¹çš„åœ°å€ï¼Œä¸åŒ…æ‹¬è‡ªèº«
     */
    public final static List<Pair<String, Integer>> nodes = new ArrayList<>();

    /**
     * å­˜å‚¨ç€å…¶ä»–èŠ‚ç‚¹æœ€åŽä¸€ä¸ªåŒ¹é… Leader æ—¥å¿—çš„ä¸‹æ ‡ï¼Œä¸åŒ…æ‹¬è‡ªèº«èŠ‚ç‚¹
     */
    public static final Map<String, Long> matchIndex = new ConcurrentHashMap<>();

    /**
     * å¯¹äºŽæ¯ä¸€å°æœåŠ¡å™¨ï¼Œå‘é€åˆ°è¯¥æœåŠ¡å™¨çš„ä¸‹ä¸€ä¸ªæ—¥å¿—æ¡ç›®çš„ç´¢å¼•ï¼Œä¸åŒ…æ‹¬è‡ªèº«èŠ‚ç‚¹
     */
    public static final Map<String, Long> nextIndex = new ConcurrentHashMap<>();

    /**
     * è‡ªèº«èŠ‚ç‚¹çš„åœ°å€
     */
    public static Pair<String, Integer> selfAddr;

    /**
     * å½“å‰èŠ‚ç‚¹
     */
    public static RaftNode self;

    /**
     * åˆå§‹åŒ–è°ƒç”¨ï¼Œæ·»åŠ ä¸€ä¸ªé›†ç¾¤èŠ‚ç‚¹ï¼Œä¸åŒ…æ‹¬è‡ªèº«èŠ‚ç‚¹
     */
    public synchronized static void addNode(String host, int port) {
        nodes.add(Pair.create(host, port));
        LogEntry last = Database.getRaftLogManager().getLastLogEntry();
        String nodeId = String.format("%s:%d", host, port);

        matchIndex.put(nodeId, -1L);
        nextIndex.put(nodeId, last == null ? 0L : last.getIndex() + 1);
    }

    /**
     * äº‹åŠ¡æäº¤æ—¶éœ€è¦å¼€å§‹å¤åˆ¶åŒæ­¥æ¶ˆæ¯ï¼Œåœ¨ Raft ç®—æ³•ä¸­ï¼Œæäº¤ä¸€æ¡æ¶ˆæ¯æ˜¯ä¸²è¡Œçš„
     * @param tid å¾…æäº¤çš„äº‹åŠ¡
     * @return è¿”å›žçœŸå¦‚æžœåŒæ­¥æˆåŠŸï¼Œå‡å¦‚æžœæœªèƒ½è¾¾æˆå…±è¯†
     * @throws IllegalStateException å¦‚æžœè‡ªèº«ä¸æ˜¯ Leaderï¼Œæˆ–è€…æ•°æ®åº“æœªå¼€å¯å¤åˆ¶
     */
    public synchronized static boolean commit(TransactionId tid) throws IllegalStateException, DbException {
        if (Database.enableReplication && self instanceof Leader leader) {
            LogEntry log = Database.getRaftLogManager().createLogEntry(tid);
            return leader.syncLog(log);
        }
        throw new IllegalStateException();
    }


    /**
     * åˆ·æ–°å½“å‰èŠ‚ç‚¹ä¸ºæ–°çŠ¶æ€ï¼Œæ­¤æ–¹æ³•ä¼šé”€æ¯æ—§çŠ¶æ€å¹¶åˆå§‹åŒ–æ–°çŠ¶æ€
     *
     * @param curr
     * @param newStatus æ–°çŠ¶æ€
     * @param newTerm   æ–°ä»»æœŸ
     * @param voteFor   é€‰ç¥¨
     */
    public synchronized static void flushStatus(RaftNode curr, NodeStatus newStatus, long newTerm, String voteFor) throws DbException {
        flushStatus(curr, newStatus, newTerm, voteFor, null);
    }


    /**
     * åˆ·æ–°å½“å‰èŠ‚ç‚¹ä¸ºæ–°çŠ¶æ€ï¼Œæ­¤æ–¹æ³•ä¼šé”€æ¯æ—§çŠ¶æ€å¹¶åˆå§‹åŒ–æ–°çŠ¶æ€ï¼Œ<strong>æ­¤æ–¹æ³•å…è®¸è°ƒç”¨è€…å®‰å…¨çš„å¯¹æ–°èŠ‚ç‚¹åº”ç”¨ä¸€äº›æ”¹å˜</strong>
     *
     * @param curr
     * @param newStatus æ–°çŠ¶æ€
     * @param newTerm   æ–°ä»»æœŸ
     * @param voteFor   é€‰ç¥¨
     * @param func      å¯¹æ–°èŠ‚ç‚¹çš„åŠŸèƒ½å‡½æ•°ï¼Œå¯ä¸º null
     * @return ç”± func æŒ‡å®šçš„è¿”å›žå€¼ï¼Œå¯èƒ½ä¸º null
     */
    public synchronized static Object flushStatus(RaftNode curr, NodeStatus newStatus, long newTerm, String voteFor, Function<RaftNode, Object> func) throws DbException {
        if (curr != self) {
            return null;
        }
        if (self != null) {
            self.destroy();
        }

        Debug.log("Status change, new status " + newStatus + ", new term " + newTerm);

        switch (newStatus) {
            case LEADER -> {
                self = new Leader(selfNodeId, newTerm, newStatus, voteFor);
            }
            case FOLLOWER -> {
                self = new Follower(selfNodeId, newTerm, newStatus, voteFor);
            }
            case CANDIDATE -> {
                self = new Candidate(selfNodeId, newTerm, newStatus, voteFor);
            }
        }

        self.init();
        return func == null ? null : func.apply(self);
    }
}

