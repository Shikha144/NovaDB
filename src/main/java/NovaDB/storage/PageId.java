package novadb.storage;

import lombok.Data;
import lombok.NonNull;

/**
 * é¡µé¢ IDï¼Œä¸€ä¸ªé¡µç”±è¡¨åå’Œé¡µå·å”¯ä¸€æ ‡è¯†
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
@Data
public class PageId {
    @NonNull
    private String tableName;

    @NonNull
    private int pageNumber;
}

