package novadb.storage;

import lombok.Data;
import lombok.Getter;
import lombok.NonNull;

/**
 * è¡Œè®°å½•çš„ IDï¼Œä»¥é¡µå·å’Œæ’æ§½å·å”¯ä¸€æ ‡è¯†
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
@Data
public class RecordId {
    @NonNull
    @Getter
    private PageId pid;
    @NonNull
    private int recordNumber;
}

