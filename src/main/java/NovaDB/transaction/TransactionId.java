package novadb.transaction;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * äº‹åŠ¡ IDï¼Œä»¥ä¸€ä¸ªé•¿æ•´æ•°å”¯ä¸€æ ‡è¯†ï¼Œç”¨æˆ·äº‹åŠ¡ä»Žé›¶å¼€å§‹ï¼Œå°äºŽé›¶çš„äº‹åŠ¡ ID å¯ç”¨ä½œå…¶ä»–ç”¨é€”
 * @Author happysnaker
 * @Date 2022/11/16
 * @Email happysnaker@foxmail.com
 */
@Data
public class TransactionId {
    @NonNull
    private long xid;
}

