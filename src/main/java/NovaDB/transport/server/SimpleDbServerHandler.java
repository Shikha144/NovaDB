package novadb.transport.server;


import novadb.SqlMessage;
import novadb.common.Database;
import novadb.common.Debug;
import novadb.exception.DbException;
import novadb.execution.OpIterator;
import novadb.execution.Project;
import novadb.execution.SQLExecutor;
import novadb.replication.NodeStatus;
import novadb.replication.RaftConfig;
import novadb.storage.Record;
import novadb.storage.TableDesc;
import novadb.transaction.TransactionId;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import net.sf.jsqlparser.schema.Table;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * ä¸Žå®¢æˆ·ç«¯é€šä¿¡çš„æ ¸å¿ƒæœåŠ¡ç±»
 *
 * @author Happysnaker
 * @description
 * @date 2022/5/16
 * @email happysnaker@foxmail.com
 */
@ChannelHandler.Sharable
public class SimpleDbServerHandler extends SimpleChannelInboundHandler<SqlMessage> {

    @Override
    protected void channelRead0(ChannelHandlerContext context, SqlMessage sqlMessage) throws Exception {
        String sql = sqlMessage.getMessage().replace("`", "");
        long xid = sqlMessage.getXid();

        var response = SqlMessage.builder().xid(xid);

        // å¦‚æžœä¸ºå®¢æˆ·ç«¯æ‰§è¡Œäº‹åŠ¡çš„æœåŠ¡å™¨ä¸æ˜¯è‡ªèº«ï¼Œåˆ™æ‹’ç»æ‰§è¡Œ
        if (Database.enableReplication &&
                (sqlMessage.getServerId() != null && !RaftConfig.self.getNodeId().equals(sqlMessage.getServerId()))) {
            response.error("Raft cluster elect event happened, please wait some time to check it.");
            context.writeAndFlush(response.build());
            return;
        }

        // å¦‚æžœè‡ªèº«ä¸æ˜¯ä¸»èŠ‚ç‚¹ï¼Œæ‹’ç»æ‰§è¡Œ
        // å¦‚æžœäº‹åŠ¡ä¹‹å‰å·²ç»æ‰§è¡Œä¸€éƒ¨åˆ†äº†ï¼Œåˆ™å›žæ»š
        if (Database.enableReplication && RaftConfig.self.getStatus() != NodeStatus.LEADER
                && !sql.toUpperCase(Locale.ROOT).trim().startsWith("SELECT")) {
            if (xid != -1) {
                SQLExecutor.rollback(xid);
            }
            // è‡ªèº«ä¸æ˜¯ä¸»åº“ï¼Œé‡å®šå‘
            // æš‚æ—¶æ²¡å®žçŽ°è¿™ä¸ªé€»è¾‘
            context.writeAndFlush(response
                    .error("Server is not leader, the leader may be " + RaftConfig.self.getVoteFor()).build());
            return;
        }


        String token = sql.trim().toUpperCase(Locale.ROOT);
        if (token.startsWith("BEGIN")) {
            try {
                xid = SQLExecutor.begin();
                response.message("Current xid is " + xid);
                // äº‹åŠ¡å¼€å¯ï¼Œè®¾ç½®ä¸ºå®¢æˆ·ç«¯æ‰§è¡Œäº‹åŠ¡çš„æœåŠ¡å™¨ ID
                if (Database.enableReplication) {
                    response.serverId(RaftConfig.self.getNodeId());
                }
                context.writeAndFlush(response.xid(xid).build());
            } catch (Exception e) {
                context.writeAndFlush(response.error(e.getMessage()).build());
            }
            return;
        }


        long startTime = System.currentTimeMillis();

        long tempXid = -1;
        try {
            Debug.log("Receive client[" + context.channel().remoteAddress() + "] sql " + sql + ". xid is " + xid);
            // å¦‚æžœæ²¡æœ‰äº‹åŠ¡ï¼Œåˆ™å¼€å¯ä¸€ä¸ªä¸´æ—¶äº‹åŠ¡ï¼Œç»´æŠ¤å•æ¡è¯­å¥çš„ ACID
            tempXid = xid == -1 ? SQLExecutor.begin() : xid;
            if (token.startsWith("CREATE")) {
                SQLExecutor.createTable(tempXid, sql);
            } else if (token.startsWith("INSERT")) {
                int rows = SQLExecutor.insert(tempXid, sql);
                response.numRows(rows);
            } else if (token.startsWith("DELETE")) {
                int rows = SQLExecutor.delete(tempXid, sql);
                response.numRows(rows);
            } else if (token.startsWith("UPDATE")) {
                int rows = SQLExecutor.update(tempXid, sql);
                response.numRows(rows);
            } else if (token.startsWith("SELECT")) {
                formatQuery(SQLExecutor.query(tempXid, sql), response);
                if (xid == -1) {
                    xid = 0; // no commit again
                    Database.getTransactionManager().commit(new TransactionId(tempXid), false);
                }
            } else if (token.startsWith("COMMIT")) {
                if (xid == -1) {
                    throw new Exception("No transaction begin.");
                }
                SQLExecutor.commit(tempXid);
                response.xid(-1);
                response.serverId(null); // äº‹åŠ¡ç»“æŸï¼Œæ¸…ç©º
            } else if (token.startsWith("ROLLBACK")) {
                if (xid == -1) {
                    throw new Exception("No transaction begin.");
                }
                SQLExecutor.rollback(tempXid);
                response.xid(-1);
                response.serverId(null); // äº‹åŠ¡ç»“æŸï¼Œæ¸…ç©º
            } else {
                throw new Exception("No such command " + token);
            }
        } catch (Exception e) {
            response.executionTime(System.currentTimeMillis() - startTime);
            // æ²¡æœ‰äº‹åŠ¡ï¼Œå›žæ»šä¸´æ—¶äº‹åŠ¡
            if (xid == -1) {
                try {
                    SQLExecutor.rollback(tempXid);
                    response.serverId(null); // äº‹åŠ¡ç»“æŸï¼Œæ¸…ç©º
                } catch (Exception e1) {
                    response.error(getErrorInfoFromException(e1));
                }
            }
            e.printStackTrace();
            context.writeAndFlush(response.error(getErrorInfoFromException(e)).build());
            return;
        }
        // æ²¡æœ‰äº‹åŠ¡ï¼Œæäº¤ä¸´æ—¶äº‹åŠ¡
        if (xid == -1) {
            try {
                SQLExecutor.commit(tempXid);
                response.serverId(null); // äº‹åŠ¡ç»“æŸï¼Œæ¸…ç©º
            } catch (Exception e) {
                response.error(e.getMessage());
            }
        }
        response.executionTime(System.currentTimeMillis() - startTime);
        context.writeAndFlush(response.build());
    }


