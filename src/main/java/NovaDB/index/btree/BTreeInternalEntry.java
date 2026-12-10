package novadb.index.btree;

import novadb.index.EntryId;
import novadb.storage.Field;
import novadb.storage.PageId;
import novadb.storage.RecordId;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

/**
 * <P>B+ æ ‘å†…éƒ¨èŠ‚ç‚¹çš„æ¡ç›®</P>
 * <P>æ¡ç›®æ²¡æœ‰å®žçŽ° equals å’Œ hascode æ–¹æ³•</P>
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
@Data
public class BTreeInternalEntry {
    /**
     * æœ¬æ¡ç›®çš„ key
     * */
    @NonNull
    private Field key;

    /**
     * å·¦å­é¡µé¢id
     * */
    @NonNull
    private PageId leftChild;

    /**
     * å³å­é¡µé¢id
     * */
    @NonNull
    private PageId rightChild;

    /**
     * æœ¬æ¡ç›®çš„è®°å½• idï¼Œå¦‚æžœæ²¡æœ‰å­˜å‚¨åœ¨ä»»ä½•é¡µé¢ä¸Šåˆ™ä¸º null
     * */
    private EntryId entryId;
}

