package novadb.index.btree;

import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.execution.Predicate;
import novadb.index.Index;
import novadb.storage.Field;
import novadb.storage.Page;
import novadb.storage.PageId;
import novadb.storage.RecordId;
import novadb.transaction.TransactionId;
import lombok.Getter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * B+ æ ‘ç´¢å¼•ï¼Œ<b>åœ¨å­—ç¬¦ä¸²å­—æ®µä¸Šå»ºç«‹ç´¢å¼•å­˜åœ¨ BUGï¼Œæš‚ä¸æ¸…æ¥šåŽŸå› </b>
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
public class BTreeIndex implements Index {
    @Getter
    private final String indexTableName;
    @Getter
    private final BTreeSuperPage superPage;

    public BTreeIndex(String tableName) {
        this.indexTableName = tableName;
        try {
            this.superPage = (BTreeSuperPage) Database.getCatalog()
                    .getPageManager(tableName)
                    .readPage(new PageId(tableName, 0));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    /**
     * é€’å½’æœç´¢<strong>å¯èƒ½</strong>åŒ…å«å­—æ®µ field çš„æœ€å·¦ä¾§çš„é¡µé¢ï¼Œå¯¹æ²¿é€”çš„é¡µé¢ä»¥ perm æƒé™é”å®šï¼Œå¹¶ä¸¥æ ¼å‚ç…§èŸ¹è¡Œåè®®é‡Šæ”¾çˆ¶é¡µé¢çš„é”å®š
     * <P>å¦‚æžœçˆ¶é¡µé¢æ˜¯ nullï¼Œé‚£ä¹ˆå®ƒå¿…é¡»è¦é‡Šæ”¾ {@link #superPage} ä¸Šçš„é”å®š</P>
     *
     * @param holder  æœ¬æ¬¡æ“ä½œçš„é¡µé¢ holder
     * @param currPid å½“å‰é€’å½’æœç´¢åˆ°çš„ PID
     * @param parent  çˆ¶èŠ‚ç‚¹é¡µé¢ï¼Œåœ¨é€‚å½“çš„æƒ…å†µé‡Šæ”¾å®ƒèº«ä¸Šçš„é”å®šï¼Œå¦‚æžœä¸º null åˆ™ä¸ºæ ¹èŠ‚ç‚¹é¡µé¢
     * @param f       æœç´¢å­—æ®µï¼Œå…è®¸ nullï¼Œnull è¡¨ç¤ºè¿”å›žæœ€å·¦ä¾§çš„é¡µé¢
     * @param perm    æƒé™ï¼Œå¦‚æžœæ˜¯åªè¯»æƒé™ï¼Œåˆ™åº”è¯¥ç«‹å³é‡Šæ”¾çˆ¶èŠ‚ç‚¹çš„é”ï¼Œå¦åˆ™ï¼Œéœ€è¦æ ¹æ® delete å­—æ®µåˆ¤æ–­æ˜¯å¦æ˜¯æ’å…¥å¯»æ‰¾è¿˜æ˜¯åˆ é™¤å¯»æ‰¾ï¼Œä»Žè€Œè¿è¡ŒèŸ¹è¡Œåè®®
     * @param insert  æŒ‡ç¤ºæœ¬æ¬¡æŸ¥æ‰¾æ˜¯ä¸ºäº†æ’å…¥åšå‡†å¤‡è¿˜æ˜¯åˆ é™¤ â€”â€” ä»…åœ¨ perm ä¸ºè¯»å†™æƒé™æ—¶ç”Ÿæ•ˆ
     * @return è¿”å›žå¯èƒ½åŒ…å«å­—æ®µ field çš„é¡µé¢
     */
    private BTreeLeafPage findLeafPage(BTreePageHolder holder, PageId currPid, Page parent, Field f,
                                       Permissions perm, boolean insert) throws DbException {
        BTreePage p = holder.getBTreePage(currPid, perm);

        // èŸ¹è¡Œåè®®ï¼Œå°è¯•é‡Šæ”¾é”
        if (perm == Permissions.READ_WRITE) {
            if (insert && p.getEmptySlots().size() > 0) {
                // å¦‚æžœé¡µé¢éžæ»¡ï¼Œåˆ™æ­¤é¡µä¸ä¼šåˆ†è£‚ï¼Œå› æ­¤å¯ä»¥é‡Šæ”¾çˆ¶èŠ‚ç‚¹
                if (parent == null) {
                    holder.releasePageIfHolder(superPage, perm);
                } else {
                    holder.releasePageIfHolder(parent, perm);
                }
                // è¯·æ€è€ƒï¼ŒèŸ¹è¡Œåè®®æ˜¯å¦æœ‰ä¸è¶³ä¹‹å¤„ï¼Ÿ
                // æ˜¯çš„ï¼Œæˆ‘ä»¬æ²¡èƒ½åšåˆ°é€’å½’å‘ä¸Šè§£é”ï¼Œè¿™æ˜¯ä¸€ä¸ªé’ˆå¯¹èŸ¹è¡Œåè®®çš„ä¼˜åŒ–ç‚¹
            }
        }

        if (p.getCategory() == BTreePage.LEAF) {
            return (BTreeLeafPage) p;
        }
        BTreeInternalPage page = (BTreeInternalPage) p;
        BTreeInternalEntry[] entryAr = page.getEntryAr();

        if (entryAr.length == 0)
            throw new DbException("å†…éƒ¨èŠ‚ç‚¹ä¸ºç©º");

        for (BTreeInternalEntry it : entryAr) {
            // å› ä¸ºè¦æ‰¾åˆ°æœ€å·¦èŠ‚ç‚¹ï¼Œæ‰€ä»¥ç›¸ç­‰ä¹Ÿä¸€å¾‹é€’å½’å·¦å­©å­ï¼Œå³ f <= next.key
            if (f == null || f.compare(Predicate.Op.LESS_THAN_OR_EQ, it.getKey())) {
                return findLeafPage(holder, it.getLeftChild(), page, f, perm, insert);
            }
        }
        // f å¤§äºŽå…¨éƒ¨ entry çš„ keyï¼Œåˆ™è¿”æ²ªæœ€å³çš„æŒ‡é’ˆ
        return findLeafPage(holder, entryAr[entryAr.length - 1].getRightChild(), page, f, perm, insert);
    }

    /**
     * æ‹†åˆ†å¶å­èŠ‚ç‚¹ä½¿å¾—ä»–ä»¬å¯ä»¥å®¹çº³æ›´å¤šæ¡ç›®ï¼Œè¯·æ³¨æ„ï¼Œä¸ºäº†é¿å…æ­»é”ï¼Œæ€»æ˜¯å°†æ‹†åˆ†çš„æ–°èŠ‚ç‚¹ä½œä¸ºå³å…„å¼Ÿ
     *
     * @param holder æœ¬æ¬¡æ“ä½œçš„é¡µé¢ holder
     * @param page   å¾…æ‹†åˆ†çš„å¶å­é¡µé¢
     * @param field  å¾…æ’å…¥çš„èŠ‚ç‚¹
     * @return è¿”å›žé¡µé¢æˆ–æ‹†åˆ†çš„æ–°é¡µé¢ï¼Œæ­¤é¡µé¢å¯ä»¥æ’å…¥å­—æ®µ field
     * @throws DbException
     */
    private BTreeLeafPage splitLeafPage(BTreePageHolder holder, BTreeLeafPage page, Field field) throws DbException, IOException {
        // åˆ›å»ºå¹¶é”å®šæ–°é¡µé¢
        BTreeLeafPage newPage = (BTreeLeafPage) holder.getBTreePage(superPage.malloc(BTreePage.LEAF), Permissions.READ_WRITE);
        // å°† page ä¸­çš„ä¸€åŠç§»åˆ°æ–°é¡µåŽ»
        // æ›´æ­£å¼çš„è¯´ï¼Œå¦‚æžœæœ‰ N ä¸ªå…ƒç»„ï¼Œé‚£ä¹ˆ [0, N/2) ä½œä¸ºæ­¤é¡µçš„å…ƒç»„ï¼Œ[N/2ï¼ŒN) ä½œä¸ºæ–°é¡µçš„å…ƒç»„ï¼ŒN/2 ä¸‹æ ‡å¤„çš„å…ƒç»„å°†è¢«å‘ä¸Šç§»åŠ¨
        BTreeLeafEntry[] entryAr = page.getEntryAr();
        int n = entryAr.length;
        if (n != page.getMaxNumEntries())
            throw new DbException("é”™è¯¯çš„è°ƒç”¨ï¼Œé¡µé¢éžæ»¡");

        for (int i = 0; i < n; i++) {
            var next = entryAr[i];
            if (i >= n / 2) {
                page.deleteEntry(next);
                newPage.insertEntry(next);
            }
        }

        int oldRightId = page.getRightSibling();
        if (oldRightId != 0) {
            BTreeLeafPage right = (BTreeLeafPage) holder.getBTreePage(new PageId(page.getPageId().getTableName(), oldRightId), Permissions.READ_WRITE);
            // åŒé‡éªŒè¯ï¼Œé¿å…ä¸Ž delete å†²çªæ­»é”
            if (page.getRightSibling() == oldRightId) {
                newPage.setRightSibling(oldRightId);
                right.setLeftSibling(newPage.getPageId().getPageNumber());
            }
        }
        page.setRightSibling(newPage.getPageId().getPageNumber());
        newPage.setLeftSibling(page.getPageId().getPageNumber());

        Field midField = newPage.getEntryAr()[0].getKey();
        BTreeInternalPage parent = getParentWithEmptySlot(holder, page.getParent(), midField);
        parent.insertEntry(new BTreeInternalEntry(midField, page.getPageId(), newPage.getPageId()));

        safeUpdateParentPointer(holder, parent.getPageId(), page.getPageId());
        safeUpdateParentPointer(holder, parent.getPageId(), newPage.getPageId());


        page.markDirty(true);
        newPage.markDirty(true);
        parent.markDirty(true);

        // å®žé™…è¦æ’å…¥å“ªä¸ªé¡µé¢ï¼Ÿå¦‚æžœé¡µé¢åªèƒ½å®¹çº³ä¸‹ä¸€ä¸ªå…ƒç»„ï¼Œé‚£ä¹ˆå·¦é¡µé¢æ˜¯ç©ºçš„ï¼Œå¦åˆ™éœ€è¦ä¸Žä¸­é—´èŠ‚ç‚¹æ¯”è¾ƒ
        if (n == 1)
            return page;

        return midField.compare(Predicate.Op.GREATER_THAN_OR_EQ, field) ? page : newPage;
    }


    /**
     * æ‹†åˆ†å†…éƒ¨èŠ‚ç‚¹ä½¿å¾—ä»–ä»¬å¯ä»¥å®¹çº³æ›´å¤šæ¡ç›®ï¼Œè¯·æ³¨æ„ï¼Œä¸ºäº†é¿å…æ­»é”ï¼Œæ€»æ˜¯å°†æ‹†åˆ†çš„æ–°èŠ‚ç‚¹ä½œä¸ºå³å…„å¼Ÿ
     * <P>æ‹†åˆ†åŠ¨ä½œéœ€è¦å°†ä¸­é—´èŠ‚ç‚¹å‘ä¸ŠæŽ¨ï¼Œå¯èƒ½ä¼šæ¶‰åŠåˆ°é€’å½’çš„æ‹†åˆ†çˆ¶èŠ‚ç‚¹</P>
     *
     * @param holder æœ¬æ¬¡æ“ä½œçš„é¡µé¢ holder
     * @param page   å¾…æ‹†åˆ†çš„å†…éƒ¨é¡µé¢
     * @param field  å¾…æ’å…¥çš„èŠ‚ç‚¹
     * @return è¿”å›žé¡µé¢æˆ–æ‹†åˆ†çš„æ–°é¡µé¢ï¼Œæ­¤é¡µé¢å¯ä»¥æ’å…¥å­—æ®µ field
     * @throws DbException
     * @throws IOException
     */
    public BTreeInternalPage splitInternalPage(BTreePageHolder holder, BTreeInternalPage page, Field field)
            throws DbException, IOException {
        // é”å®šæ–°é¡µ
        BTreeInternalPage newPage = (BTreeInternalPage) holder.getBTreePage(superPage.malloc(BTreePage.INTERNAL), Permissions.READ_WRITE);

        // ä¸Ž Leaf åˆ†è£‚æœ‰ä¸€ç‚¹å°å·®è·ï¼Œæ–°é¡µä¸ä¼šåŒ…å«ä¸­é—´å…ƒç»„ï¼Œä¸­é—´å…ƒç»„éœ€è¦å‘ä¸Šæ
        // å¦‚æžœæœ‰ N ä¸ªå…ƒç»„ï¼Œé‚£ä¹ˆ [0, N/2) ä½œä¸ºæ­¤é¡µçš„å…ƒç»„ï¼Œ(N/2ï¼ŒN) ä½œä¸ºæ–°é¡µçš„å…ƒç»„ï¼ŒN/2 ä¸‹æ ‡å¤„çš„å…ƒç»„å°†è¢«å‘ä¸Šç§»åŠ¨
        BTreeInternalEntry midEntry = null;
        BTreeInternalEntry[] entryAr = page.getEntryAr();
        int n = entryAr.length;

        if (n != page.getMaxNumEntries())
            throw new DbException("é”™è¯¯çš„è°ƒç”¨ï¼Œé¡µé¢éžæ»¡");

        for (int i = 0; i < n; i++) {
            var next = entryAr[i];
            if (i >= n / 2) {
                page.deleteKeyAndRightChild(next);
                if (i == n / 2) {
                    midEntry = next;
                } else {
                    newPage.insertEntry(next);
                }
            }
        }


        assert midEntry != null;

        // ä¸­é—´çš„èŠ‚ç‚¹å‘ä¸Šæï¼Œå·¦æŒ‡é’ˆä¸º pageï¼Œå³æŒ‡é’ˆä¸º newPage
        midEntry.setLeftChild(page.getPageId());
        midEntry.setRightChild(newPage.getParent());

        // é€’å½’å‘ä¸Šæ’å…¥
        Field midField = midEntry.getKey();
        BTreeInternalPage parent = getParentWithEmptySlot(holder, page.getParent(), midField);
        parent.insertEntry(midEntry);

        // æ–°é¡µçš„å­©å­åº”è¯¥ä¿®æ”¹ä»–ä»¬çš„ parent æŒ‡å‘
        safeUpdateParentPointers(holder, newPage);

        // æœ€åŽï¼Œåˆ«å¿˜è®°äº†æ ‡è®°è„é¡µï¼Œä»¥ä¾¿å®ƒä»¬èƒ½è½ç›˜
        page.markDirty(true);
        newPage.markDirty(true);
        parent.markDirty(true);
        return midField.compare(Predicate.Op.GREATER_THAN_OR_EQ, field) ? page : newPage;
    }


    /**
     * å‘ä¸Šæœç´¢ä¸€ä¸ªå¸¦æœ‰ç©ºæ§½çš„çˆ¶èŠ‚ç‚¹ï¼Œå¦‚æžœçˆ¶èŠ‚ç‚¹å·²æ»¡ï¼Œåˆ™ä¼šé€’å½’çš„è¿›è¡Œæ‹†åˆ†æ“ä½œ
     * <P>ä»»ä½•æ“ä½œåº”å½“ä¸¥æ ¼éµå¾ªèŸ¹è¡Œåè®®ï¼Œå½“éœ€è¦å‘çˆ¶èŠ‚ç‚¹æ’å…¥å­—æ®µæ—¶ï¼Œçˆ¶èŠ‚ç‚¹åº”è¯¥æå‰è¢«äº‹åŠ¡é”å®šï¼Œå› æ­¤æ­¤æ–¹æ³•ä¸ä¼šé‡Šæ”¾å†™é”</P>
     * <P>å¦‚æžœæ­¤æ“ä½œåˆ›å»ºäº†æ–°çš„æ ¹èŠ‚ç‚¹ï¼Œåˆ™ä¼šä»¥å†™æ¨¡å¼é”å®šæ–°çš„æ ¹èŠ‚ç‚¹</P>
     *
     * @param holder   æœ¬æ¬¡æ“ä½œçš„é¡µé¢ holder
     * @param parentId é€’å½’åˆ°çš„é¡µé¢ ID
     * @param field    å¾…æ’å…¥çš„é”®
     * @return è¿”å›žå¯ä»¥å¸¦æœ‰ç©ºæ§½çš„çˆ¶èŠ‚ç‚¹
     * @throws DbException ä¸€äº›å¼‚å¸¸æˆ–è€… parentId ä¸Šä¸å­˜åœ¨å†™é”
     */
    private BTreeInternalPage getParentWithEmptySlot(BTreePageHolder holder, PageId parentId, Field field) throws DbException, IOException {

        BTreeInternalPage parent = null;

        if (!holder.isHoldLock(parentId, Permissions.READ_WRITE)) {
            throw new DbException("æœªèƒ½æ­£ç¡®å®žçŽ°èŸ¹è¡Œåè®®è§„èŒƒ");
        }

        // æ²¡æœ‰çˆ¶èŠ‚ç‚¹äº†ï¼Œéœ€è¦åˆ›å»ºçˆ¶èŠ‚ç‚¹ï¼Œå¹¶ä½œä¸ºæ ¹èŠ‚ç‚¹ï¼ŒåŒæ—¶æ›´æ–°æŒ‡é’ˆæŒ‡å‘
        if (parentId.getPageNumber() == 0) {
            parent = (BTreeInternalPage) holder.getBTreePage(superPage.malloc(BTreePage.INTERNAL), Permissions.READ_WRITE);

            // æ›´æ–°æ ¹æŒ‡é’ˆ
            PageId prevRootId = superPage.getBtreeRootPageId();
            superPage.setBtreeRootPageId(parent.getPageId());
            superPage.markDirty(true);

            // æ›´æ–°ä»¥å‰çš„æ ¹çŽ°åœ¨æŒ‡å‘è¿™ä¸ªæ–°çš„æ ¹
            BTreePage prevRoot = holder.getBTreePage(prevRootId, Permissions.READ_WRITE);
            prevRoot.setParent(parent.getPageId());
            prevRoot.markDirty(true);
        } else {
            // å¦åˆ™ï¼Œå­˜åœ¨çˆ¶èŠ‚ç‚¹
            parent = (BTreeInternalPage) holder.getBTreePage(parentId, Permissions.READ_WRITE);
        }

        // é€’å½’å‘ä¸Šæ‹†åˆ†
        if (parent.getEmptySlots().size() == 0) {
            parent = splitInternalPage(holder, parent, field);
        }
        return parent;
    }


    /**
     * ç”¨äºŽæ›´æ–°èŠ‚ç‚¹çš„çˆ¶æŒ‡é’ˆçš„è¾…åŠ©å‡½æ•°ã€‚
     *
     * <P>æ­¤æ–¹æ³•ä¼šé¦–å…ˆåˆ©ç”¨è¯»è€…é”åˆ¤æ–­æ˜¯å¦æœ‰å¿…è¦æ›´æ–°</P>
     * <p>
     * å¦‚æžœæœ‰å¿…è¦ï¼Œæ­¤æ–¹æ³•ä¼šä»¥å†™è€…æ¨¡å¼èŽ·å–å­é¡µé¢ï¼Œå¦‚æžœå­é¡µé¢åŽŸå…ˆæŒæœ‰é”ï¼Œåˆ™æ­¤æ–¹æ³•ä¼šå®‰å…¨çš„æ¢å¤åˆ°åŽŸå…ˆçš„çŠ¶æ€
     * <P><strong>æ­¤æ–¹æ³•ä¼šæ ‡è®°å­èŠ‚ç‚¹ä¸ºè„ï¼Œå¦‚æžœéœ€è¦é‡Šæ”¾å†™é”ï¼Œæ­¤æ–¹æ³•ä¼šè°ƒç”¨
     * {@link BTreePageHolder#releasePageIfHolder(Page, Permissions)} æ–¹æ³•å°è¯•å°†å…¶è½ç›˜</strong></P>
     * <P>ä¹‹æ‰€ä»¥ä¸ä¸¥æ ¼é”å®šå­é¡µé¢æ˜¯å› ä¸ºæˆ‘ä»¬ä»…ä»…åªæ˜¯ä¸ºäº†ä¿®æ”¹å­é¡µé¢çš„ parent æŒ‡å‘ï¼Œä¸ä¼šå½±å“å…¶æœ¬èº«çš„æ¡ç›®ï¼Œ
     * æ²¡æœ‰å¿…è¦ç­‰åˆ°æ“ä½œç»“æŸåŽç»Ÿä¸€é‡Šæ”¾ï¼Œæå‰é‡Šæ”¾ä»¥åŠ å¤§å¹¶å‘æ€§ï¼Œé™¤éžè¿™äº›é¡µé¢ä¸Šæœ¬èº«å°±è¢«å½“å‰äº‹åŠ¡é”å®š</P>
     *
     * @param holder é¡µé¢ holder
     * @param parent çˆ¶èŠ‚ç‚¹çš„ ID
     * @param child  å­èŠ‚ç‚¹çš„ IDï¼Œå°†æ›´æ–°å…¶çˆ¶èŠ‚ç‚¹
     * @throws DbException
     */
    private void safeUpdateParentPointer(BTreePageHolder holder, PageId parent, PageId child)
            throws DbException {
        boolean hasWriteLock = holder.isHoldLock(child, Permissions.READ_WRITE);
        boolean hasReadLock = holder.isHoldLock(child, Permissions.READ_ONLY);

        BTreePage page = holder.getBTreePage(child, Permissions.READ_ONLY);
        if (page.getPageId().equals(parent)) {
            if (!hasReadLock) {
                holder.releasePageIfHolder(page, Permissions.READ_ONLY);
            }
            return;
        }

        page = holder.getBTreePage(child, Permissions.READ_WRITE);
        page.setParent(parent);
        page.markDirty(true);
        if (hasReadLock) {
            // é”é™çº§
            holder.getBTreePage(child, Permissions.READ_ONLY);
            holder.releasePageIfHolder(page, Permissions.READ_WRITE);
        } else if (!hasWriteLock) {
            holder.releasePageIfHolder(page, Permissions.READ_WRITE);
        }
    }

    /**
     * ä¿®æ”¹é¡µé¢çš„æ‰€æœ‰çš„å­é¡¹ï¼Œä½¿å¾—ä»–ä»¬æ­£ç¡®çš„æŒ‡å‘é¡µé¢ï¼Œå¦‚æžœä¸¥æ ¼éµå¾ªèŸ¹è¡Œåè®®ï¼Œå…¶ä½™äº‹åŠ¡æ— æ³•ç»•è¿‡çˆ¶èŠ‚ç‚¹é”å®šå­èŠ‚ç‚¹ï¼Œå› æ­¤å­èŠ‚ç‚¹åº”è¯¥æ˜¯å®‰å…¨çš„
     * <P>ä½†ä¹Ÿæœ‰ä¾‹å¤–ï¼Œä¾‹å¦‚æœç´¢ä¾‹ç¨‹éåŽ†å¶å­èŠ‚ç‚¹ï¼Œä»–å¯èƒ½ä¼šä»¥è¯»è€…æ¨¡å¼é”å®šå¶å­èŠ‚ç‚¹ï¼Œä½†æ˜¯æœç´¢ä¾‹ç¨‹åªä¼šæœç´¢å¶å­èŠ‚ç‚¹ï¼Œ
     * è€Œæ­¤æ–¹æ³•å¯èƒ½ä¹Ÿä¼šé”å®šå¶å­èŠ‚ç‚¹ï¼Œä½†æ˜¯ï¼Œæœç´¢ä¾‹ç¨‹æ˜¯ä»Žå·¦å‘å³æœç´¢ï¼Œæ­¤æ–¹æ³•ä¹Ÿæ˜¯å¦‚æ­¤ï¼Œç ´åäº†å¾ªçŽ¯ç­‰å¾…æ¡ä»¶ï¼Œ<strong>å› æ­¤ä¸ä¼šäº§ç”Ÿæ­»é”</strong>
     * </P>
     * <P>{@link #safeUpdateParentPointer(BTreePageHolder, PageId, PageId)} æä¾›äº†å®‰å…¨çš„è°ƒç”¨æ–¹å¼ï¼Œå› æ­¤æœ¬æ–¹æ³•ä¹Ÿæ˜¯å®‰å…¨çš„</P>
     *
     * @param holder é¡µé¢ holder
     * @param page   é¡µé¢ï¼Œå®ƒå¿…é¡»å·²ç»è¢«é”å®š
     * @throws DbException
     */
    private void safeUpdateParentPointers(BTreePageHolder holder, BTreeInternalPage page)
            throws DbException {
        var it = page.iterator();
        var pid = page.getPageId();

        if (!holder.isHoldLock(pid, Permissions.READ_WRITE))
            throw new DbException("é¡µé¢æœªèƒ½è¢«æ­£ç¡®é”å®š");

        BTreeInternalEntry e = null;
        while (it.hasNext()) {
            e = it.next();
            safeUpdateParentPointer(holder, pid, e.getLeftChild());
        }
        if (e != null) {
            safeUpdateParentPointer(holder, pid, e.getRightChild());
        }
    }

    @Override
    public void insert(TransactionId tid, Field key, RecordId recordId) throws DbException, IOException {
        BTreePageHolder holder = new BTreePageHolder(superPage, tid);
        // å…ˆé”å®šè¶…çº§é¡µï¼Œç„¶åŽè¯»å–æ ¹èŠ‚ç‚¹
        BTreeSuperPage sp = holder.getSuperPage(Permissions.READ_WRITE);
        PageId rootPid = sp.getBtreeRootPageId();
        if (rootPid.getPageNumber() == 0) {
            // æ²¡æœ‰æ ¹èŠ‚ç‚¹ï¼Œåˆ›å»ºæ ¹èŠ‚ç‚¹ï¼Œæ­¤æ—¶æ ¹èŠ‚ç‚¹æ˜¯å¶å­èŠ‚ç‚¹
            try {
                rootPid = sp.malloc(BTreePage.LEAF);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }

            sp.setBtreeRootPageId(rootPid);
            sp.markDirty(true);
        }

        BTreeLeafPage leafPage = findLeafPage(holder, rootPid, null, key, Permissions.READ_WRITE, true);

        if (leafPage.getEmptySlots().size() == 0) {
            leafPage = splitLeafPage(holder, leafPage, key);
        }

        leafPage.insertEntry(new BTreeLeafEntry(key, recordId));
        leafPage.markDirty(true);
        try {
            holder.releaseAllPages();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void delete(TransactionId tid, Field key, RecordId recordId) {
        throw new RuntimeException("æ²¡å®žçŽ°è¿™ä¸ªåŠŸèƒ½");
    }


    @Override
    public List<RecordId> search(TransactionId tid, Predicate.Op op, Field operand) throws DbException {
        BTreePageHolder holder = new BTreePageHolder(superPage, tid);
        List<RecordId> ans = new ArrayList<>();
        try {
            // å…ˆé”å®šè¶…çº§é¡µï¼Œç„¶åŽè¯»å–æ ¹èŠ‚ç‚¹ï¼Œé˜²æ­¢æ ¹èŠ‚ç‚¹è¢«æ”¹å˜
            BTreeSuperPage sp = holder.getSuperPage(Permissions.READ_ONLY);

            // æ ‘è¿˜æ²¡è¢«å»ºç«‹
            if (sp.getBtreeRootPageId().getPageNumber() == 0) {
                return ans;
            }
            // æŸäº›è°“è¯éœ€è¦ä»Žå¤´éåŽ†
            BTreeLeafPage leafPage = shouldFindFromLeft(op) ?
                    findLeafPage(holder, sp.getBtreeRootPageId(), null, null, Permissions.READ_ONLY, true) :
                    findLeafPage(holder, sp.getBtreeRootPageId(), null, operand, Permissions.READ_ONLY, true);

            Iterator<BTreeLeafEntry> iterator = new LeafPageScan(leafPage, holder);

            out:
            while (iterator.hasNext()) {
                BTreeLeafEntry next = iterator.next();
                // å…¨è¡¨æ‰«æ
                if (op == null) {
                    ans.add(next.getRecordId());
                    continue;
                }
                switch (op) {
                    case NOT_EQUALS, GREATER_THAN, GREATER_THAN_OR_EQ -> {
                        // è¿™ç§å¿…é¡»ä»Žæ‰«æé¡¹éåŽ†åˆ°æœ«å°¾
                        // å…¶ä¸­ NOT_EQUALS ä»Žå¤´éåŽ†ï¼ŒGREATER_THAN æ˜¯ä»Ž operand å¼€å§‹éåŽ†çš„
                        if (next.getKey().compare(op, operand)) {
                            ans.add(next.getRecordId());
                        }
                    }
                    case EQUALS, LIKE -> {
                        // è¿™ç§æ˜¯ä»Ž operand æœ€å·¦é¡µé¢æ‰«æï¼Œç¢°åˆ°ç¬¬ä¸€ä¸ªå¤§äºŽ operand çš„æ—¶å€™å°±ä¸éœ€è¦ç»§ç»­éåŽ†äº†ï¼ŒåŽé¢è‚¯å®šéƒ½æ˜¯å¤§äºŽçš„
                        if (next.getKey().compare(op, operand)) {
                            ans.add(next.getRecordId());
                        }
                        if (next.getKey().compare(Predicate.Op.GREATER_THAN, operand)) {
                            break out;
                        }
                    }
                    case LESS_THAN, LESS_THAN_OR_EQ -> {
                        // è¿™ç§æ˜¯ä»Žå¤´æ‰«æçš„ï¼Œå› ä¸ºæ˜¯å°äºŽæˆ–å°äºŽç­‰äºŽï¼Œç¬¦åˆçš„éƒ½æ˜¯å‰é¢çš„ï¼Œç¢°åˆ°ç¬¬ä¸€ä¸ªä¸ç¬¦åˆçš„è®°å½•å°±å¯ä»¥é€€å‡ºäº†
                        if (next.getKey().compare(op, operand)) {
                            ans.add(next.getRecordId());
                        } else {
                            break out;
                        }
                    }
                }
            }
        } finally {
            try {
                holder.releaseAllPages();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        return ans;
    }

    public boolean shouldFindFromLeft(Predicate.Op op) {
        return op == Predicate.Op.NOT_EQUALS ||
                op == Predicate.Op.LESS_THAN ||
                op == Predicate.Op.LESS_THAN_OR_EQ;

    }

    private static class LeafPageScan implements Iterator<BTreeLeafEntry> {

        private BTreeLeafPage currPage;
        private final BTreePageHolder holder;

        public LeafPageScan(BTreeLeafPage leafPage, BTreePageHolder holder) {
            this.currPage = leafPage;
            this.holder = holder;
            this.iterator = leafPage.iterator();
        }

        BTreeLeafEntry nextToReturn;
        Iterator<BTreeLeafEntry> iterator = null;

        @Override
        public boolean hasNext() {
            if (nextToReturn != null) {
                return true;
            }
            while (!iterator.hasNext()) {
                if (currPage.getRightSibling() == 0) {
                    return false;
                }
                try {
                    currPage = (BTreeLeafPage) holder.getBTreePage(new PageId(
                            currPage.getPageId().getTableName(), currPage.getRightSibling()), Permissions.READ_ONLY);
                    iterator = currPage.iterator();
                } catch (DbException e) {
                    throw new RuntimeException(e);
                }
            }
            nextToReturn = iterator.next();
            return true;
        }

        @Override
        public BTreeLeafEntry next() {
            if (nextToReturn == null && !hasNext()) {
                throw new NoSuchElementException();
            }
            var ret = nextToReturn;
            nextToReturn = null;
            return ret;
        }
    }
}

