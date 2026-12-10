package novadb.index.btree;

import novadb.common.Catalog;
import novadb.storage.AbstractPage;
import novadb.storage.PageId;
import novadb.storage.Type;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

/**
 * å¶å­èŠ‚ç‚¹å’Œå†…éƒ¨èŠ‚ç‚¹ç»§æ‰¿çš„ç±»ï¼Œå°è£…äº†ä¸€äº›é€šç”¨çš„æ–¹æ³•
 *
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
public abstract class BTreePage extends AbstractPage {
    public static final byte INTERNAL = 0;
    public static final byte LEAF = 1;

    /**
     * çˆ¶èŠ‚ç‚¹ï¼Œå¦‚æžœæ­¤ç±»æ˜¯æ ¹èŠ‚ç‚¹åˆ™ä¸ºç©º
     */
    @Getter @Setter protected PageId parent;
    /**
     * ç´¢å¼•å­—æ®µçš„ç±»åž‹
     */
    @Getter @Setter protected Type type;
    /**
     * æ­¤é¡µé¢çš„ç±»åž‹
     */
    @Getter @Setter protected byte category;


    public BTreePage(byte category, PageId parent, PageId pid) {
        super.pid = pid;
        this.parent = parent;
        this.category = category;
        this.type = Catalog.getFieldTypeFromIndexTableName(pid.getTableName());
    }
}

