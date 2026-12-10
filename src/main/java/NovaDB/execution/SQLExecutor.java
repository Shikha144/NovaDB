package novadb.execution;

import novadb.common.Database;
import novadb.exception.DbException;
import novadb.exception.ParseException;
import novadb.parser.Parser;
import novadb.transaction.TransactionId;
import net.sf.jsqlparser.JSQLParserException;

import java.io.IOException;

/**
 * é›†ä¸­å¼çš„ SQL è°ƒç”¨å¤„ç†ç¨‹åº
 *
 * @Author happysnaker
 * @Date 2022/12/6
 * @Email happysnaker@foxmail.com
 */
public class SQLExecutor {


    /**
     * å¼€å¯ä¸€ä¸ªäº‹åŠ¡
     *
     * @return äº‹åŠ¡ ID
     */
    public static long begin() throws IOException {
        return Database.getTransactionManager().begin().getXid();
    }

    public static void createTable(long xid, String sql) throws JSQLParserException, ParseException, DbException, IOException {
        Parser.parser(sql, new TransactionId(xid));
        if (Database.enableReplication) {
            Database.getRaftLogManager().addSql(new TransactionId(xid), sql);
        }
    }

    public static int insert(long xid, String sql) throws JSQLParserException, ParseException, DbException {
        OpIterator parser = Parser.parser(sql, new TransactionId(xid));
        assert parser != null;
        parser.open();
        if (Database.enableReplication) {
            Database.getRaftLogManager().addSql(new TransactionId(xid), sql);
        }
        return (int) parser.next().getField(0).getObject();
    }

    public static int delete(long xid, String sql) throws JSQLParserException, ParseException, DbException {
        OpIterator parser = Parser.parser(sql, new TransactionId(xid));
        assert parser != null;
        parser.open();
        if (Database.enableReplication) {
            Database.getRaftLogManager().addSql(new TransactionId(xid), sql);
        }
        return (int) parser.next().getField(0).getObject();
    }

    public static int update(long xid, String sql) throws JSQLParserException, ParseException, DbException {
        OpIterator parser = Parser.parser(sql, new TransactionId(xid));
        assert parser != null;
        parser.open();
        if (Database.enableReplication) {
            Database.getRaftLogManager().addSql(new TransactionId(xid), sql);
        }
        return (int) parser.next().getField(0).getObject();
    }

    public static OpIterator query(long xid, String sql) throws JSQLParserException, ParseException, DbException {
        OpIterator parser = Parser.parser(sql, new TransactionId(xid));
        if (Database.enableReplication) {
            Database.getRaftLogManager().addSql(new TransactionId(xid), sql);
        }
        return parser;
    }

    public static void commit(long xid) throws IOException, DbException {
        Database.getTransactionManager().commit(new TransactionId(xid), Database.enableReplication);
    }

    public static void rollback(long xid) throws IOException, DbException {
        Database.getTransactionManager().rollback(new TransactionId(xid));
        if (Database.enableReplication) {
            Database.getRaftLogManager().sqlMap.remove(new TransactionId(xid));
        }
    }
}

