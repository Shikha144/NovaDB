package novadb.optimizer;

import novadb.execution.Predicate;
import lombok.Getter;

/**
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
@Getter
public class LogicalJoinNode {

    /**
     * è¦è¿žæŽ¥çš„ç¬¬ä¸€ä¸ªè¡¨ï¼ˆå¯èƒ½ä¸ºç©ºï¼‰ã€‚å®ƒæ˜¯è¡¨çš„åˆ«åï¼ˆå¦‚æžœæ²¡æœ‰åˆ«åï¼Œåˆ™ä¸ºçœŸå®žçš„è¡¨åï¼‰
     */
    private final String t1Alias;

    /**
     * è¦è¿žæŽ¥çš„ç¬¬äºŒä¸ªè¡¨ï¼ˆå¯èƒ½ä¸ºç©ºï¼‰ã€‚å®ƒæ˜¯è¡¨çš„åˆ«åï¼Œï¼ˆå¦‚æžœæ²¡æœ‰åˆ«åï¼Œåˆ™ä¸ºçœŸå®žçš„è¡¨åï¼‰.
     */
    private final String t2Alias;

    /**
     * t1 ä¸­è¦åŠ å…¥çš„å­—æ®µçš„åç§°ã€‚å®ƒæ˜¯å­—æ®µçš„çº¯åç§°ï¼Œè€Œä¸æ˜¯ alias.fieldã€‚
     */
    private final String f1PureName;

    /**
     * t1 ä¸­ a.f å½¢å¼çš„åç§°
     */
    private final String f1QuantifiedName;

    /**
     * t2 ä¸­è¦åŠ å…¥çš„å­—æ®µçš„åç§°ã€‚å®ƒæ˜¯å­—æ®µçš„çº¯åç§°ã€‚
     */
    private final String f2PureName;

    /**
     * t2 ä¸­ a.f å½¢å¼çš„åç§°
     */
    private final String f2QuantifiedName;

    /**
     * è¿žæŽ¥è°“è¯
     */
    private final Predicate.Op op;


    /**
     * åˆ›å»ºä¸€ä¸ªè¿žæŽ¥èŠ‚ç‚¹
     * @param table1 å·¦è¡¨åˆ«å
     * @param table2 å³è¡¨åˆ«å
     * @param joinField1 a.x å½¢å¼å­—æ®µæˆ– x å½¢å¼å­—æ®µ
     * @param joinField2 a.x å½¢å¼å­—æ®µæˆ– x å½¢å¼å­—æ®µ
     * @param pred æ“ä½œç¬¦
     */
    public LogicalJoinNode(String table1, String table2, String joinField1, String joinField2, Predicate.Op pred) {
        t1Alias = table1;
        t2Alias = table2;
        String[] tmps = joinField1.split("[.]");
        if (tmps.length > 1)
            f1PureName = tmps[tmps.length - 1];
        else
            f1PureName = joinField1;
        tmps = joinField2.split("[.]");
        if (tmps.length > 1)
            f2PureName = tmps[tmps.length - 1];
        else
            f2PureName = joinField2;
        op = pred;
        this.f1QuantifiedName = t1Alias + "." + this.f1PureName;
        this.f2QuantifiedName = t2Alias + "." + this.f2PureName;
    }

    /**
     * Rè¿”å›žä¸€ä¸ªäº¤æ¢äº†å†…è¡¨å’Œå¤–è¡¨ï¼ˆt1.f1 å’Œ t2.f2ï¼‰çš„æ–°é€»è¾‘è¿žæŽ¥èŠ‚ç‚¹ã€‚
     */
    public LogicalJoinNode swapInnerOuter() {
        Predicate.Op newp = op.getReverseOp();
        return new LogicalJoinNode(t2Alias, t1Alias, f2PureName, f1PureName, newp);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof LogicalJoinNode)) return false;
        LogicalJoinNode j2 = (LogicalJoinNode) o;
        return (j2.t1Alias.equals(t1Alias) || j2.t1Alias.equals(t2Alias)) && (j2.t2Alias.equals(t1Alias) || j2.t2Alias.equals(t2Alias));
    }

    @Override
    public String toString() {
        return t1Alias + "[" + op + "]" + t2Alias;
    }

    @Override
    public int hashCode() {
        return t1Alias.hashCode() + t2Alias.hashCode() + f1PureName.hashCode() + f2PureName.hashCode();
    }
}


