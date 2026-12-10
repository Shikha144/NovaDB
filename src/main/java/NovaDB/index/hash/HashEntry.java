package novadb.index.hash;

import novadb.common.ByteArray;
import novadb.common.ByteList;
import novadb.common.DbSerializable;
import novadb.index.EntryId;
import novadb.index.btree.BTreeLeafEntry;
import novadb.storage.Field;
import novadb.storage.PageId;
import novadb.storage.RecordId;
import novadb.storage.Type;
import lombok.Data;
import lombok.Getter;
import lombok.NonNull;
import lombok.Setter;

import java.text.ParseException;

/**
 *   å“ˆå¸Œæ¡ç›®èŠ‚ç‚¹å­˜å‚¨çš„æ¡ç›®ï¼Œç”± key å’ŒæŒ‡å‘è®°å½•çš„ RecordId ç»„æˆ
 *   <P>æ¡ç›®ä¸ä¼šå­˜å‚¨ tableNameï¼Œåªä¼šå­˜å‚¨ pageNumber å’Œ RecordNumber</P>
 *   <P>æ¡ç›®æ²¡æœ‰å®žçŽ° equals å’Œ hascode æ–¹æ³•</P>
 * @Author happysnaker
 * @Date 2023/1/4
 * @Email happysnaker@foxmail.com
 */
@Data
public class HashEntry implements DbSerializable {
    @NonNull
    private Field key;
    @NonNull
    private RecordId recordId;
    @Getter
    @Setter
    private EntryId entryId;
    @Getter
    private Type type;


    @Override
    public ByteArray serialized() {
        return new ByteList()
                .writeByteArray(key.serialized())
                .writeInt(recordId.getPid().getPageNumber())
                .writeInt(recordId.getRecordNumber());
    }


    /**
     * ä»Žå­—èŠ‚æ•°ç»„ä¸­è§£æž Entry
     *
     * @param byteAr    å­—èŠ‚æ•°ç»„
     * @param tableName ç´¢å¼•å¯¹åº”çš„è¡¨åï¼Œå¯é€šè¿‡ {@link novadb.common.Catalog#getTableNameFromIndexTableName(String)} èŽ·å–
     * @return è¿”å›žæ¡ç›®
     */
    public static HashEntry parse(ByteArray byteAr, Type type, String tableName) throws ParseException {
        Field key = type.parse(byteAr);
        int pageNumber = byteAr.readInt();
        int recordNumber = byteAr.readInt();
        return new HashEntry(key, new RecordId(new PageId(tableName, pageNumber), recordNumber));
    }
}

