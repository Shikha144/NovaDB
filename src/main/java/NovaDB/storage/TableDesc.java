package novadb.storage;

import novadb.common.ByteArray;
import novadb.common.ByteList;
import novadb.common.DbSerializable;
import novadb.index.IndexType;
import lombok.Getter;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * è¡¨çš„æ¨¡å¼ï¼ŒåŒ…å«è®°å½•æ¨¡å¼ã€ç´¢å¼•ç±»åž‹ç­‰ä¿¡æ¯ï¼Œæ­¤ç±»ä¸ä¸€å®šè¡¨ç¤ºå®žé™…çš„è¡¨ï¼Œä¹Ÿå¯èƒ½è¡¨ç¤ºè¯¸å¦‚è¿žæŽ¥æŠ•å½±åŽçš„é€»è¾‘è¡¨ï¼Œè¿™ç§æƒ…å†µä¸‹ï¼Œæ­¤ç±»çš„ {@link #tableName} ä¸ºç©º
 * <p><strong>æ­¤ç±»ä¸åŒ…å«ä»»ä½•éšè—å­—æ®µçš„æè¿°ï¼Œè¿™äº›å­—æ®µæ˜¯çº¦å®šä¿—æˆçš„</strong></p>
 *
 * @Author happysnaker
 * @Date 2022/11/16
 * @Email happysnaker@foxmail.com
 */
public class TableDesc implements DbSerializable {
    /**
     * 4 å­—èŠ‚çš„é•¿åº¦åŠ ä¸Šä¸€ä¸ªå­—ç¬¦ä¸²ï¼Œå­—ç¬¦ä¸²å½¢å¼ä¸¥æ ¼éµå¾ª table_name (field_name field_type index_type) (field_name field_type index_type) ...
     */
    @Override
    public ByteArray serialized() {
        StringBuilder sb = new StringBuilder();
        sb.append(tableName).append(" ");
        for (TDItem item : this.items) {
            sb.append("(")
                    .append(item.fieldName)
                    .append(" ")
                    .append(item.fieldType)
                    .append(" ")
                    .append(item.indexType)
                    .append(") ");
        }
        String s = sb.toString().trim();
        return new ByteList()
                .writeInt(s.getBytes(StandardCharsets.UTF_8).length)
                .writeString(s);
    }


    /**
     * ä¸€ä¸ªå¸®åŠ©ç±»ï¼Œæ–¹ä¾¿æ•´ç†å„ä¸ªå­—æ®µçš„ä¿¡æ¯
     *
     * @param fieldType å­—æ®µç±»åž‹
     * @param fieldName å­—æ®µåç§°
     * @param indexType ç´¢å¼•ç±»åž‹
     */
    public record TDItem(Type fieldType, String fieldName, int indexType) implements Serializable {
        public String toString() {
            return String.format("%s (%s %d)", fieldType, fieldName, indexType);
        }
    }

    /**
     * å…ƒç»„çš„å­—æ®µæ•°ç»„
     */
    @Getter
    private final TDItem[] items;
    /**
     * è¡¨å
     */
    @Getter
    private final String tableName;

    /**
     * @return ä¸€ä¸ªè¿­ä»£å™¨ï¼Œè¿­ä»£åŒ…å«åœ¨æ­¤ TableDesc ä¸­çš„æ‰€æœ‰å­—æ®µ TDItems
     */
    public Iterator<TDItem> iterator() {
        return Arrays.stream(items).iterator();
    }


    /**
     * åˆ›å»ºä¸€ä¸ªæ–°çš„ TableDescï¼Œå…¶ typeAr.length å­—æ®µå…·æœ‰æŒ‡å®šç±»åž‹çš„å­—æ®µï¼Œä»¥åŠå…³è”çš„å­—æ®µåç§°å­—æ®µã€‚
     *
     * @param typeAr  æŒ‡å®šæ­¤ TableDesc ä¸­å­—æ®µçš„æ•°é‡å’Œç±»åž‹çš„æ•°ç»„ã€‚å®ƒå¿…é¡»è‡³å°‘åŒ…å«ä¸€ä¸ªæ¡ç›®ã€‚
     * @param fieldAr æŒ‡å®šå­—æ®µåç§°çš„æ•°ç»„ã€‚
     * @param indexAr æŒ‡å®šå­—æ®µçš„ç´¢å¼•ç±»åž‹æ•°ç»„
     */
    public TableDesc(String tableName, String[] fieldAr, Type[] typeAr, int[] indexAr) {
        assert typeAr.length == fieldAr.length;
        this.tableName = tableName;
        this.items = new TDItem[typeAr.length];
        for (int i = 0; i < typeAr.length; i++) {
            this.items[i] = new TDItem(typeAr[i], fieldAr[i], indexAr[i]);
        }
    }

    /**
     * åˆ›å»ºä¸€ä¸ªæ–°çš„ TableDescï¼Œå…¶ typeAr.length å­—æ®µå…·æœ‰æŒ‡å®šç±»åž‹çš„å­—æ®µï¼Œä»¥åŠå…³è”çš„å­—æ®µåç§°å­—æ®µã€‚
     *
     * @param typeAr  æŒ‡å®šæ­¤ TableDesc ä¸­å­—æ®µçš„æ•°é‡å’Œç±»åž‹çš„æ•°ç»„ã€‚å®ƒå¿…é¡»è‡³å°‘åŒ…å«ä¸€ä¸ªæ¡ç›®ã€‚
     * @param fieldAr æŒ‡å®šå­—æ®µåç§°çš„æ•°ç»„ã€‚
     * @param indexAr æŒ‡å®šå­—æ®µçš„ç´¢å¼•ç±»åž‹æ•°ç»„
     */
    public TableDesc(String[] fieldAr, Type[] typeAr, int[] indexAr) {
        this(null, fieldAr, typeAr, indexAr);
    }

    /**
     * åˆ›å»ºä¸€ä¸ªæ–°çš„æŠ•å½± TableDescï¼Œæ­¤ td ä¸ºé€»è¾‘æŠ•å½±è¡¨ï¼Œç´¢å¼•ä¸Žè¡¨åä¸ºç©º
     *
     * @param typeAr  æŒ‡å®šæ­¤ TableDesc ä¸­å­—æ®µçš„æ•°é‡å’Œç±»åž‹çš„æ•°ç»„ã€‚å®ƒå¿…é¡»è‡³å°‘åŒ…å«ä¸€ä¸ªæ¡ç›®ã€‚
     * @param fieldAr æŒ‡å®šå­—æ®µåç§°çš„æ•°ç»„ã€‚
     */
    public TableDesc(String[] fieldAr, Type[] typeAr) {
        this(null, fieldAr, typeAr, new int[typeAr.length]);
    }


    /**
     * @return æ­¤ TableDesc ä¸­çš„å­—æ®µæ•°ï¼Œ<strong>ä¸åŒ…å«éšè—å­—æ®µ</strong>
     */
    public int numFields() {
        return this.items.length;
    }

    /**
     * èŽ·å–æ­¤ TableDesc çš„ç¬¬ i ä¸ªå­—æ®µçš„å­—æ®µåç§°ã€‚
     *
     * @param i è¦è¿”å›žçš„å­—æ®µåç§°çš„ç´¢å¼•ã€‚å®ƒå¿…é¡»æ˜¯ä¸€ä¸ªæœ‰æ•ˆçš„ç´¢å¼•ã€‚
     * @return ç¬¬ i ä¸ªå­—æ®µçš„åç§°
     * @throws NoSuchElementException å¦‚æžœ i ä¸æ˜¯æœ‰æ•ˆçš„å­—æ®µå¼•ç”¨ã€‚
     */
    public String getFieldName(int i) throws NoSuchElementException {
        if (i < 0 || i >= this.items.length) {
            throw new NoSuchElementException();
        }
        return this.items[i].fieldName;
    }

    /**
     * èŽ·å–æ­¤ TableDesc çš„ç¬¬ i ä¸ªå­—æ®µçš„ç±»åž‹ã€‚
     *
     * @param i è¦èŽ·å–ç±»åž‹çš„å­—æ®µçš„ç´¢å¼•ã€‚å®ƒå¿…é¡»æ˜¯ä¸€ä¸ªæœ‰æ•ˆçš„ç´¢å¼•ã€‚
     * @return ç¬¬ i ä¸ªå­—æ®µçš„ç±»åž‹
     * @throws NoSuchElementException å¦‚æžœ i ä¸æ˜¯ä¸€ä¸ªæœ‰æ•ˆçš„å­—æ®µå¼•ç”¨ã€‚
     */
    public Type getFieldType(int i) throws NoSuchElementException {
        if (i < 0 || i >= this.items.length) {
            throw new NoSuchElementException();
        }
        return this.items[i].fieldType;
    }


    /**
     * èŽ·å–æ­¤ TableDesc çš„ç¬¬ i ä¸ªå­—æ®µçš„ç´¢å¼•ç±»åž‹ã€‚
     *
     * @param i è¦èŽ·å–ç±»åž‹çš„å­—æ®µçš„ç´¢å¼•ã€‚å®ƒå¿…é¡»æ˜¯ä¸€ä¸ªæœ‰æ•ˆçš„ç´¢å¼•ã€‚
     * @return ç¬¬ i ä¸ªå­—æ®µçš„ç´¢å¼•ç±»åž‹
     * @throws NoSuchElementException å¦‚æžœ i ä¸æ˜¯ä¸€ä¸ªæœ‰æ•ˆçš„å­—æ®µå¼•ç”¨ã€‚
     */
    public int getIndexType(int i) throws NoSuchElementException {
        if (i < 0 || i >= this.items.length) {
            throw new NoSuchElementException();
        }
        return this.items[i].indexType;
    }

    /**
     * è¿”å›žæ­¤æ¨¡å¼ä¸­ä¸»é”®çš„å­—æ®µç´¢å¼•
     *
     * @return ä¸»é”®çš„å­—æ®µç´¢å¼•
     * @throws NoSuchElementException å¦‚æžœæ²¡æœ‰ä¸»é”®
     */
    public int getPrimaryKeyFieldIndex() throws NoSuchElementException {
        for (int i = 0; i < items.length; i++) {
            if (this.items[i].fieldName != null && IndexType.intToIndexSet(items[i].indexType).contains(IndexType.PRIMARY_KEY)) {
                return i;
            }
        }
        throw new NoSuchElementException();
    }

    /**
     * æŸ¥æ‰¾å…·æœ‰ç»™å®šåç§°çš„å­—æ®µçš„ç´¢å¼•ã€‚
     *
     * @param name å­—æ®µåç§°ã€‚
     * @return ç¬¬ä¸€ä¸ªå…·æœ‰ç»™å®šåç§°çš„å­—æ®µçš„ç´¢å¼•ã€‚
     * @throws NoSuchElementException å¦‚æžœæ²¡æœ‰æ‰¾åˆ°å…·æœ‰åŒ¹é…åç§°çš„å­—æ®µã€‚
     */
    public int fieldNameToIndex(String name) throws NoSuchElementException {
        for (int i = 0; i < this.items.length; i++) {
            if (this.items[i].fieldName != null && this.items[i].fieldName.equals(name)) {
                return i;
            }
        }
        throw new NoSuchElementException();
    }

    /**
     * æ­¤æ–¹æ³•é€‚ç”¨äºŽè®¡ç®—é¡µé¢åŒ…å«çš„å…ƒç»„æ•°é‡ï¼Œè¯·æ³¨æ„ï¼Œå› ä¸º<strong>è¿”å›žçš„å¤§å°ä¸åŒ…å«éšè—å­—æ®µçš„å¤§å°</strong>
     *
     * @return ä¸Žæ­¤ TableDesc å¯¹åº”çš„å…ƒç»„çš„å¤§å°ï¼ˆä»¥å­—èŠ‚ä¸ºå•ä½ï¼‰
     */
    public int getRecordSize() {
        int size = 0;
        for (TDItem tdItem : this.items) {
            size += tdItem.fieldType.getLen();
        }
        return size;
    }


    /**
     * å°†ä¸¤ä¸ª TableDesc åˆå¹¶ä¸ºä¸€ä¸ªï¼Œå…·æœ‰ td1.numFields + td2.numFields å­—æ®µï¼Œåœ¨è¿žæŽ¥çš„æ—¶å€™å¯èƒ½æœ‰ç”¨ï¼Œåˆå¹¶åŽçš„è¡¨åå°†ç½®ç©º
     *
     * @param td1 å…·æœ‰æ–° TableDesc çš„ç¬¬ä¸€ä¸ªå­—æ®µçš„ TableDesc
     * @param td2 å…·æœ‰ TableDesc çš„æœ€åŽä¸€ä¸ªå­—æ®µçš„ TableDesc
     * @return æ–°çš„ TableDesc
     */
    public static TableDesc merge(TableDesc td1, TableDesc td2) {
        int len = td1.items.length + td2.items.length;
        Type[] typeAr = new Type[len];
        String[] fieldAr = new String[len];
        int[] indexAr = new int[len];
        int index = 0;
        for (TDItem tdItem : td1.items) {
            typeAr[index] = tdItem.fieldType;
            fieldAr[index] = tdItem.fieldName;
            indexAr[index] = tdItem.indexType;
            index++;
        }
        for (TDItem tdItem : td2.items) {
            typeAr[index] = tdItem.fieldType;
            fieldAr[index] = tdItem.fieldName;
            indexAr[index] = tdItem.indexType;
            index++;
        }
        return new TableDesc(null, fieldAr, typeAr, indexAr);
    }


    public String toString() {
        if (this.items.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (TDItem tdItem : this.items) {
            sb.append(String.format("%s(%s-%d), ", tdItem.fieldType.toString(), tdItem.fieldName, tdItem.indexType));
        }
        return sb.substring(0, sb.length() - 2);
    }


}


