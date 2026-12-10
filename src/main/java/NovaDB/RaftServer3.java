package novadb;

import novadb.common.Database;
import novadb.replication.LogEntry;
import novadb.replication.NodeStatus;
import novadb.replication.RaftBootStrap;
import novadb.replication.RaftConfig;
import novadb.transport.server.ServerBootStrap;

/**
 * @Author happysnaker
 * @Date 2022/12/11
 * @Email happysnaker@foxmail.com
 */
public class RaftServer3 {
    public static void main(String[] args) throws Exception {
        Database.enableReplication = true;
        Database.REPOSITORY_DIR = "repo3";
        Database.run();

        // å¯åŠ¨ raft server
        RaftBootStrap.start(4098);

        // æ·»åŠ  Raft é›†ç¾¤
        RaftConfig.selfNodeId = "127.0.0.1:4098";
        RaftConfig.addNode("127.0.0.1", 4096);
        RaftConfig.addNode("127.0.0.1", 4097);


        // åˆ·æ–°ä¸º Follower
        RaftConfig.flushStatus(null, NodeStatus.FOLLOWER, 0, null);

        // å¯åŠ¨ db server
        ServerBootStrap.start("127.0.0.1", 2050);
    }
}

