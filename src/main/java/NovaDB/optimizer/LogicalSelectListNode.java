package novadb.optimizer;

import lombok.Getter;

/**
 * @Author happysnaker
 * @Date 2022/11/27
 * @Email happysnaker@foxmail.com
 */
@Getter
public class LogicalSelectListNode {

    /**
     * è¢«é€‰ä¸­çš„å­—æ®µåï¼Œa.x å½¢å¼ï¼Œå¦‚æžœè¦è¾“å‡ºçš„æ˜¯ *, åˆ™æ­¤å­—æ®µä¸º null.*
     */
    public final String fieldQuantifiedName;

    /** å­—æ®µä¸Šçš„èšåˆæ“ä½œï¼Œæ²¡æœ‰åˆ™ null */
    public final String aggOp;

    /**
     * ç”¨æˆ·æŒ‡å®šçš„æ‰“å°çš„åå­—
     */
    public final String as;

    public LogicalSelectListNode(String fName, String aggOp, String as) {
        this.aggOp = aggOp;
        this.fieldQuantifiedName = fName;
        this.as = as;
    }

    /**
     * è¿”å›ž select å­—æ®µå¯¹åº”çš„è¡¨
     * @return å¦‚æžœæ˜¯é€‰æ‹©å…¨éƒ¨ï¼ˆ*ï¼‰ï¼Œåˆ™è¿”å›ž null
     */
    public String getFieldTable() {
        String s = fieldQuantifiedName.split("[.]")[0];
        return s.equals("null") ? null : s;
    }

    /**
     * è¿”å›ž select å­—æ®µçº¯å‡€åç§°
     */
    public String getFieldPureName() {
        return fieldQuantifiedName.split("[.]")[1];
    }
}

