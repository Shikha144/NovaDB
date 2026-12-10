package novadb.index;

import java.util.HashSet;
import java.util.Set;

/**
 * ç´¢å¼•ç±»åž‹ï¼Œè¯·æ³¨æ„ï¼Œ<b>UNIQUE ä»…ä»…åªæ˜¯ä¸ªé€»è¾‘æ ‡è¯†ç¬¦ï¼Œå¹¶ä¸å­˜åœ¨å¯¹åº”çš„ç´¢å¼•æ–‡ä»¶ï¼Œå®žé™…çš„ç´¢å¼•æ–‡ä»¶åªæœ‰ BTREE å’Œ HASH ä¸¤ç§</b>ï¼Œ
 * NovaDB ä¸å…è®¸åŒä¸€ç§ç´¢å¼•åŒæ—¶å­˜åœ¨æ™®é€šç´¢å¼•å’Œå”¯ä¸€ç´¢å¼•
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
public enum IndexType {
    /**
     * æ˜¯å¦ä¸ºä¸»é”®ç´¢å¼•ï¼Œä¸»é”®ç´¢å¼•ä¸€å®šæ˜¯å”¯ä¸€ B+ æ ‘ç´¢å¼•
     */
    PRIMARY_KEY,
    /**
     * B+ æ ‘ç´¢å¼•
     */
    BTREE,
    /**
     * å“ˆå¸Œç´¢å¼•
     */
    HASH,
    /**
     * å”¯ä¸€ç´¢å¼•ï¼Œå¦‚æžœä¸€ä¸ªå­—æ®µæ˜¯ BTREE_UNIQUEï¼Œé‚£ä¹ˆå®ƒä¸€å®šä¹Ÿæ˜¯ BTREE
     */
    BTREE_UNIQUE,
    /**
     * å”¯ä¸€ç´¢å¼•ï¼Œå¦‚æžœä¸€ä¸ªå­—æ®µæ˜¯ HASH_UNIQUEï¼Œé‚£ä¹ˆå®ƒä¸€å®šä¹Ÿæ˜¯ HASH
     */
    HASH_UNIQUE;

    /**
     * å°†ç´¢å¼•é›†åˆè½¬æ¢ä¸ºä¸€ä¸ªæ•´æ•°, byte è™½ç„¶èŠ‚çœç©ºé—´ï¼Œä½†åªèƒ½è¡¨ç¤ºå…«ç§ç±»åž‹ï¼Œæ¯”è¾ƒå±€é™
     * @param indexTypeSet ç´¢å¼•é›†åˆ
     * @return ä¸€ä¸ªåŒ…å«äº†ç´¢å¼•ç±»åž‹é›†åˆä¿¡æ¯çš„æ•´æ•°
     */
    public static int indexSetToInt(Set<IndexType> indexTypeSet) {
        IndexType[] values = values();
        int mask = 0;
        for (int i = 0; i < values.length; i++) {
            if (indexTypeSet.contains(values[i])) {
                mask |= (1 << i);
            }
        }
        return mask;
    }

    /**
     * å°†åŒ…å«ç´¢å¼•ç±»åž‹é›†åˆçš„æ•´æ•°åè§£æžä¸ºç´¢å¼•ç±»åž‹é›†åˆ
     * @param indexType ä¸€ä¸ªæ•´è‚ƒ
     * @return ç´¢å¼•ç±»åž‹é›†åˆ
     */
    public static Set<IndexType> intToIndexSet(int indexType) {
        Set<IndexType> ans = new HashSet<>();
        IndexType[] values = values();
        for (int i = 0; i < values.length; i++) {
            if ((indexType & (1 << i)) != 0) {
                ans.add(values[i]);
            }
        }
        return ans;
    }
}

