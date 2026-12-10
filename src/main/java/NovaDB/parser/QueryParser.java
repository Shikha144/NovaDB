package novadb.parser;

import novadb.common.Database;
import novadb.exception.DbException;
import novadb.exception.ParseException;
import novadb.execution.AggregatorNode;
import novadb.execution.Project;
import novadb.optimizer.LogicalFilterNode;
import novadb.optimizer.LogicalPlan;
import novadb.optimizer.LogicalSelectListNode;
import novadb.transaction.TransactionId;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.DoubleValue;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.conditional.OrExpression;
import net.sf.jsqlparser.expression.operators.relational.*;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.select.*;

import java.util.*;

/**
 * @Author happysnaker
 * @Date 2022/11/27
 * @Email happysnaker@foxmail.com
 */
public class QueryParser {


    public static Project parserSelect(Select select, TransactionId tid) throws JSQLParserException, ParseException, DbException {
        LogicalPlan lp = parseQueryLogicalPlan((PlainSelect) select.getSelectBody(), tid);
        return lp.toPhysicalPlan(tid);
    }


    public static LogicalPlan parseQueryLogicalPlan(PlainSelect select, TransactionId tid) throws JSQLParserException, ParseException {
        LogicalPlan lp = new LogicalPlan();

        // è§£æž from
        for (Map.Entry<String, String> it : getTableAndAlias(select).entrySet()) {
            try {
                Database.getCatalog().getTableDesc(it.getValue());
            } catch (NoSuchElementException e) {
                throw new ParseException("è¡¨ " + it.getValue() + " ä¸å­˜åœ¨");
            }

            lp.addTable(it.getKey(), it.getValue());
        }


        // è§£æž where
        Expression where = select.getWhere();
        if (where != null) {
            processWhereExpression(lp, where, true);
            // éªŒè¯ï¼Œjoin é™å®šæ¡ä»¶ä¸­ä¸å…è®¸ä¸º ORï¼Œè€Œå•è¡¨è¿‡æ»¤æ¡ä»¶ä¸­ OR å¿…é¡»åœ¨æœ€åŽ
            boolean hasOr = false, hasAnd = false;
            if (lp.getFilters() != null) {
                List<LogicalFilterNode> filters = lp.getFilters();
                Collections.reverse(filters); // processWhereExpression æ˜¯å…ˆè§£æžå³è¾¹åœ¨å·¦è¾¹ï¼Œåº”è¯¥åè½¬
                for (int i = filters.size() - 1; i >= 0; i--) {
                    if (filters.get(i).isAnd()) {
                        hasAnd = true;
                    } else {
                        if (hasAnd)
                            throw new ParseException("OR æ¡ä»¶å¿…é¡»å‡ºçŽ°åœ¨é™åˆ¶æ¡ä»¶çš„æœ€åŽï¼Œä¸èƒ½å‡ºçŽ°åœ¨ AND ä¹‹å‰");
                        hasOr = true;
                    }
                }
            }
            if (hasOr && lp.getJoins() != null && !lp.getJoins().isEmpty())
                throw new ParseException("JOIN é™å®šæ¡ä»¶ä¸­ä¸å…è®¸ ON OR");
        }

        // è§£æž group by field
        GroupByElement element = select.getGroupBy();
        if (element != null) {
            List<Expression> expressions = element.getGroupByExpressionList().getExpressions();
            if (expressions.size() >= 2) {
                throw new ParseException("æœ€å¤šå…è®¸ä¸€ä¸ªåˆ†ç»„å­—æ®µ");
            }
            lp.addGroupBy(expressions.get(0).toString());
        }

        // è§£æž order by
        List<OrderByElement> orderByElements = select.getOrderByElements();
        if (orderByElements != null) {
            if (orderByElements.size() >= 2) {
                throw new ParseException("æœ€å¤šå…è®¸ä¸€ä¸ªæŽ’åºå­—æ®µ");
            }
            OrderByElement order = orderByElements.get(0);
            lp.addOrder(order.getExpression().toString(), order.isAsc());
        }

        // è§£æž select ä»¥åŠèšåˆå­—æ®µ
        List<SelectItem> selectItems = select.getSelectItems();
        if (selectItems == null) {
            throw new ParseException("Not select field.");
        } else {
            boolean hasAggOrGroup = lp.getGroupByFieldName() != null;
            for (SelectItem item : selectItems) {
                String exp = item.toString().trim();
                if (exp.endsWith("*")) {
                    lp.addSelect(exp, null, exp);
                    continue;
                }
                if (!(item instanceof SelectExpressionItem sei)) {
                    throw new ParseException("Unknown select field " + exp);
                }
                exp = sei.getExpression().toString().trim();
                boolean hasAgg = false;
                for (String key : AggregatorNode.OP_MAP.keySet()) {
                    if (exp.toUpperCase(Locale.ROOT).startsWith(key + "(")) {
                        String aggFieldName = exp.substring(key.length() + 1, exp.lastIndexOf(')'));
                        lp.addAggregate(key, aggFieldName);
                        lp.addSelect(aggFieldName, key, sei.getAlias() == null ? exp : sei.getAlias().getName());
                        hasAggOrGroup = hasAgg = true;
                        break;
                    }
                }
                if (!hasAgg) {
                    lp.addSelect(exp, null, sei.getAlias() == null ? exp : sei.getAlias().getName());
                }
            }
            // å¦‚æžœæœ‰åˆ†ç»„æˆ–è€…èšåˆï¼Œé‚£ä¹ˆä¸å…è®¸æœ‰æ™®é€šåˆ—
            if (hasAggOrGroup) {
                if (lp.getAggregators() == null || lp.getAggregators().isEmpty()) {
                    throw new ParseException("æ²¡æœ‰ä»»ä½•èšåˆåˆ—ï¼Œåˆ†ç»„æ— æ„ä¹‰");
                }
                for (LogicalSelectListNode node : lp.getSelectList()) {
                    if (node.getFieldQuantifiedName().equals(lp.getGroupByFieldName()))
                        continue;

                    boolean isAgg = false;
                    if (lp.getAggregators() != null) {
                        for (AggregatorNode aggregator : lp.getAggregators()) {
                            if (node.getFieldQuantifiedName().equals(aggregator.getAggregateFieldName())) {
                                isAgg = true;
                                break;
                            }
                        }
                    }
                    if (!isAgg) {
                        throw new ParseException("ä¸å…è®¸éžèšåˆåˆ—æˆ–éžåˆ†ç»„åˆ— " + node.getFieldPureName() + " å‡ºçŽ°åœ¨æ­¤");
                    }
                }
            }
        }
        return lp;
    }


