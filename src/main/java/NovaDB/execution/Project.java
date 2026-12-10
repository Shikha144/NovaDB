package novadb.execution;

import novadb.common.Database;
import novadb.exception.DbException;
import novadb.optimizer.LogicalSelectListNode;
import novadb.storage.Record;
import novadb.storage.TableDesc;
import novadb.storage.Type;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * å°†è¿”å›žç»™ç”¨æˆ·å¢žåˆ æ”¹æŸ¥çš„æœ€ç»ˆç»“æžœï¼Œ<B>åªæœ‰åœ¨è°ƒç”¨ {@link #open()} åŽï¼Œæ­¤ç±»æ‰ä¼šçœŸæ­£çš„è¿›è¡Œå·¥ä½œ</B>ï¼Œ
 * å¢žåˆ æ”¹æ“ä½œä»…ä¼šè¿”å›žä¸€è¡Œè®°å½•ï¼Œè¡¨ç¤ºå½±å“çš„è¡Œæ•°
 * @Author happysnaker
 * @Date 2022/11/28
 * @Email happysnaker@foxmail.com
 */
public class Project extends AbstractOpIterator {
    @Getter
    @Setter
    private OpIterator child;

    @Getter
    private List<LogicalSelectListNode> selects;
    /**
     * è¿”å›žç”¨æˆ·, fieldName æ˜¯ç”¨æˆ·æŒ‡å®šçš„
     */
    @Getter
    private TableDesc physicalTableDesc;
    /**
     * é€»è¾‘è¡¨, fieldName æ˜¯ child ä¸­çš„å­—æ®µï¼Œä½†ä¸Ž  physicalTableDesc é¡ºåºä¸€è‡´
     */

    @Getter
    private TableDesc logicalTableDesc;

    @Getter
    TableDesc childTableDesc;


    /**
     * 1 ä»£è¡¨æ˜¯ SELECTï¼Œ2 ä»£è¡¨æ˜¯å¢žåˆ æ”¹ï¼Œ3 ä»£è¡¨æ˜¯å…¶ä»–æ“ä½œ
     */
    @Getter
    int type = 1;



    /**
     * æž„é€ ä¸€ä¸ªæŸ¥è¯¢çš„ç»“æžœ
     *
     * @param child            æœ€ç»ˆæŸ¥è¯¢çš„å­è¿ç®—ç¬¦
     * @param selects          ç”¨æˆ·æŸ¥è¯¢çš„åˆ—è¡¨
     * @param groupByFieldName åˆ†ç»„å­—æ®µï¼ˆå¦‚æžœæœ‰çš„è¯ï¼‰
     */
    public Project(OpIterator child, List<LogicalSelectListNode> selects, String groupByFieldName) {
        this.child = child;
        this.selects = selects;


        this.childTableDesc = child.getTableDesc();
        List<String> physicalFieldNameList = new ArrayList<>();
        List<String> logicalFieldNameList = new ArrayList<>();
        List<Type> fieldTypeList = new ArrayList<>();
        int aggPoint = groupByFieldName != null ? 1 : 0;
        for (LogicalSelectListNode select : selects) {
            if (select.getFieldPureName().equals("*")) {
                if (select.getFieldTable() == null) {
                    // æ‰€æœ‰å­—æ®µ
                    for (int i = 0; i < childTableDesc.numFields(); i++) {
                        physicalFieldNameList.add(childTableDesc.getFieldName(i));
                        logicalFieldNameList.add(childTableDesc.getFieldName(i));
                        fieldTypeList.add(childTableDesc.getFieldType(i));
                    }
                } else {
                    TableDesc t = Database.getCatalog().getTableDesc(select.getFieldTable());
                    for (int i = 0; i < t.numFields(); i++) {
                        physicalFieldNameList.add(String.format("%s.%s", select.getFieldTable(), t.getFieldName(i)));
                        logicalFieldNameList.add(String.format("%s.%s", select.getFieldTable(), t.getFieldName(i)));
                        fieldTypeList.add(t.getFieldType(i));
                    }
                }
                continue;
            }

            if (select.aggOp != null) {
                // åˆ†ç»„çš„è¯ï¼Œç»“æžœåº”è¯¥æ˜¯å›ºå®šçš„ï¼Œå¦‚æžœæœ‰åˆ†ç»„ï¼Œé‚£ä¹ˆç¬¬ 0 ä¸ªæ˜¯åˆ†ç»„å­—æ®µï¼ŒåŽé¢ä¾æ¬¡æ˜¯èšåˆå­—æ®µ
                logicalFieldNameList.add(childTableDesc.getFieldName(aggPoint));
                fieldTypeList.add(childTableDesc.getFieldType(aggPoint));
                aggPoint++;
            } else {
                if (select.getFieldQuantifiedName().equals(groupByFieldName)) {
                    logicalFieldNameList.add(childTableDesc.getFieldName(0));
                    fieldTypeList.add(childTableDesc.getFieldType(0));
                } else {
                    int i = childTableDesc.fieldNameToIndex(select.fieldQuantifiedName);
                    logicalFieldNameList.add(childTableDesc.getFieldName(i));
                    fieldTypeList.add(childTableDesc.getFieldType(i));
                }
            }
            physicalFieldNameList.add(select.getAs());
        }

        this.logicalTableDesc = new TableDesc(logicalFieldNameList.toArray(new String[0]), fieldTypeList.toArray(new Type[0]));
        this.physicalTableDesc = new TableDesc(physicalFieldNameList.toArray(new String[0]), fieldTypeList.toArray(new Type[0]));
    }

    /**
     * æž„é€ ä¸€ä¸ªæ›´æ–°æ“ä½œçš„ç»“æžœï¼Œå°†è¿”å›žå—å½±å“çš„è¡Œ
     *
     * @param child å­è¿ç®—ç¬¦ï¼Œè¡¨ç¤ºå—å½±å“çš„è¡Œ
     */
    public Project(OpIterator child) {
        type = 2;
        this.child = child;
    }


    @Override
    protected void openOpIterator() throws DbException {
        assert child != null;
        child.open();
    }

    @Override
    protected void closeOpIterator() throws DbException {
        child.close();
    }

    @Override
    protected Record fetchNext() throws DbException {
        if (!child.hasNext()) {
            return null;
        }
        Record next = child.next();
        if (type == 1)
            return convert(next);
        return next;
    }

    /**
     * å°†æŸ¥è¯¢ç»“æžœè½¬æ¢ä¸ºç”¨æˆ·æ‰€éœ€ç»“æžœ
     *
     * @param child æŸ¥è¯¢ç»“æžœ
     * @return ç”¨æˆ·æ‰€éœ€ç»“æžœ
     */
    private Record convert(Record child) {
        Record record = new Record(getTableDesc());
        for (int i = 0; i < physicalTableDesc.numFields(); i++) {
            int index = childTableDesc.fieldNameToIndex(logicalTableDesc.getFieldName(i));

            record.setField(i, child.getField(index));
        }
        return record;
    }

    @Override
    public void rewind() throws DbException {
        child.rewind();
    }

    @Override
    public TableDesc getTableDesc() {
        return type == 1 ? physicalTableDesc : child.getTableDesc();
    }
}

