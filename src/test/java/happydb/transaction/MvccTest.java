package novadb.transaction;

import novadb.TestBase;
import novadb.TestUtil;
import novadb.common.Database;
import novadb.index.Index;
import novadb.index.IndexType;
import novadb.log.LogBuffer;
import novadb.storage.DoubleField;
import novadb.storage.HeapPageManager;
import novadb.storage.Record;
import novadb.storage.TableDesc;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

/**
 * ä¸€äº›ç®€å•çš„ Mvcc æƒ…æ™¯æµ‹è¯•
 * @Author happysnaker
 * @Date 2022/12/3
 * @Email happysnaker@foxmail.com
 */
public class MvccTest extends TestBase {

    TableDesc td;

    HeapPageManager pm;

    Index index;

    LogBuffer logBuffer;

    TransactionManager tm;

    @Before
    public void setUp() throws Exception {
        td = TestUtil.createSimpleAndInsert(0, "tb", null);
        Database.getBufferPool().transactionReleaseLock(new TransactionId(0));

        pm = (HeapPageManager) Database.getCatalog().getPageManager("tb");
        index = Database.getCatalog().getIndex("tb", 0, IndexType.BTREE);
        logBuffer = Database.getLogBuffer();
        tm = Database.getTransactionManager();
    }


    /**
     * å¯é‡å¤è¯»çº§åˆ«ä¸‹ï¼Œäº‹åŠ¡ A æ’å…¥å…ƒç»„ï¼Œæœªæäº¤çŠ¶æ€ï¼Œäº‹åŠ¡ A å¯è§æ­¤å…ƒç»„ï¼Œä½†äº‹åŠ¡ B åº”è¯¥ä¸å¯è§
     */
    @Test
    public void condition1() throws Exception {
        Database.ISOLATION_LEVEL = ReadView.READ_REPEAT;
        TransactionId A = tm.begin();
        TransactionId B = tm.begin();

        TestUtil.insertAndRunLog(0, pm.malloc(), A);

        Assert.assertEquals(1, TestUtil.getRecordAr("tb", A).length);
        Assert.assertEquals(0, TestUtil.getRecordAr("tb", B).length);
    }

    /**
     * äº‹åŠ¡ A å…ˆäºŽäº‹åŠ¡ B å¼€å¯ï¼Œäº‹åŠ¡ B ç¬¬ä¸€æ¬¡æŸ¥è¯¢æ²¡æœ‰å…ƒç»„ï¼ŒéšåŽäº‹åŠ¡ A æ’å…¥å…ƒç»„ï¼Œ
     * äº‹åŠ¡ A æäº¤ã€‚äº‹åŠ¡ B ç»§ç»­æŸ¥è¯¢ï¼Œå¯é‡å¤è¯»çº§åˆ«ä¸‹ï¼Œäº‹åŠ¡ B åº”è¯¥ä¸å¯è§ï¼Œä½†è¯»å·²æäº¤çº§åˆ«ä¸‹ï¼Œå¯è§ï¼Œäº§ç”Ÿä¸å¯é‡å¤è¯»é—®é¢˜
     */
    @Test
    public void condition2() throws Exception {
        Database.ISOLATION_LEVEL = ReadView.READ_REPEAT;
        TransactionId A = tm.begin();
        TransactionId B = tm.begin();


        Assert.assertEquals(0, TestUtil.getRecordAr("tb", B).length);

        TestUtil.insertAndRunLog(0, pm.malloc(), A);
        tm.commit(A, false);

        Assert.assertEquals(0, TestUtil.getRecordAr("tb", B).length);

        Database.ISOLATION_LEVEL = ReadView.READ_COMMIT; // should create new read view
        Assert.assertEquals(1, TestUtil.getRecordAr("tb", B).length);
    }


    /**
     * äº‹åŠ¡ A æ’å…¥å…ƒç»„ xï¼Œç„¶åŽæäº¤ã€‚<br> äº‹åŠ¡ C å…ˆäºŽ äº‹åŠ¡ B å¼€å¯ï¼Œ
     * äº‹åŠ¡ B ä¿®æ”¹å…ƒç»„ x ä¸º yï¼Œæ­¤æ—¶äº‹åŠ¡ C åº”è¯¥çœ‹è§ x è€Œä¸æ˜¯ y <br>
     * äº‹åŠ¡ B åˆ é™¤å…ƒç»„ï¼Œäº‹åŠ¡ C åº”è¯¥ä»ç„¶çœ‹è§ x<br>
     * äº‹åŠ¡ B æäº¤ï¼Œè¯»å·²æäº¤åº”è¯¥çœ‹ä¸åˆ°å…ƒç»„ï¼Œè€Œå¯é‡å¤è¯»åº”è¯¥ç»§ç»­çœ‹åˆ° x
     */
    @Test
    public void condition3() throws Exception {
        Database.ISOLATION_LEVEL = ReadView.READ_REPEAT;
        TransactionId A = tm.begin();
        Record record = TestUtil.insertAndRunLog(0, pm.malloc(), A);
        tm.commit(A, false);

        TransactionId C = tm.begin();
        TransactionId B = tm.begin();

        Record update = record.clone();
        update.setField(1, new DoubleField(2.5));
        TestUtil.updateAndRunLog(record, update, B);

        TestUtil.assertRecordEquals(update, TestUtil.getRecordAr("tb", B)[0], true);
        TestUtil.assertRecordEquals(record, TestUtil.getRecordAr("tb", C)[0], true);

        Record delete = update.clone();
        delete.setValid(false);
        TestUtil.deleteAndRunLog(delete, B);

        Assert.assertEquals(0, TestUtil.getRecordAr("tb", B).length);
        TestUtil.assertRecordEquals(record, TestUtil.getRecordAr("tb", C)[0], true);

        tm.commit(B, false);

        TestUtil.assertRecordEquals(record, TestUtil.getRecordAr("tb", C)[0], true);

        Database.ISOLATION_LEVEL = ReadView.READ_COMMIT; // should create new read view
        Assert.assertEquals(0, TestUtil.getRecordAr("tb", C).length);
    }


}