    /**
     * è§£æž where è¡¨è¾¾å¼ï¼Œå®ƒåŒ…æ‹¬å•è¡¨è¿‡æ»¤å’Œ join è¿‡æ»¤
     */
    public static void processWhereExpression(LogicalPlan lp, Expression expression, Boolean isAnd) throws ParseException {
        if (expression == null) {
            return;
        }

        if (expression instanceof OrExpression orExpression) {
            processWhereExpression(lp, orExpression.getRightExpression(), false);
            processWhereExpression(lp, orExpression.getLeftExpression(), true);
            return;
        }
        if (expression instanceof AndExpression andExpression) {
            processWhereExpression(lp, andExpression.getRightExpression(), true);
            processWhereExpression(lp, andExpression.getLeftExpression(), true);
            return;
        }
        if (!(expression instanceof ComparisonOperator compare)) {
            throw new ParseException("ä¸åˆæ³•çš„è¡¨è¾¾å¼ " + expression + " æœªåŒ…å«è¿ç®—ç¬¦");
        }
        String op = compare.getStringExpression();
        String fieldName = null;
        String other = null;
        int column = 0;
        Expression left = compare.getLeftExpression();
        Expression right = compare.getRightExpression();
        if (left instanceof Column c) {
            fieldName = c.getFullyQualifiedName();
            column++;
        } else if (left instanceof DoubleValue || left instanceof LongValue || left instanceof StringValue) {
            if (left instanceof StringValue) {
                other = ((StringValue) left).getValue();
            } else {
                other = left.toString();
            }
        } else {
            throw new ParseException("ä¸æ”¯æŒçš„è¡¨è¾¾å¼ " + left);
        }

        if (right instanceof Column c) {
            if (column == 0)
                fieldName = c.getFullyQualifiedName();
            else
                other = c.getFullyQualifiedName();
            column++;
        } else if (right instanceof DoubleValue || right instanceof LongValue || right instanceof StringValue sv) {
            if (right instanceof StringValue) {
                other = ((StringValue) right).getValue();
            } else {
                other = right.toString();
            }
        } else {
            throw new ParseException("ä¸æ”¯æŒçš„è¡¨è¾¾å¼ " + left);
        }

        if (column == 2) {
            // ä¸¤è¾¹éƒ½æ˜¯åˆ—ï¼Œè¯´æ˜Žè¿™æ˜¯ä¸€ä¸ª join
            if (!isAnd) {
                throw new ParseException("Join é™å®šæ¡ä»¶ä¸­ä¸å…è®¸ ON OR");
            }
            lp.addJoin(fieldName, op, other);
        } else if (column == 1) {
            lp.addFilter(fieldName, op, other, isAnd);
        } else {
            throw new ParseException("é™å®šæ¡ä»¶ä¸­å¿…é¡»è¦å­˜åœ¨ä¸€åˆ—");
        }
    }


    /**
     * è§£æžæŸ¥è¯¢ä¸­çš„è¡¨ä¸Žè¿žæŽ¥ä¸­çš„è¡¨ä¸Žåˆ«å
     *
     * @param select
     * @return key æ˜¯åˆ«åï¼Œval æ˜¯è¡¨å
     */
    public static Map<String, String> getTableAndAlias(PlainSelect select) {
        Map<String, String> map = new HashMap<>();
        Table table = (Table) select.getFromItem();
        if (table.getAlias() != null) {
            map.put(table.getAlias().getName(), table.getName());
        } else {
            map.put(table.getName(), table.getName());
        }

        if (select.getJoins() != null) {
            for (Join join : select.getJoins()) {
                Table joinTable = (Table) join.getRightItem();
                if (joinTable.getAlias() != null) {
                    map.put(joinTable.getAlias().getName(), joinTable.getName());
                } else {
                    map.put(joinTable.getName(), joinTable.getName());
                }
            }
        }

        return map;
    }
}

