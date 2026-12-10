package novadb.parser;

import novadb.exception.DbException;
import novadb.exception.ParseException;
import novadb.execution.OpIterator;
import novadb.execution.Project;
import novadb.execution.Update;
import novadb.transaction.TransactionId;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.Parenthesis;
import net.sf.jsqlparser.expression.RowConstructor;
import net.sf.jsqlparser.expression.ValueListExpression;
import net.sf.jsqlparser.expression.operators.conditional.OrExpression;
import net.sf.jsqlparser.expression.operators.relational.ComparisonOperator;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.parser.ASTNodeAccessImpl;
import net.sf.jsqlparser.parser.CCJSqlParserManager;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.create.table.CreateTable;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.insert.Insert;
import net.sf.jsqlparser.statement.select.*;

import java.io.StringReader;
import java.util.List;

/**
 * @Author happysnaker
 * @Date 2022/11/27
 * @Email happysnaker@foxmail.com
 */
public class Parser {

    /**
     * è§£æž SQL è¡¨è¾¾å¼ï¼Œäº‹åŠ¡çš„å¼€å¯ä¸Žç»“æŸä¸è¢«åŒ…å«åœ¨å†…ï¼Œå®ƒä»¬å¯ä»¥ä½¿ç”¨ {@link String#equals(Object)} è¿›è¡Œè§£æž
     *
     * @param sql sql
     * @param tid äº‹åŠ¡ï¼Œå¦‚æžœæ˜¯
     * @return å¢žåˆ æ”¹æŸ¥æ“ä½œä¼šè¿”å›ž {@link Project}ï¼Œå»ºè¡¨åˆ è¡¨æ“ä½œä¼šè¿”å›ž NULL
     * @throws JSQLParserException SQL è¯­å¥è¯­æ³•é”™è¯¯
     * @throws ParseException      è§£æžé”™è¯¯
     * @throws DbException         å†…éƒ¨é”™è¯¯
     */
    public static OpIterator parser(String sql, TransactionId tid) throws JSQLParserException, ParseException, DbException {
        CCJSqlParserManager parserManager = new CCJSqlParserManager();
        Statement statement = parserManager.parse(new StringReader(sql));

        if (statement instanceof Select select) {
            return QueryParser.parserSelect(select, tid);
        } else if (statement instanceof Insert insert) {
            return InsertParser.parserInsert(insert, tid);
        } else if (statement instanceof CreateTable create) {
            CreateParser.parserCreate(create);
        } else if (statement instanceof net.sf.jsqlparser.statement.update.Update update) {
            return UpdateParser.parserUpdate(update, tid);
        } else if (statement instanceof Delete delete) {
            return DeleteParser.parserDelete(delete, tid);
        }
        return null;
    }


    public static void main(String[] args) throws Exception {
        String sql = "START;";
        CCJSqlParserManager parserManager = new CCJSqlParserManager();
        Insert insert = (Insert) parserManager.parse(new StringReader(sql));
        System.out.println("insert.isUseValues() = " + insert.getItemsList(ExpressionList.class));
        // class net.sf.jsqlparser.expression.operators.relational.ExpressionList
        ExpressionList e = (ExpressionList) insert.getItemsList(ExpressionList.class);
        System.out.println("e = " + e.getClass());
        System.out.println("e.getExpressions().get(0) = " + e.getExpressions().get(0).getClass());
        System.out.println("e.getExpressions().get(0) = " + e.getExpressions().get(1).getClass());
        List<Expression> expressions = e.getExpressions();
        RowConstructor expression = (RowConstructor) expressions.get(0);
        List exprList = (List) expression.getExprList().getExpressions();
        System.out.println(exprList);
    }
}

