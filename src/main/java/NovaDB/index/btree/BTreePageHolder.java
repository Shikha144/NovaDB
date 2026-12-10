package novadb.index.btree;

import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.storage.BufferPool;
import novadb.storage.Page;
import novadb.storage.PageId;
import novadb.storage.PageManager;
import novadb.transaction.TransactionId;
import lombok.Getter;

import java.io.IOException;
import java.util.HashSet;

/**
 * <P>è´Ÿè´£ B+ æ ‘é¡µé¢çš„åˆ†é…ä¸Žé‡Šæ”¾ï¼Œç”Ÿå‘½å‘¨æœŸä¸ºä¸€æ¬¡ B+ æ ‘æ“ä½œï¼Œä¸€æ¬¡æ“ä½œä¸­èŽ·å–çš„é”åœ¨ç»“æŸåŽå¿…é¡»è¦é‡Šæ”¾ï¼Œ<strong>è„é¡µå¿…é¡»è¦åˆ·å›žç£ç›˜</strong></P>
 * <P>{@link novadb.storage.BufferPool} è®°å½•äº†äº‹åŠ¡åŒ…å«çš„æ‰€æœ‰é¡µï¼Œå®ƒæ— æ³•åŒºåˆ† B+ æ ‘é¡µé¢ï¼Œè€Œæ­¤ç±»ä»…ä¼šè·Ÿè¸ª B+ æ ‘é¡µé¢</P>
 * <P>{@link BTreeIndex} å¿…é¡»è¦å°† {@link BTreeSuperPage} æ³¨å…¥åˆ°æ­¤ç±»ä¸­ï¼Œè¿™æ˜¯å› ä¸º {@link BTreeSuperPage} å¯¹è±¡æ˜¯ä¸å¯å˜çš„ï¼Œ
 * ä¸èƒ½ä»Žç¼“å†²æ± ä¸­èŽ·å–å®ƒï¼Œå› ä¸ºç¼“å†²æ± å¾ˆå¯èƒ½ä¼šé©±é€å®ƒã€‚{@link BTreeSuperPage} çš„å†™å…¥ä¼šç›´æŽ¥é€šè¿‡ {@link novadb.storage.PageManager} å†™å…¥ç£ç›˜
 * </P>
 * <P><strong>æ¯ä¸ª {@link BTreePageHolder} å®žä¾‹éƒ½æ˜¯è¢«ä¸²è¡Œè°ƒç”¨çš„ï¼Œå› æ­¤æ— éœ€é¢å¤–çš„å¹¶å‘æŽ§åˆ¶</strong></P>
 *
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
public class BTreePageHolder {

    @Getter
    private final BTreeSuperPage superPage;
    @Getter
    private final TransactionId tid;
    private final BufferPool pool;
    private final PageManager pm;

    private final HashSet<Page> pages = new HashSet<>();

    /**
     * æž„é€  BTreePageHolder
     *
     * @param superPage ä¸å¯å˜çš„è¶…çº§é¡µå¯¹è±¡
     * @param tid       ä¸€æ¬¡æ“ä½œçš„äº‹åŠ¡ ID
     */
    public BTreePageHolder(BTreeSuperPage superPage, TransactionId tid) {
        this.superPage = superPage;
        this.tid = tid;
        this.pool = Database.getBufferPool();
        this.pm = Database.getCatalog().getPageManager(superPage.getPageId().getTableName());
    }

    /**
     * ä»¥æŸç§æƒé™èŽ·å–è¶…çº§é¡µ
     *
     * @param perm æƒé™
     * @return é”å®šè¶…çº§é¡µå¹¶è¿”å›ž
     */
    public BTreeSuperPage getSuperPage(Permissions perm) {
        if (perm == Permissions.READ_ONLY) {
            superPage.readLock(tid);
        } else {
            if (superPage.hasReadLock(tid))
                superPage.readUnLock(tid);
            superPage.writeLock(tid);
        }
        pages.add(superPage);
        return superPage;
    }

    /**
     * åˆ¤æ–­çº¿ç¨‹æ˜¯å¦æŒæœ‰æŸç§é”
     *
     * @param pid  é¡µé¢ID
     * @param perm é”ç±»åž‹
     * @return è¿”å›žçœŸå¦‚æžœå®ƒæŒæœ‰é”
     */
    public boolean isHoldLock(PageId pid, Permissions perm) {
        for (Page page : pages) {
            if (page.getPageId().equals(pid)) {
                if (perm == Permissions.READ_ONLY)
                    return page.hasReadLock(tid);
                if (perm == Permissions.READ_WRITE)
                    return page.hasWriteLock(tid);
            }
        }
        return false;
    }


    /**
     * ä»¥æŸç§æƒé™èŽ·å– B+ æ ‘é¡µ
     *
     * @param pid
     * @param perm
     * @return
     * @throws DbException
     */
    public BTreePage getBTreePage(PageId pid, Permissions perm) throws DbException {
        if (!pid.getTableName().equals(superPage.getPageId().getTableName())) {
            throw new DbException("æ¨¡å¼ä¸åŒ¹é…");
        }
        if (perm == null) {
            throw new DbException("å¿…é¡»è¦æŒ‡å®šæƒé™");
        }
        if (pid.getPageNumber() == 0) {
            throw new DbException("è¯·è°ƒç”¨ getSuperPage èŽ·å–è¶…çº§é¡µ");
        }

        BTreePage page = (BTreePage) pool.getPage(tid, pid, perm);
        pages.add(page);
        return page;
    }

    /**
     * é‡Šæ”¾é¡µé¢ä¸Šç‰¹å®šçš„é”ï¼Œæ­¤æ–¹æ³•ç”¨äºŽ B+ æ ‘èŸ¹è¡Œåè®®é‡Šæ”¾é”ï¼Œé”å¯èƒ½ä¼šè¢«å¤šæ¬¡é‡Šæ”¾ï¼Œå› æ­¤å¦‚æžœ<strong>äº‹åŠ¡æœªæŒæœ‰é”ï¼Œåˆ™ä¼šé™é»˜è¿”å›žè€Œä¸æ˜¯æŠ›å‡ºå¼‚å¸¸</strong>
     * <P>å¦‚æžœé¡µé¢æ˜¯è„çš„ï¼Œå¹¶ä¸” perm æ˜¯å†™æ¨¡å¼ï¼Œæ­¤æ–¹æ³•ä¼šå°†é¡µé¢è½ç›˜</P>
     *
     * @param page é¡µé¢
     * @param perm æƒé™
     */
    public void releasePageIfHolder(Page page, Permissions perm) {
        if (!pages.contains(page)) {
            return;
        }
        if (perm == Permissions.READ_WRITE && page.isDirty() && page.hasWriteLock(tid)) {
            try {
                pm.writePage(page);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        if (page.getPageId().equals(superPage.getPageId())) {
            if (perm == Permissions.READ_ONLY && page.hasReadLock(tid)) {
                page.readUnLock(tid);
            }
            if (perm == Permissions.READ_WRITE && page.hasWriteLock(tid)) {
                page.writeUnLock(tid);
            }
        } else {
            pool.unsafeReleasePage(tid, page, perm);
        }
        if (!page.hasReadLock(tid) && !page.hasWriteLock(tid)) {
            pages.remove(page);
        }
    }

    /**
     * æ“ä½œç»“æŸï¼Œé‡Šæ”¾æ‰€æœ‰çš„é”ï¼Œå¹¶å°†è‡ªå·±å¼„è„çš„è„é¡µ(æŒæœ‰å†™é”)åˆ·ç›˜
     */
    public void releaseAllPages() throws IOException {
        HashSet<Page> set = new HashSet<>(pages);
        for (Page page : set) {
            if (page.isDirty() && page.hasWriteLock(tid)) {
                synchronized (Database.getBufferPool()) {
                    pm.writePage(page);
                    page.markDirty(false);
                }
            }

            releasePageIfHolder(page, Permissions.READ_ONLY);
            releasePageIfHolder(page, Permissions.READ_WRITE);
        }
    }
}

