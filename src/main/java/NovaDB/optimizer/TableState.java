package novadb.optimizer;

import novadb.common.Database;
import novadb.common.Pair;
import novadb.exception.DbException;
import novadb.execution.BTreeSeqScan;
import novadb.execution.OpIterator;
import novadb.execution.Predicate;
import novadb.storage.*;
import novadb.storage.Record;
import novadb.transaction.TransactionId;
import lombok.Getter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static novadb.execution.Aggregator.toDouble;

/**
 * åŒ…å«æŸä¸ªè¡¨æ‰€æœ‰å­—æ®µçš„ç›´æ–¹å›¾ï¼Œå¹¶èƒ½ç»™å‡º IO ä»£ä»·ä»¥åŠé¢„ä¼°åŸºæ•°
 *
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public class TableState {
    /**
     * TableState ç”¨æ¥æŸ¥è¯¢çš„è¡¨çš„è¶…çº§äº‹åŠ¡
     */
    private static final TransactionId TABLE_STATE_SUPER_TRANSACTION = new TransactionId(-8848);
    /**
     * ç›´æ–¹å›¾çš„æ¡¶æ•°
     */
    public static final int NUM_HIST_BINS = 200;

    @Getter
    private final String tableName;
    @Getter
    private final int ioCostFactorPerPage;

    private final Map<Integer, Histogram> histogramMap = new HashMap<>();

    @Getter
    private volatile int numRecords;

    /**
     * åœ¨æŸä¸ªè¡¨ä¸Šåˆ›å»º TableState
     *
     * @param tableName           ç»™å®šçš„è¡¨
     * @param ioCostFactorPerPage ä½¿ IO æˆæœ¬ä¸Ž CPU æˆæœ¬å…·å¤‡å¯æ¯”æ€§ï¼Œæ¯é¡µçš„ IO æˆæœ¬éœ€è¦ä¹˜ä¸Šæ­¤å› å­
     */
    public TableState(String tableName, int ioCostFactorPerPage) throws DbException {
        this.tableName = tableName;
        this.ioCostFactorPerPage = ioCostFactorPerPage;

        OpIterator iterator = new BTreeSeqScan(TABLE_STATE_SUPER_TRANSACTION, tableName, null, null);
        iterator.open();
        Record[] records = iterator.getRecordAr();


        Map<Integer, double[]> minMaxMap = new HashMap<>();
        for (Record record : records) {
            for (int i = 0; i < record.getNumFields(); i++) {
                if (record.getTableDesc().getFieldType(i) == Type.STRING_TYPE) {
                    this.histogramMap.put(i, new StringHistogram(NUM_HIST_BINS));
                    continue;
                }

                double val = toDouble(record.getField(i).getObject());
                minMaxMap.putIfAbsent(i, new double[]{val, val});
                minMaxMap.put(i, new double[]{Math.min(val, minMaxMap.get(i)[0]), Math.max(val, minMaxMap.get(i)[1])});
            }
        }


        // æ ¹æ®æœ€å¤§æœ€å°å€¼åˆå§‹åŒ– INT æˆ– Double ç›´æ–¹å›¾
        // è¦æ³¨æ„ï¼Œå¯èƒ½è¡¨ä¸­æ²¡æœ‰å…ƒç»„ï¼Œå› æ­¤ histogramMap.get(i) å¯èƒ½ä¸º null
        for (Map.Entry<Integer, double[]> it : minMaxMap.entrySet()) {
            var min = it.getValue()[0];
            var max = it.getValue()[1];
            int key = it.getKey();
            if (records[0].getTableDesc().getFieldType(key) == Type.INT_TYPE) {
                histogramMap.put(key, new IntHistogram(NUM_HIST_BINS, (int) min, (int) max + 1));
            } else {
                histogramMap.put(key, new DoubleHistogram(NUM_HIST_BINS, min, max + 1));
            }
        }

        // æž„å»ºå¥½äº†ä¹‹åŽå†æ·»åŠ å€¼è¿›åŽ»
        for (Record record : records) {
            insertRecord(record);
        }
    }


    /**
     * ç»™å‡ºæ‰«æè¡¨çš„é¢„ä¼°æˆæœ¬ã€‚<P>
     * åœ¨æ­¤é¡¹ç›®ä¸­ï¼Œä¸è€ƒè™‘ç´¢å¼•ã€ç¼“å­˜ç­‰å…¶ä»–æ¡ä»¶ï¼Œæ‰«ææˆæœ¬æ€»æ˜¯ç­‰äºŽé¡µçš„æ•°é‡ä¹˜ä»¥ {@link #ioCostFactorPerPage}
     *
     * @return æ‰«æè¡¨çš„ä¼°è®¡æˆæœ¬ã€‚
     */
    public double estimateScanCost() {
        try {
            return ((HeapPageManager) Database.getCatalog().getPageManager(tableName)).numPages() * ioCostFactorPerPage;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    /**
     * å¦‚æžœåº”ç”¨äº†å…·æœ‰é€‰æ‹©æ€§ selectivityFactor çš„è°“è¯ï¼Œåˆ™æ­¤æ–¹æ³•è¿”å›žå…³ç³»ä¸­å…ƒç»„çš„æ•°é‡ã€‚
     *
     * @param selectivityFactor ä»»ä½•è°“è¯å¯¹è¡¨çš„é€‰æ‹©æ€§
     * @return å…·æœ‰æŒ‡å®š selectivityFactor çš„æ‰«æçš„ä¼°è®¡åŸºæ•°
     */
    public int estimateTableCardinality(double selectivityFactor) {
        // é€‰æ‹©çš„å¯èƒ½æ€§ * æ€»å…ƒç»„æ•°
        return (int) (selectivityFactor * this.numRecords);
    }

    /**
     * ä¼°è®¡è°“è¯ <tt>field op constant<tt> åœ¨è¡¨ä¸Šçš„é€‰æ‹©æ€§ã€‚
     *
     * @param field    è°“è¯èŒƒå›´çš„å­—æ®µ
     * @param op       è°“è¯ä¸­çš„é€»è¾‘è¿ç®—
     * @param constant ä¸Žå­—æ®µè¿›è¡Œæ¯”è¾ƒçš„å€¼
     * @return ä¼°è®¡çš„é€‰æ‹©æ€§ï¼ˆæ»¡è¶³è°“è¯çš„å…ƒç»„çš„åˆ†æ•°ï¼‰
     */
    public double estimateSelectivity(int field, Predicate.Op op, Field constant) {
        if (histogramMap.get(field) == null) {
            return 0;
        }
        return histogramMap.get(field).estimateSelectivity(op, constant);
    }

    /**
     * æ·»åŠ å…ƒç»„åŽåŠ¨æ€ç»´æŠ¤ç›´æ–¹å›¾
     *
     * @param record
     */
    public synchronized void insertRecord(Record record) {
        for (int i = 0; i < record.getNumFields(); i++) {
            if (histogramMap.get(i) != null) {
                histogramMap.get(i).addValue(record.getField(i));
            }
        }
        this.numRecords++;
    }


    /**
     * åˆ é™¤å…ƒç»„åŽåŠ¨æ€ç»´æŠ¤ç›´æ–¹å›¾
     *
     * @param record
     */
    public synchronized void deleteRecord(Record record) {
        for (int i = 0; i < record.getNumFields(); i++) {
            if (histogramMap.get(i) != null) {
                histogramMap.get(i).deleteValue(record.getField(i));
            }
        }
        this.numRecords--;
    }

    /**
     * è¿”å›žæŸä¸ªå­—æ®µä¸Šçš„ç›´æ–¹å¯¹
     *
     * @param field å­—æ®µä¸‹æ ‡
     * @return ç›´æ–¹å¯¹
     */
    public List<Pair<Field, Integer>> getHistogramPair(int field) {
        if (histogramMap.get(field) == null) {
            return new ArrayList<>();
        }
        return histogramMap.get(field).getHistogramPair();
    }
}

