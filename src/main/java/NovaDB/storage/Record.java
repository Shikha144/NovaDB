package novadb.storage;

import novadb.common.ByteArray;
import novadb.common.DbSerializable;
import novadb.log.UndoLogId;
import novadb.transaction.TransactionId;
import lombok.Getter;
import lombok.Setter;

import java.text.ParseException;
import java.util.Arrays;

/**
 * è¡Œè®°å½•ï¼ŒåŒ…å«ç”¨æˆ·è®°å½•å’Œéšè—å­—æ®µï¼Œè‹¥æ­¤è®°å½•æ˜¯ä¸€æ¡æŠ•å½±è®°å½•ï¼Œåˆ™éšè—å­—æ®µä¸Žè®°å½• ID æ— æ„ä¹‰
 *
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
public class Record implements DbSerializable, Cloneable {
    /**
     * å…ƒç»„å­˜å‚¨æ—¶éšè—å­—æ®µå¤§å°
     */
    public static final int HIDDEN_SIZE = 1 + 8 + 8;
    /**
     * ä¸Žæ­¤è®°å½•å…³è”çš„æ¨¡å¼
     */
    @Getter
    @Setter
    private TableDesc tableDesc;
    /**
     * è®°å½•çš„ ID
     */
    @Getter
    @Setter
    private RecordId recordId;
    /**
     * è®°å½•çš„éšè—å­—æ®µï¼Œæ ‡è¯†è®°å½•æ˜¯å¦æœ‰æ•ˆ
     */
    @Getter
    @Setter
    private boolean valid;
    /**
     * æŒ‡å‘å›žæ»šæ—¥å¿—çš„æŒ‡é’ˆï¼Œå¯ç”¨äºŽèŽ·å–ä¸Šä¸€ä¸ªç‰ˆæœ¬ï¼Œå¦‚æžœæ²¡æœ‰ï¼Œåˆ™ä¸º {@link UndoLogId#NULL_ID}
     */
    @Getter
    @Setter
    private UndoLogId logPointer;
    /**
     * ä¸Šä¸€æ¬¡ä¿®æ”¹æ­¤è®°å½•çš„äº‹åŠ¡ IDï¼Œå¦‚æžœæ²¡æœ‰ï¼Œåˆ™ä¸º -1ï¼Œè´Ÿç¼–å·çš„äº‹åŠ¡å¯¹æ‰€æœ‰äº‹åŠ¡å¯è§
     */
    @Getter
    @Setter
    private TransactionId lastModify;

    /**
     * å…ƒç»„çš„å€¼ï¼Œä¸Ž TupleDesc å¯¹åº”
     */
    @Getter
    @Setter
    private Field[] fieldAr;

    public Record(TableDesc td) {
        this.tableDesc = td;
        this.fieldAr = new Field[td.numFields()];

        this.logPointer = UndoLogId.NULL_ID;
        this.lastModify = new TransactionId(-1);
    }

    private long undoLogIdToLong(UndoLogId id) {
        long x = 0;
        x |= id.pid().getPageNumber();
        x <<= 32;
        x |= id.undoLogNumber();
        return x;
    }

    private UndoLogId longToUndoLogId(long x) {
        if (x == undoLogIdToLong(UndoLogId.NULL_ID)) {
            return UndoLogId.NULL_ID;
        }
        long mask = 0x00000000FFFFFFFF;
        int un = (int) (x & mask);
        int pn = (int) ((x >>> 32) & mask);
        return new UndoLogId(
                new PageId(this.getTableDesc().getTableName() + UndoLogId.UNDO_LOG_TABLE_NAME_SUFFIX, pn),
                un);
    }

    @Override
    public ByteArray serialized() {
        ByteArray byteAr = ByteArray.allocate(tableDesc.getRecordSize() + HIDDEN_SIZE);
        for (Field field : this.fieldAr) {
            byteAr.writeByteArray(field.serialized());
        }
        byteAr.writeByte((byte) (valid ? 1 : 0));
        byteAr.writeLong(undoLogIdToLong(logPointer));
        byteAr.writeLong(lastModify.getXid());
        return byteAr;
    }

    /**
     * ä»Žå­—èŠ‚æ•°ç»„ä¸­ååºåˆ—åŒ–å¡«å……å­—æ®µå€¼ï¼Œæ­¤æ–¹æ³•å°†é¡ºåºæŽ¨è¿›è¯»å–ç‚¹
     * @param byteAr åŒ…å«å­—æ®µå€¼çš„å­—èŠ‚æ•°ç»„
     * @throws ParseException è§£æžå¼‚å¸¸
     */
    public void deserialize(ByteArray byteAr) throws ParseException {
        for (int i = 0; i < tableDesc.numFields(); i++) {
            Field field = tableDesc.getFieldType(i).parse(byteAr);
            this.setField(i, field);
        }
        setValid(byteAr.readByte() == 1);
        setLogPointer(longToUndoLogId(byteAr.readLong()));
        setLastModify(new TransactionId(byteAr.readLong()));
    }


    /**
     * æ›´æ”¹æ­¤å…ƒç»„çš„ç¬¬ i ä¸ªå­—æ®µçš„å€¼ã€‚
     *
     * @param i è¦æ›´æ”¹çš„å­—æ®µçš„ç´¢å¼•ã€‚å®ƒå¿…é¡»æ˜¯ä¸€ä¸ªæœ‰æ•ˆçš„ç´¢å¼•ã€‚
     * @param f æ–°çš„å­—æ®µå€¼
     */
    public void setField(int i, Field f) {
        if (tableDesc.getFieldType(i) != f.getType()) {
            throw new IllegalArgumentException("ç±»åž‹ä¸åŒ¹é…");
        }
        this.fieldAr[i] = f;
    }

    /**
     * @param i è¦è¿”å›žçš„å­—æ®µç´¢å¼•ã€‚å¿…é¡»æ˜¯æœ‰æ•ˆç´¢å¼•ã€‚
     * @return ç¬¬ i ä¸ªå­—æ®µçš„å€¼ï¼Œå¦‚æžœå°šæœªè®¾ç½®ï¼Œåˆ™ä¸º nullã€‚
     */
    public Field getField(int i) {
        return this.fieldAr[i];
    }

    /**
     * èŽ·å–æ­¤å…ƒç»„çš„å­—æ®µæ•°ï¼Œä¸åŒ…å«éšè—å­—æ®µ
     * @return æ­¤å…ƒç»„çš„å­—æ®µæ•°
     */
    public int getNumFields() {
        return fieldAr.length;
    }

    /**
     * æ³¨æ„ï¼Œè¿™é‡Œæ²¡æœ‰ä½¿ç”¨ RecordId ä½œä¸ºæ ‡è¯†ï¼Œå› ä¸ºè®°å½•å¯èƒ½ä½œä¸ºé€»è¾‘è®°å½•ï¼Œä¸ä¸€å®šåŒ…å« ID
     * @param o
     * @return
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Record record)) return false;

        // Probably incorrect - comparing Object[] arrays with Arrays.equals
        return Arrays.equals(getFieldAr(), record.getFieldAr());
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(getFieldAr());
    }

    @Override
    public String toString() {
        return "Record{" +
                "tableDesc=" + tableDesc +
                ", fieldAr=" + Arrays.toString(fieldAr) +
                '}';
    }

    @Override
    public Record clone() {
        try {
            Record clone = (Record) super.clone();
            clone.setRecordId(recordId);
            clone.setValid(valid);
            clone.setTableDesc(tableDesc);
            clone.setLogPointer(new UndoLogId(logPointer.pid(), logPointer.undoLogNumber()));
            clone.setLastModify(new TransactionId(lastModify.getXid()));
            clone.setFieldAr(fieldAr.clone());
            return clone;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError();
        }
    }
}

