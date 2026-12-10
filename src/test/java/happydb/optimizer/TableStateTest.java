package novadb.optimizer;

import novadb.TestBase;
import novadb.TestUtil;
import novadb.common.Debug;
import novadb.exception.DbException;
import novadb.execution.Predicate;
import novadb.storage.DoubleField;
import novadb.storage.IntField;
import novadb.storage.Record;
import novadb.storage.StringField;
import novadb.storage.TableDesc;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public class TableStateTest extends TestBase {

    int rows = 100;

    TableDesc td;

    @Before
    public void setUp() throws Exception {
        td = TestUtil.createSimpleAndInsert(rows, "tb", r -> {
            int i = (int) r.getField(0).getObject();
            // 0 ~ rows/2 æˆå¯¹
            r.setField(0, new IntField(i / 2));
            // 0ã€2.5ã€5.0....22.5 æ¯ç»„ rows / 10 ä¸ª
            r.setField(1, new DoubleField((i % 10) * 2.5));
            // rows å„ä¸€æ¬¡
            r.setField(2, new StringField(String.valueOf(i)));
            return r;
        });
        Assert.assertNotNull(td);
    }




    @Test
    public void testEstimateSelectivity() throws DbException {
        TableState ts = TableStateView.getInstance().getTableState("tb");
        Assert.assertNotNull(ts);

        double v = ts.estimateSelectivity(0, Predicate.Op.LESS_THAN_OR_EQ, new IntField(rows));
        Debug.log("Selectivity æœ€ä¼˜å€¼ä¸º 1.0ï¼Œå®žé™…å€¼ï¼š%f", v);
        Assert.assertTrue(v > 0.9);

        v = ts.estimateSelectivity(0, Predicate.Op.NOT_EQUALS, new IntField(0));
        Debug.log("Selectivity æœ€ä¼˜å€¼ä¸º %fï¼Œå®žé™…å€¼ï¼š%f",(rows - 1.0) / rows * 1.0f ,v);
        Assert.assertTrue(v >= 0.8);

        v = ts.estimateSelectivity(0, Predicate.Op.LESS_THAN, new IntField((int) (rows * 0.4)));
        Debug.log("Selectivity æœ€ä¼˜å€¼ä¸º 0.8ï¼Œå®žé™…å€¼ï¼š%f", v);
        Assert.assertTrue(v > 0.7 && v < 0.9);

        v = ts.estimateSelectivity(1, Predicate.Op.LESS_THAN, new DoubleField(5.99));
        Debug.log("Selectivity æœ€ä¼˜å€¼ä¸º 0.3ï¼Œå®žé™…å€¼ï¼š%f", v);
        Assert.assertTrue(v > 0.18 && v < 0.43);
    }



    @Test
    public void testEstimateCard() throws DbException {
        TableState ts = TableStateView.getInstance().getTableState("tb");
        Assert.assertNotNull(ts);

        var v = ts.estimateSelectivity(0, Predicate.Op.LESS_THAN, new IntField((int) (rows * 0.4)));
        Debug.log("Selectivity æœ€ä¼˜å€¼ä¸º 0.8ï¼Œå®žé™…å€¼ï¼š%f", v);
        Assert.assertTrue(v > 0.7 && v < 0.9);

        int card = ts.estimateTableCardinality(v);
        Debug.log(card);
        Assert.assertTrue(Math.abs(card - rows * 0.8) <= rows * 0.2);
    }
}

