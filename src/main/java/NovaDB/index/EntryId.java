package novadb.index;

import novadb.storage.PageId;
import lombok.Data;
import lombok.NonNull;

/**
 * è¡¨ç¤ºç´¢å¼•æ¡ç›®çš„ IDï¼Œä¸Ž {@link novadb.storage.RecordId} æ˜¯ä¸€è‡´çš„ï¼Œä¸ºäº†åŒºåˆ†è¡Œè®°å½•å’Œæ¡ç›®ï¼Œæˆ‘ä»¬åˆ›å»ºäº†è¿™ä¸ªç±»
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
@Data
public class EntryId {
    @NonNull
    private PageId pid;
    @NonNull
    private int entryNumber;
}

