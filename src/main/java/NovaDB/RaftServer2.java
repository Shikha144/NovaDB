package novadb;

import novadb.SqlMessage;
import novadb.common.Database;
import novadb.replication.*;
import novadb.transport.server.ServerBootStrap;

import java.util.concurrent.CompletableFuture;

/**
 * @Author happysnaker
 * @Date 2022/12/11
 * @Email happysnaker@foxmail.com
 */
public class RaftServer2 {
    public static void main(String[] args) throws Exception {
        Database.enableReplication = true;
        Database.REPOSITORY_DIR = "repo2";
        Database.run();

        // å¯åŠ¨ raft server
        RaftBootStrap.start(4097);



        // æ·»åŠ  Raft é›†ç¾¤
        RaftConfig.selfNodeId = "127.0.0.1:4097";
        RaftConfig.addNode("127.0.0.1", 4096);
        RaftConfig.addNode("127.0.0.1", 4098);

        // åˆ·æ–°ä¸º Follower
        RaftConfig.flushStatus(null, NodeStatus.FOLLOWER, 0, null);

        // å¯åŠ¨ db server
        ServerBootStrap.start("127.0.0.1", 2049);
    }
}