    public static void formatQuery(OpIterator iterator, SqlMessage.SqlMessageBuilder builder) throws DbException {
        iterator.open();

        StringBuilder sb = new StringBuilder();
        Record[] recordAr = iterator.getRecordAr();

        for (int i1 = 0; i1 < iterator.getTableDesc().numFields(); i1++) {
            String fieldName = iterator.getTableDesc().getFieldName(i1);
            sb.append(String.format("%-10s", fieldName));
        }
        sb.append("\n");
        for (int i = 0; i < recordAr.length; i++) {
            Record record = recordAr[i];
            for (int j = 0; j < record.getNumFields(); j++) {
                sb.append(String.format("%-10s", record.getField(j).getObject().toString()));
            }
            if (i != recordAr.length - 1) {
                sb.append('\n');
            }
        }
        builder.message(sb.toString().trim());
        builder.numRows(recordAr.length);
    }

    /**
     * æ ¼å¼åŒ–é”™è¯¯æµ
     */
    public static String getErrorInfoFromException(Throwable e) {
        try {
            StringWriter sw = null;
            PrintWriter pw = null;
            try {
                sw = new StringWriter();
                pw = new PrintWriter(sw);
                e.printStackTrace(pw);
                return sw.toString();
            } finally {
                assert sw != null;
                assert pw != null;
                sw.close();
                pw.close();
            }
        } catch (Exception e1) {
            e.printStackTrace();
            return e.getMessage();
        }
    }
}

