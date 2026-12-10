package novadb.optimizer;

import novadb.common.Pair;
import novadb.execution.Predicate;
import novadb.storage.Field;

import java.io.Serializable;
import java.util.List;

/**
 * æŸä¸ªå­—æ®µä¸Šçš„æŸ¥è¯¢ç›´æ–¹å›¾
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public interface Histogram extends Serializable {

    /**
     * å‘ç›´æ–¹å›¾ä¸­æ·»åŠ ä¸€ä¸ªå­—æ®µï¼Œå¦‚æžœè¿™ä¸ªå­—æ®µè¶…è¿‡ç›´æ–¹å›¾æœ€å¤§æœ€å°èŒƒå›´ï¼Œä»–åº”è¯¥è¢«è§†ä¸ºæœ€å¤§å€¼æˆ–æœ€å°å€¼
     * @param field å­—æ®µ
     */
    void addValue(Field field);


    /**
     * å‘ç›´æ–¹å›¾ä¸­ç§»é™¤ä¸€ä¸ªå­—æ®µï¼Œå¦‚æžœè¿™ä¸ªå­—æ®µè¶…è¿‡ç›´æ–¹å›¾æœ€å¤§æœ€å°èŒƒå›´ï¼Œä»–åº”è¯¥è¢«è§†ä¸ºæœ€å¤§å€¼æˆ–æœ€å°å€¼
     * @param field å­—æ®µ
     */
    void deleteValue(Field field);

    /**
     * ç»™å®šä¸€ä¸ªè°“è¯å’Œä¸€ä¸ªæ“ä½œæ•°ï¼Œç”¨äºŽè¯„ä¼°é€‰æ‹©æ€§ï¼Œä¾‹å¦‚è°“è¯ä¸Žæ“ä½œæ•°ä¸º {@link novadb.execution.Predicate.Op#GREATER_THAN} å’Œ 10ï¼Œ
     * å¦‚æžœè¡¨ä¸­æœ‰ä¸€åŠçš„å…ƒç»„åœ¨ç›´æ–¹å›¾å­—æ®µä¸Šå¤§äºŽ 10ï¼Œåˆ™é€‰æ‹©æ€§ä¸º 0.5ï¼Œæ³¨æ„ï¼Œé€‰æ‹©æ€§åªæ˜¯ä¸ªé¢„ä¼°çš„æ¦‚å¿µï¼Œä»–ä¸ä¸€å®šä¸¥æ ¼å‡†ç¡®
     * @param op æ“ä½œç¬¦
     * @param operand æ“ä½œæ•°
     * @return é€‰æ‹©æ€§
     */
    double estimateSelectivity(Predicate.Op op, Field operand);

    /**
     * èŽ·å–æ­¤ç›´æ–¹å›¾ä¸­çš„ç›´æ–¹å¯¹
     * @return ç›´æ–¹å¯¹
     */
    List<Pair<Field, Integer>> getHistogramPair();
}

