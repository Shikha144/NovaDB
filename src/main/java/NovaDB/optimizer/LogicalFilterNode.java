package novadb.optimizer;

import novadb.execution.Predicate;
import novadb.storage.*;
import lombok.Getter;

/**
 * @Author happysnaker
 * @Date 2022/11/27
 * @Email happysnaker@foxmail.com
 */
@Getter
public class LogicalFilterNode {
    /**
     * è¿‡æ»¤å™¨èŒƒå›´å†…çš„è¡¨çš„åˆ«åï¼ˆå¦‚æžœæ²¡æœ‰åˆ«åï¼Œåˆ™ä¸ºåç§°ï¼‰
     */
    public final String tableAlias;

    /**
     * è¿‡æ»¤å™¨ä¸­çš„è°“è¯
     */
    public final Predicate.Op op;

    /**
     * è¿‡æ»¤å™¨å³ä¾§çš„å¸¸é‡
     */
    public final String c;

    /**
     * è¿‡æ»¤å™¨ä¸­æ¥è‡ª t çš„å­—æ®µã€‚çº¯åç§°ï¼Œæ²¡æœ‰åˆ«åæˆ–è¡¨å
     */
    public final String fieldPureName;
    /**
     * a.x å­—æ®µå½¢å¼
     */
    public final String fieldQuantifiedName;
    /**
     * è¿‡æ»¤å™¨æ˜¯å¦ä»¥ and é©±åŠ¨
     */
    public final boolean isAnd;

    public LogicalFilterNode(String tableAlias, String field, Predicate.Op pred, String constant, boolean isAnd) {
        this.tableAlias = tableAlias;
        this.op = pred;
        this.c = constant;
        this.isAnd = isAnd;
        String[] tmp = field.split("[.]");
        if (tmp.length > 1)
            fieldPureName = tmp[tmp.length - 1];
        else
            fieldPureName = field;
        this.fieldQuantifiedName = tableAlias + "." + fieldPureName;
    }


    public Field parseConstant(TableDesc td) {
        int index = td.fieldNameToIndex(getFieldPureName());
        if (td.getFieldType(index) == Type.INT_TYPE) {
            return new IntField(Integer.parseInt(c));
        } else if (td.getFieldType(index) == Type.DOUBLE_TYPE) {
            return new DoubleField(Double.parseDouble(c));
        } else {
            return new StringField(c);
        }
    }
}

