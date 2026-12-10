package novadb.execution;

import novadb.storage.Record;
import lombok.Getter;

import java.io.Serializable;

/**
 * @Author happysnaker
 * @Date 2022/11/23
 * @Email happysnaker@foxmail.com
 */
public record JoinPredicate(@Getter int field1, @Getter Predicate.Op op, @Getter int field2) implements Serializable {

    /**
     * æž„é€ å‡½æ•°â€”â€”åœ¨ä¸¤ä¸ªå…ƒç»„çš„ä¸¤ä¸ªå­—æ®µä¸Šåˆ›å»ºä¸€ä¸ªæ–°è°“è¯ã€‚
     * <p>
     * ä¾‹å¦‚ <code>SELECT * FROM a, b WHERE a.x = b.y</code> ä¸­ï¼Œ
     * x æ˜¯ç¬¬ä¸€ä¸ªè¡¨çš„å­—æ®µï¼Œy æ˜¯ç¬¬äºŒä¸ªè¡¨çš„å­—æ®µï¼Œæ“ä½œç¬¦æ˜¯ =
     * <P>{@link #filter(Record, Record)} ä¸­ä¼šä¼ å…¥ä¸¤ä¸ªè®°å½•ï¼Œé€šè¿‡ field1 å’Œ field2 èŽ·å–å¯¹åº”çš„å­—æ®µï¼Œè¿›è¡Œè¿‡æ»¤</P>
     *
     * @param field1 è°“è¯ä¸­ç¬¬ä¸€ä¸ªå…ƒç»„çš„å­—æ®µç´¢å¼•
     * @param field2 è°“è¯ä¸­ç¬¬äºŒä¸ªå…ƒç»„çš„å­—æ®µç´¢å¼•
     * @param op     è¦åº”ç”¨çš„æ“ä½œï¼ˆåœ¨ Predicate.Op ä¸­å®šä¹‰ï¼‰
     * @see Predicate
     */
    public JoinPredicate {
    }

    /**
     * å°†è°“è¯åº”ç”¨äºŽä¸¤ä¸ªæŒ‡å®šçš„ {@link Record}ã€‚å¯ä»¥é€šè¿‡ Field çš„ compare æ–¹æ³•è¿›è¡Œæ¯”è¾ƒã€‚
     *
     * @return å¦‚æžœæ»¡è¶³è°“è¯ï¼Œåˆ™ä¸ºçœŸã€‚
     */
    public boolean filter(Record t1, Record t2) {
        return t1.getField(field1).compare(op, t2.getField(field2));
    }
}

