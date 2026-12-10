package novadb.log;

import novadb.common.Database;
import novadb.common.Debug;
import novadb.common.Pair;
import novadb.exception.DbException;

import java.io.IOException;
import java.util.Iterator;
import java.util.Random;

/**
 * æ£€æŸ¥ç‚¹æœºåˆ¶ï¼ŒæŽ¨è¿›è„é¡µï¼Œå¹¶è®°å½•æ£€æŸ¥ç‚¹ï¼Œ<strong>æ£€æŸ¥ç‚¹ä¸ºåˆ·ç›˜åŽå†…å­˜ä¸­è„é¡µæœ€å°çš„ LSN</strong>
 * <P>æ£€æŸ¥ç‚¹å…è®¸å› ä¸ºæŸäº›åŽŸå› è®¾ç½®çš„è¾ƒå°ï¼ˆä¾‹å¦‚ {@link novadb.storage.BufferPool#evictPage(long, boolean, boolean, boolean)}ï¼‰ï¼Œ
 * ä½†å®ƒä¸èƒ½ä¸èƒ½è·³è¿‡æŸäº›è„é¡µè®¾ç½®çš„è¾ƒå¤§ï¼Œè¿™ä¼šå¯¼è‡´æ¢å¤å‡ºé”™</P>
 *
 * @Author happysnaker
 * @Date 2022/11/30
 * @Email happysnaker@foxmail.com
 */
public class CheckPoint {
    /**
     * åŽå°çº¿ç¨‹è¿è¡Œé—´éš”ï¼ˆç§’ï¼‰
     */
    public static int RATE = 30;
    Random random = new Random();


    /**
     * æ¨¡ç³Šæ£€æŸ¥ç‚¹ï¼Œå°†éšæœºæŽ¨è¿›æ£€æŸ¥ç‚¹ï¼Œå¹¶å°è¯•é©±é€ä¸€äº›é¡µé¢ï¼ˆä½†å®ƒç»ä¸ä¿è¯ï¼‰
     */
    public synchronized void fuzzleCheckPoint() {
        Iterator<Pair<Long, DataPage>> it = Database.getLogBuffer().getFlushList();
        long ckp = -1;
        while (it.hasNext()) {
            Pair<Long, DataPage> next = it.next();
            try {
                Database.getBufferPool().unsafeFlushPage(next.getVal().getPageId());
                // å¦‚æžœå¤±è´¥ï¼Œæ— æ³•ç»§ç»­èµ°ä¸‹åŽ»
                ckp = next.getKey();
                if (random.nextInt(2) == 0) {
                    break;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        // ckp æ˜¯æ¯”æœ€åŽè½ç›˜é¡µé¢ LSN å¤§çš„ä¸‹ä¸€ä¸ªé‡åšæ—¥å¿—çš„ LSN
        // ä½†æ˜¯ï¼Œç”±äºŽæ—¥å¿—å¯èƒ½å·²ç»åˆ·ç›˜ï¼Œæˆ‘ä»¬ä¸çŸ¥é“ä¸‹ä¸€ä¸ªæ›´å¤§çš„æ—¥å¿—çš„ LSN
        // å› æ­¤æ£€æŸ¥ç‚¹å°±è®¾ç½®ä¸ºæœ€åŽè½ç›˜é¡µé¢ LSNï¼Œä»–åªè½åŽä¸€ä¸ªç‰ˆæœ¬ï¼Œæ¢å¤èµ·æ¥ä¹Ÿå¾ˆå¿«

        if (ckp != -1) {
            try {
                Database.getLogBuffer().pushCheckPoint(ckp);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }

            try {
                Database.getBufferPool().evictPage(1, true, true, false);
            } catch (DbException | IOException e) {
                e.printStackTrace();
            }
        }
    }


    /**
     * æ¿€çƒˆæ£€æŸ¥ç‚¹ï¼Œå°è¯•åˆ·æ–°æ‰€æœ‰é¡µé¢è½ç›˜ï¼Œ<B>ä»…æ•°æ®åº“å…³é—­æ—¶ä½¿ç”¨ï¼Œè°ƒç”¨æ­¤æ–¹æ³•æ—¶ï¼Œåº”ä¿è¯æ•°æ®åº“ä¸ä¼šç»§ç»­äº§ç”Ÿè„é¡µ</B>
     */
    public synchronized void sharkCheckPoint() {
        Debug.log("shark checkpoint started");
        long ckp = Database.getLogBuffer().getCurrentLsn();

        try {
            Database.getBufferPool().flushAllDirtyPages();
            // å¦‚æžœå¤±è´¥äº†èµ°ä¸ä¸‹åŽ»
            // å¦‚æžœæˆåŠŸäº†ï¼Œé‚£ä¹ˆè„é¡µè¢«å…¨éƒ¨åˆ·å›ž
            if (ckp != -1) {
                Debug.log("new checkpoint is " + ckp);
                Database.getLogBuffer().pushCheckPoint(ckp);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}

