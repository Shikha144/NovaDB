package novadb.replication;

import novadb.common.Database;
import novadb.common.Debug;
import novadb.common.Pair;
import novadb.exception.DbException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * @Author happysnaker
 * @Date 2022/12/11
 * @Email happysnaker@foxmail.com
 */
public class Candidate extends RaftNode {
    public static final int TIMEOUT_MILLS = 5000;

    private ScheduledFuture<?> schedule;

    public Candidate(String nodeId, long term, NodeStatus status, String voteFor) {
        super(nodeId, term, status, voteFor);
    }

    /**
     * <p>å‘èµ· RPC æŠ•ç¥¨è¯·æ±‚ï¼Œé™„å¸¦è‡ªèº«æœ€æ–°æ—¥å¿—çš„ç¼–å·å’Œä»»æœŸã€‚</p>
     * <ul>
     * <li>å¼‚æ­¥å‘èµ·æŠ•ç¥¨ã€‚å¦‚æžœæœ‰åŠæ•°ä»¥ä¸ŠèŠ‚ç‚¹å“åº”ï¼Œåˆ·æ–°ä¸º Leaderã€‚</li>
     * <li>å¦åˆ™é™é»˜ç­‰å¾…è¶…æ—¶ã€‚</li>
     * </ul>
     */
    private void runFor() throws DbException, InterruptedException {
        Debug.log("Candidate " + nodeId + " start run for.");
        int vote = 0;
        List<CompletableFuture<RpcMessage>> futures = new ArrayList<>();
        var last = lm.getLastLogEntry();
        for (Pair<String, Integer> node : RaftConfig.nodes) {
            try {
                futures.add(RpcClientHandler.getRpcClientHandler().connectAndWrite(node.key, node.val,
                        VoteRequest.builder()
                                .nodeId(getNodeId())
                                .term(term)
                                .lastLogIndex(last == null ? -1 : (int) last.getIndex())
                                .lastLogTerm(last == null ? -1 : last.getTerm())
                                .build(), RpcMessage.REQUEST_VOTE_MESSAGE));
            } catch (Exception e) {
                Debug.log("node " + node + " can not write and flush.");
                e.printStackTrace();
            }
        }

        Thread.sleep(100);

        for (CompletableFuture<RpcMessage> future : futures) {
            if (future.isDone()) {
                VoteResponse response = null;
                try {
                    response = (VoteResponse) future.get().getBody();
                } catch (ExecutionException e) {
                    throw new RuntimeException(e);
                }

                if (response.isSuccess()) {
                    vote++;
                    continue;
                }

                if (response.getTerm() > this.term) {
                    RaftConfig.flushStatus(this, NodeStatus.FOLLOWER, response.getTerm(), null);
                }
            }
        }

        if (vote >= RaftConfig.nodes.size() / 2) {
            RaftConfig.flushStatus(this, NodeStatus.LEADER, getTerm(), getNodeId());
        }
    }


    @Override
    public void init() throws DbException {
        schedule = Database.service.schedule(() -> {
            try {
                Debug.log("Run for leader timeout. try again...");
                RaftConfig.flushStatus(this, NodeStatus.CANDIDATE, Candidate.this.term + 1, Candidate.this.nodeId);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, (long) (TIMEOUT_MILLS + Math.random() * TIMEOUT_MILLS), TimeUnit.MILLISECONDS);



        try {
            runFor();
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

