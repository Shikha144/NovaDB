package novadb.replication;

import novadb.common.Database;
import novadb.common.Debug;
import novadb.common.Pair;
import novadb.exception.DbException;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * @Author happysnaker
 * @Date 2022/12/11
 * @Email happysnaker@foxmail.com
 */
public class Leader extends RaftNode {
    public static final int HEART_BEAT_RATE = 3000;

    public static final long TIMEOUT_MILLS = 3000L;

    private ScheduledFuture<?> schedule;

    public Leader(String nodeId, long term, NodeStatus status, String voteFor) {
        super(nodeId, term, status, voteFor);
    }

    /**
     * äº‹åŠ¡æäº¤æ—¶åŒæ­¥æ—¥å¿—ï¼Œé¦–å…ˆå†™å…¥ RaftLogManager ä¸­ï¼Œç„¶åŽå¼€å§‹åŒæ­¥æ—¥å¿—ã€‚
     * <ul>
     * <li>å¼‚æ­¥å‘æ¯ä¸ªèŠ‚ç‚¹å‘é€ä»Ž nextIndexï¼ˆåˆå§‹ä¸º maxIndex + 1ï¼‰ åˆ° currentIndex çš„æ—¥å¿—ã€‚</li>
     * <li>åŒæ­¥ç­‰å¾…èŠ‚ç‚¹ç­”å¤ï¼š<ul>
     * <li>å¦‚æžœèŠ‚ç‚¹ä»»æœŸå¤§äºŽè‡ªèº«ï¼Œåˆ™åˆ·æ–°ä¸º Followerï¼Œå¹¶è¿”å›ž false å‘ŠçŸ¥äº‹åŠ¡å›žæ»šã€‚</li>
     * <li>å¦‚æžœèŠ‚ç‚¹è¿”å›ž falseï¼Œåˆ™èŠ‚ç‚¹çš„ nextIndex é€’å‡ï¼Œç»§ç»­åŒæ­¥æ—¥å¿—ã€‚</li>
     * <li>å¦‚æžœèŠ‚ç‚¹è¿”å›ž trueï¼Œåˆ™è®°å½•ä¸‹æ¥ï¼Œå¹¶æ›´æ–°èŠ‚ç‚¹çš„ matchIndex å’Œ nextIndexï¼Œè‹¥åŠæ•°ä»¥ä¸ŠèŠ‚ç‚¹åŒæ„ï¼Œåˆ™è§†ä¸ºåŒæ­¥æˆåŠŸã€‚</li>
     * <li>è‹¥æœ€ç»ˆå¤±è´¥ï¼Œåˆ™åº”è¯¥é‡è¯•ï¼ŒRaft ä¸ºäº†ä¸€è‡´æ€§ä¼šæ”¾å¼ƒå¯ç”¨æ€§ã€‚</li>
     * </ul>
     * </li>
     * <li>æžšä¸¾ Nï¼Œå‡è®¾å­˜åœ¨ N &gt; commitIndexï¼Œä½¿å¾—å¤§å¤šæ•°çš„ <code>matchIndex[i] â‰¥ N</code> ä»¥åŠ <code>log[N].term == currentTerm</code>  æˆç«‹ï¼Œåˆ™ä»¤ <code>commitIndex = N</code>ã€‚</li>
     * <li>åº”ç”¨åˆ°çŠ¶æ€æœºä¸­ï¼ŒæŽ¨è¿› lastAppliedã€‚</li>
     * <li>å¼‚æ­¥å‘èµ· requestCommit è¯·æ±‚å‘ŠçŸ¥å…¶ä»–ä»ŽèŠ‚ç‚¹æäº¤ï¼Œå‚æ•°ä¸ºå½“å‰ commitIndex ä»¥åŠå¯¹äºŽ commitIndex çš„æ—¥å¿—ä»»æœŸã€‚</li>
     * </ul>
     *
     * @param log æ—¥å¿—
     * @return çœŸåˆ™åŒæ­¥æˆåŠŸ
     * @throws IOException
     */
    public boolean syncLog(LogEntry log) throws DbException {
        Debug.log("Start to sync log " + log);
        log.setTerm(this.getTerm());
        try {
            lm.appendLogEntry(log);
        } catch (IOException e) {
            e.printStackTrace();
            throw new DbException(e);
        }

        Set<String> success = new HashSet<>();
        List<Pair<String, CompletableFuture<RpcMessage>>> futures = new ArrayList<>();
        Map<CompletableFuture, Long> timeoutMap = new HashMap<>();

        for (Map.Entry<String, Long> it : RaftConfig.nextIndex.entrySet()) {
            try {
                CompletableFuture<RpcMessage> f = syncLog(
                        it.getValue(), toAddress(it.getKey()).key, toAddress(it.getKey()).val, timeoutMap);
                futures.add(Pair.create(it.getKey(), f));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        long startTime = System.currentTimeMillis();

        // èƒ½å°½é‡åŒæ­¥æ‰€æœ‰èŠ‚ç‚¹å°±åŒæ­¥æ‰€æœ‰èŠ‚ç‚¹ï¼Œå¦‚æžœè¶…æ—¶äº†é‚£å°±æ”¾å®½é™åˆ¶ä»…åŒæ­¥åŠæ•°èŠ‚ç‚¹
//        while ((success.size() < RaftConfig.nodes.size() / 2
//                && System.currentTimeMillis() - startTime >= TIMEOUT_MILLS) || success.size() == RaftConfig.nodes.size()) {


        // ä»…åŒæ­¥åŠæ•°ä»¥ä¸ŠèŠ‚ç‚¹ï¼ŒRaftConfig.nodes ä¸åŒ…æ‹¬è‡ªèº«
        // è¿™å¯èƒ½ä¼šå¯¼è‡´æŸäº›èŠ‚ç‚¹ä¸€ç›´æœªåŒæ­¥ï¼Œå¯ä»¥æ¢æˆä¸Šé¢æ³¨é‡ŠæŽ‰çš„æ¡ä»¶æ¥å°è¯•åŒæ­¥æ‰€æœ‰èŠ‚ç‚¹
        while (success.size() < RaftConfig.nodes.size() / 2) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }


            for (var it : new ArrayList<>(futures)) {
                CompletableFuture<RpcMessage> future = it.getVal();
                String id = it.key;

                if (!future.isDone()) {
                    try {
                        // å¦‚æžœä¸€ä¸ªæ¶ˆæ¯è¶…è¿‡ 5s åˆ™è®¤ä¸ºè¶…æ—¶ï¼Œé‡æ–°å‘é€
                        if (System.currentTimeMillis() - timeoutMap.getOrDefault(future, System.currentTimeMillis()) >= TIMEOUT_MILLS) {
                            Debug.log("Try again....");
                            CompletableFuture<RpcMessage> f = syncLog(RaftConfig.nextIndex.get(id),
                                    toAddress(id).key, toAddress(id).val, timeoutMap);
                            futures.add(Pair.create(id, f));
                            futures.remove(it);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    continue;
                }

                futures.remove(it);
                timeoutMap.remove(future);

                AppendEntriesResponse response = null;
                try {
                    response = (AppendEntriesResponse) future.get().getBody();
                } catch (InterruptedException | ExecutionException e) {
                    throw new RuntimeException(e);
                }


                if (response.isSuccess()) {
                    Debug.log("Sync log to " + id + " done.");
                    success.add(id);
                    RaftConfig.matchIndex.put(id, log.getIndex());
                    RaftConfig.nextIndex.put(id, log.getIndex() + 1);
                    continue;
                }

                if (response.getTerm() > this.term) {
                    RaftConfig.flushStatus(this, NodeStatus.FOLLOWER, response.getTerm(), id);
                    return false;
                }

                try {
                    RaftConfig.nextIndex.put(id, RaftConfig.nextIndex.get(id) - 1);
                    Debug.log("Next index not match, try reduce it and try again, now the next index is "
                            + RaftConfig.nextIndex.get(id));
                    futures.add(Pair.create(
                            it.key, syncLog(RaftConfig.nextIndex.get(id), toAddress(id).key, toAddress(id).val, timeoutMap)));
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }

        Debug.log("Sync success, total sync " + success.size() + " servers.");

        long N = lm.getMaxIndex();
        while (N > lm.getCommitIndex() && lm.getLogEntry((int) N).getTerm() == this.term) {
            int sum = 0;
            for (var it : RaftConfig.matchIndex.entrySet()) {
                if (it.getValue() >= N)
                    sum++;
            }

            if (sum >= RaftConfig.matchIndex.size() / 2) {
                break;
            }
            N--;
        }


        Debug.log("New commit index is " + N);
        lm.setCommitIndex(N);
        lm.commit();

        for (Pair<String, Integer> node : RaftConfig.nodes) {
            try {
                client.connectAndWrite(node.key, node.val,
                        new CommitRequest(term, getNodeId(), lm.getCommitIndex(), term), RpcMessage.REQUEST_COMMIT_MESSAGE);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return true;
    }


    private CompletableFuture<RpcMessage> syncLog(long nextIndex, String host, int port, Map<CompletableFuture, Long> map)
            throws DbException {
        List<LogEntry> entries = lm.getLogEntries((int) nextIndex, (int) lm.getMaxIndex());
        LogEntry prev = lm.getLogEntry((int) (nextIndex - 1));
        AppendEntriesRequest request = AppendEntriesRequest.builder()
                .entries(entries)
                .leaderCommitIndex(lm.getCommitIndex())
                .nodeId(getNodeId())
                .term(this.getTerm())
                .prevLogIndex(prev == null ? -1 : (int) prev.getIndex())
                .prevLogTerm(prev == null ? -1 : prev.getTerm())
                .build();
        try {
            CompletableFuture<RpcMessage> f = client.connectAndWrite(host, port, request, RpcMessage.APPEND_LOG_MESSAGE);
            map.put(f, System.currentTimeMillis());
            return f;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void init() throws DbException {
        // å¯åŠ¨å¿ƒè·³ä¾‹ç¨‹
        ScheduledFuture<?> schedule = Database.service.scheduleAtFixedRate(() -> {
            try {
                Debug.log("Leader send heart beat package...");
                List<CompletableFuture<RpcMessage>> futures = new ArrayList<>();
                for (Pair<String, Integer> node : RaftConfig.nodes) {
                    try {
                        CompletableFuture<RpcMessage> future = client.connectAndWrite(node.key, node.val,
                                AppendEntriesRequest.builder()
                                        .nodeId(getNodeId())
                                        .term(term)
                                        .build(), RpcMessage.APPEND_LOG_MESSAGE);
                        futures.add(future);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                Thread.sleep(100);

                for (CompletableFuture<RpcMessage> future : futures) {
                    if (!future.isDone()) {
                        continue;
                    }
                    AppendEntriesResponse response = null;
                    try {
                        response = (AppendEntriesResponse) future.get().getBody();
                        if (response.getTerm() > Leader.this.term) {
                            RaftConfig.flushStatus(Leader.this, NodeStatus.FOLLOWER, response.getTerm(), null);
                            return;
                        }
                    } catch (InterruptedException | ExecutionException | DbException e) {
                        e.printStackTrace();
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, 1, HEART_BEAT_RATE, TimeUnit.MILLISECONDS);

        // åŒæ­¥ä¸€ä¸ªç©ºæ—¥å¿—
        try {
            syncLog(new LogEntry(new ArrayList<>(), -1, -1, term, -1));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void destroy() throws DbException {
        if (schedule != null)
            schedule.cancel(true);
    }
}

