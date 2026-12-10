package novadb.index.hash;

import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.index.btree.BTreePage;
import novadb.index.btree.BTreeSuperPage;
import novadb.storage.BufferPool;
import novadb.storage.Page;
import novadb.storage.PageId;
import novadb.storage.PageManager;
import novadb.transaction.TransactionId;
import lombok.Getter;

import java.io.IOException;
import java.util.HashSet;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * æ­¤ç±»åœ¨ Hash ç´¢å¼•ä¸€æ¬¡æ“ä½œä¸­ä¸²è¡Œä¼ é€’ï¼Œæ“ä½œç»“æŸåŽä¼šè‡ªåŠ¨é‡Šæ”¾æ‰€æœ‰çš„é”ã€‚
 * <P><strong>å½“ä¸€ä¸ªçº¿ç¨‹å¼€å§‹æ‰©å®¹æ—¶ï¼Œæ­¤ç±»ä¼šä¿è¯æ²¡æœ‰å…¶ä»–çº¿ç¨‹å¹¶è¡Œæ‰§è¡Œ</strong></P>
 *
 * @Author happysnaker
 * @Date 2023/1/4
 * @Email happysnaker@foxmail.com
 */
public class HashPageHolder {

    public final static ReentrantReadWriteLock EXPANSION_LOCK = new ReentrantReadWriteLock();

    /**
     * æ“ä½œå¼€å§‹æ—¶å¿…é¡»è°ƒç”¨çš„æ–¹æ³•ï¼Œå½“ä»»ä½•ä¸€ä¸ªçº¿ç¨‹å¼€å§‹æ‰©å®¹æ—¶ï¼Œæ­¤æ–¹æ³•å°†ä¼šè¢«å µå¡ž
     */
    public void init() {
        EXPANSION_LOCK.readLock().lock();
    }

    /**
     * æ‰©å®¹é”ï¼Œå½“èŽ·å–åˆ°æ‰©å®¹é”æ—¶ï¼Œåªæœ‰æ‰©å®¹çº¿ç¨‹åœ¨å·¥ä½œ
     */
    public void resizeLock() {
        EXPANSION_LOCK.readLock().unlock();
        EXPANSION_LOCK.writeLock().lock();
    }

    /**
     * æ‰©å®¹é”ï¼Œé‡Šæ”¾æ‰©å®¹é”ï¼Œå…¶ä»–çº¿ç¨‹å¯ä»¥ç»§ç»­å·¥ä½œ
     */
    public void resizeUnLock() {
        // é”é™çº§
        EXPANSION_LOCK.readLock().lock();
        EXPANSION_LOCK.writeLock().unlock();
    }


    @Getter
    private final TransactionId tid;
    private final BufferPool pool;
    private final PageManager pm;
    private final String tableName;

    @Getter
    private final HashSet<Page> pages = new HashSet<>();

    /**
     * @param tid ä¸€æ¬¡æ“ä½œçš„äº‹åŠ¡ ID
     */
    public HashPageHolder(TransactionId tid, String tableName) {
        this.tid = tid;
        this.pool = Database.getBufferPool();
        this.tableName = tableName;
        this.pm = Database.getCatalog().getPageManager(tableName);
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
     * ä»¥æŸç§æƒé™èŽ·å– hash é¡µ
     *
     * @param pid
     * @param perm
     * @return
     * @throws DbException
     */
    public HashPage getHashPage(PageId pid, Permissions perm) throws DbException {
        if (!pid.getTableName().equals(tableName)) {
            throw new DbException("æ¨¡å¼ä¸åŒ¹é…");
        }
        if (perm == null) {
            throw new DbException("å¿…é¡»è¦æŒ‡å®šæƒé™");
        }
        Page page = pool.getPage(tid, pid, perm);
        pages.add(page);
        return (HashPage) page;
    }

    /**
     * é‡Šæ”¾é¡µé¢ä¸Šç‰¹å®šçš„é”ï¼Œé”å¯èƒ½ä¼šè¢«å¤šæ¬¡é‡Šæ”¾ï¼Œå› æ­¤å¦‚æžœ<strong>äº‹åŠ¡æœªæŒæœ‰é”ï¼Œåˆ™ä¼šé™é»˜è¿”å›žè€Œä¸æ˜¯æŠ›å‡ºå¼‚å¸¸</strong>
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
        pool.unsafeReleasePage(tid, page, perm);
        if (!page.hasReadLock(tid) && !page.hasWriteLock(tid)) {
            pages.remove(page);
        }
    }

    /**
     * æ“ä½œç»“æŸï¼Œé‡Šæ”¾æ‰€æœ‰çš„é”ï¼Œå¹¶å°†è‡ªå·±å¼„è„çš„è„é¡µ(æŒæœ‰å†™é”)åˆ·ç›˜
     */
    public void end() throws IOException {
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
        EXPANSION_LOCK.readLock().unlock();
    }
}

