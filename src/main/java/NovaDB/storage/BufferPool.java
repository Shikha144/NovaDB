package novadb.storage;

import novadb.common.Database;
import novadb.common.Debug;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.exception.TimeoutException;
import novadb.transaction.TransactionId;
import lombok.Getter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * é¡µé¢æ± ï¼Œäº‹åŠ¡èŽ·å–é¡µé¢çš„å”¯ä¸€å…¥å£ï¼Œæä¾›ä»¥ç‰¹å®šæƒé™èŽ·å–é¡µé¢çš„æŽ¥å£ï¼Œä»¥åŠéµå¾ªä¸¤ç›¸é”å®šç»Ÿä¸€é‡Šæ”¾äº‹åŠ¡èŽ·å–çš„é¡µ
 * BufferPool ç®¡ç†é¡µé¢ä»Žç£ç›˜åˆ°å†…å­˜çš„è¯»å†™ã€‚è®¿é—®æ–¹æ³•è°ƒç”¨å®ƒæ¥æ£€ç´¢é¡µé¢ï¼Œç„¶åŽå®ƒä»Žé€‚å½“çš„ä½ç½®èŽ·å–é¡µé¢ã€‚
 * <p> BufferPool è¿˜è´Ÿè´£é”å®šï¼›å½“äº‹åŠ¡èŽ·å–é¡µé¢æ—¶ï¼ŒBufferPool ä¼šæ£€æŸ¥äº‹åŠ¡æ˜¯å¦å…·æœ‰é€‚å½“çš„é”æ¥è¯»å†™é¡µé¢ã€‚
 *
 * @Threadsafe all fields are final
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
public class BufferPool {
    /**
     * ç¼“å†²æ± ç”¨ä»¥é©±é€é¡µé¢çš„è¶…çº§äº‹åŠ¡
     */
    public static final TransactionId BUFFER_POOL_EVICT_TRANSACTION = new TransactionId(-4096);

    /**
     * æ¯é¡µå­—èŠ‚æ•°
     */
    public static final int DEFAULT_PAGE_SIZE = 16 * 1024;

    public static int pageSize = DEFAULT_PAGE_SIZE;

    /**
     * ä¼ é€’ç»™æž„é€ å‡½æ•°çš„é»˜è®¤é¡µæ•°ã€‚è¿™è¢«å…¶ä»–ç±»ä½¿ç”¨ã€‚ BufferPool åº”è¯¥æ”¹ä¸ºä½¿ç”¨æž„é€ å‡½æ•°çš„ numPages å‚æ•°ã€‚
     */
    public static int DEFAULT_PAGES = 250;
    /**
     * æœ€å¤§ç¼“å†²æ•°é‡
     */
    private final int numPages;
    /**
     * ç¼“å†²æ± ä¸­çš„é¡µé¢
     */
    @Getter
    public final ConcurrentHashMap<PageId, Page> pagePool;

    /**
     * æ­¤ Map è·Ÿè¸ªäº‹åŠ¡åœ¨å“ªäº›é¡µé¢é›†åˆä¸ŠèŽ·å–é”ï¼Œä»¥ä¾¿é‡Šæ”¾ä»–ä»¬
     */
    private final ConcurrentHashMap<TransactionId, Set<Page>> transactionLockMap;

    /**
     * åˆ›å»ºä¸€ä¸ªç¼“å­˜æœ€å¤š numPages é¡µçš„ BufferPoolã€‚
     *
     * @param numPages æ­¤ç¼“å†²æ± ä¸­çš„æœ€å¤§é¡µæ•°ã€‚
     */
    public BufferPool(int numPages) {
        this.numPages = numPages;
        this.transactionLockMap = new ConcurrentHashMap<>();
        this.pagePool = new ConcurrentHashMap<>(numPages);
    }

    public static int getPageSize() {
        return pageSize;
    }


    public static void setPageSize(int pageSize) {
        BufferPool.pageSize = pageSize;
    }


    public static void resetPageSize() {
        BufferPool.pageSize = DEFAULT_PAGE_SIZE;
    }


    /**
     * æ£€ç´¢å…·æœ‰å…³è”æƒé™çš„æŒ‡å®šé¡µé¢ã€‚å°†èŽ·å–ä¸€ä¸ªé”ï¼Œå¦‚æžœè¯¥é”è¢«å¦ä¸€ä¸ªäº‹åŠ¡æŒæœ‰ï¼Œåˆ™å¯èƒ½ä¼šé˜»å¡žã€‚
     * <p>
     * åº”è¯¥åœ¨ç¼“å†²æ± ä¸­æŸ¥æ‰¾æ£€ç´¢åˆ°çš„é¡µé¢ã€‚å¦‚æžœå­˜åœ¨ï¼Œåˆ™åº”å°†å…¶é€€å›žã€‚å¦‚æžœä¸å­˜åœ¨ï¼Œåˆ™åº”å°†å…¶æ·»åŠ åˆ°ç¼“å†²æ± å¹¶è¿”å›žã€‚
     * å¦‚æžœç¼“å†²æ± ä¸­æ²¡æœ‰è¶³å¤Ÿçš„ç©ºé—´ï¼Œåˆ™åº”é€å‡ºä¸€ä¸ªé¡µé¢å¹¶åœ¨å…¶ä½ç½®æ·»åŠ æ–°é¡µé¢ã€‚
     *
     * @param tid  è¯·æ±‚é¡µé¢çš„äº¤æ˜“ID
     * @param pid  è¯·æ±‚é¡µé¢çš„ID
     * @param perm é¡µé¢ä¸Šè¯·æ±‚çš„æƒé™
     */
    public Page getPage(TransactionId tid, PageId pid, Permissions perm)
            throws DbException {
        assert tid != null;
        if (tid.getXid() >= 0 && !Database.open)
            throw new DbException("Database is closed");
        // é¡µé¢ä»Žç¼“å­˜é©±é€æ—¶ï¼Œéœ€è¦èŽ·å–é¡µé¢ä¸Šçš„å†™é”
        // è¯•æƒ³ï¼Œå¦‚æžœé©±é€èŽ·å–å†™é”ä¸Žæ­¤æ–¹æ³•èŽ·å–é”å¹¶å‘å‘ç”Ÿï¼Œå¯èƒ½ä¼šå¯¼è‡´æ­¤é¡µé¢æ°¸è¿œç­‰å¾…é©±é€é¡µé¢ä¸Šçš„é”ï¼Œå› æ­¤é©±é€åŽå¿…é¡»é‡Šæ”¾é”
        // è€Œé¡µé¢èŽ·å–é”åŽï¼Œéœ€è¦åŒé‡åˆ¤æ–­è‡ªèº«æ˜¯å¦è¢«é©±é€
        // ä¹Ÿæœ‰å¯èƒ½è¿™é‡ŒèŽ·å–äº†é¡µé¢ä½†æ˜¯è¿˜æ²¡ä¸Šé”ï¼Œç¼“å­˜å°±é©±é€äº†å®ƒï¼Œå› æ­¤æœ€éœ€è¦åŒé‡éªŒè¯
        Page page = pagePool.get(pid);
        if (page == null) {
            synchronized (pagePool) {
                // åŒé‡éªŒè¯
                if (pagePool.containsKey(pid)) {
                    page = pagePool.get(pid);
                } else {
                    PageManager pm = Database.getCatalog().getPageManager(pid.getTableName());
                    try {
                        page = pm.readPage(pid);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                    while (this.pagePool.size() >= numPages) {
                        Debug.log("ç¼“å†²æ± æ»¡ï¼Œå°è¯•é©±é€é¡µé¢...");
                        try {
                            evictPage(1, false, false, true);
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }
                    // åœ¨ pagePool åŒæ­¥æœºåˆ¶å†…ï¼Œé¡µé¢æ— æ³•é©±é€
                    // å¹¶ä¸”æ²¡äººè·Ÿä»–ç«žäº‰ï¼Œæ€»èƒ½èŽ·å–é”
                    try {
                        lockPage(tid, page, perm, 0);
                    } catch (TimeoutException e) {
                        throw new RuntimeException(e);
                    }
                    this.pagePool.put(pid, page);
                    return page;
                }
            }
        }

        // è¿™é‡Œçš„é¡µé¢å¯èƒ½æ˜¯å·²ç»è¢«é©±é€çš„é¡µï¼Œå› æ­¤è¦åŒé‡éªŒè¯
        try {
            lockPage(tid, page, perm, 0);
            // æ‹¿åˆ°é”ä¹‹åŽï¼Œé¡µé¢ä¸å¯èƒ½è¢«é©±é€äº†ï¼Œå› æ­¤å¯ä»¥åˆ¤æ–­ä¸€ä¸‹
            if (pagePool.get(pid) != page) {
                // é¡µé¢ä¸ç›¸ç­‰ï¼Œå·²ç»è¢«é©±é€äº†
                Debug.log("é©±é€å•¦å•¦å•¦");
                this.transactionLockMap.get(tid).remove(page);
                return getPage(tid, pid, perm);
            }
            return page;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }


    /**
     * äº‹åŠ¡ä»¥æŸç§æƒé™é”å®šé¡µé¢ï¼Œè¿™å¯èƒ½ä¼šé€ æˆå µå¡ž
     *
     * @param tid           äº‹åŠ¡ï¼Œæˆ–è€…è¯´æ˜¯ä¸€ä¸ªçº¿ç¨‹
     * @param page          å¾…é”å®šçš„é¡µé¢
     * @param perm          æƒé™ï¼Œå¦‚æžœä¸º nullï¼Œåˆ™ä¸ä¼šå‘é¡µé¢ä¸­åŠ ä»»ä½•é”
     * @param timeoutMillis ç­‰å¾…é”çš„è¶…æ—¶æ—¶é—´ï¼Œå¯ä»¥è®¾ç½®ä¸º 0 æ ‡è¯†æ°¸ä¸è¶…æ—¶
     * @throws TimeoutException å¦‚æžœè¶…æ—¶æœªèƒ½èŽ·å¾—é”
     */
    public void lockPage(TransactionId tid, Page page, Permissions perm, long timeoutMillis) throws TimeoutException {
        if (perm == null) {
            return;
        }

        if (perm == Permissions.READ_ONLY) {
            if (!page.tryReadLock(tid, timeoutMillis)) {
                throw new TimeoutException();
            }
        } else if (perm == Permissions.READ_WRITE) {
            // å¦‚æžœçº¿ç¨‹æŒæœ‰è¯»é”æ¥ç”³è¯·å†™é”ï¼Œé‚£ä¹ˆé¦–å…ˆåº”è¯¥é‡Šæ”¾è¯»é”
            if (page.hasReadLock(tid)) {
                page.readUnLock(tid);
            }
            if (!page.tryWriteLock(tid, timeoutMillis)) {
                throw new TimeoutException();
            }
        }
        this.transactionLockMap.putIfAbsent(tid, ConcurrentHashMap.newKeySet());
        this.transactionLockMap.get(tid).add(page);
    }


    /**
     * é‡Šæ”¾äº‹åŠ¡åœ¨é¡µé¢ä¸ŠæŒ‡å®šçš„é”ï¼Œå¦‚æžœä¸å­˜åœ¨é”å°†ç›´æŽ¥è¿”å›ž
     * <P><strong>è¯·æ³¨æ„ï¼Œå¦‚æžœé¡µé¢æœªæŒæœ‰é”ï¼Œæ­¤æ–¹æ³•ä¼šé™é»˜è¿”å›žè€Œä¸æ˜¯æŠ›å‡ºä¸€ä¸ªå¼‚å¸¸</strong></P>
     *
     * @param tid  è¯·æ±‚è§£é”çš„äº¤æ˜“ID
     * @param page é¡µé¢
     * @param perm éœ€è¦é‡Šæ”¾çš„é”çš„æ¨¡å¼
     */
    public void unsafeReleasePage(TransactionId tid, Page page, Permissions perm) {
        if (page.hasWriteLock(tid) && perm == Permissions.READ_WRITE) {
            page.writeUnLock(tid);
        }
        if (page.hasReadLock(tid) && perm == Permissions.READ_ONLY) {
            page.readUnLock(tid);
        }
        if (this.transactionLockMap.containsKey(tid)) {
            if (!page.hasWriteLock(tid) && !page.hasReadLock(tid)) {
                this.transactionLockMap.get(tid).remove(page);
            }
            if (this.transactionLockMap.get(tid).isEmpty()) {
                this.transactionLockMap.remove(tid);
            }
        }
    }


    /**
     * é‡Šæ”¾ä¸Žç»™å®šäº‹åŠ¡å…³è”çš„æ‰€æœ‰é”ã€‚
     *
     * @param tid è¯·æ±‚è§£é”çš„äº¤æ˜“ID
     */
    public void transactionReleaseLock(TransactionId tid) {
        for (Page page : new HashSet<>(this.transactionLockMap.getOrDefault(tid, new HashSet<>()))) {
            unsafeReleasePage(tid, page, Permissions.READ_ONLY);
            unsafeReleasePage(tid, page, Permissions.READ_WRITE);
        }
    }

    /**
     * èŽ·å–äº‹åŠ¡æŒæœ‰é”çš„æ‰€æœ‰é¡µé¢
     *
     * @param tid äº‹åŠ¡ ID
     * @return äº‹åŠ¡æŒæœ‰é”çš„æ‰€æœ‰é¡µé¢
     */
    public Set<Page> getTransactionPage(TransactionId tid) {
        return new HashSet<>(this.transactionLockMap.getOrDefault(tid, new HashSet<>()));
    }

    /**
     * è¿”å›žäº‹åŠ¡åœ¨ç»™å®šé¡µé¢ä¸Šçš„é”
     * <p>å¦‚æžœäº‹åŠ¡æ²¡æœ‰æŒæœ‰é”ï¼Œå®ƒåº”è¯¥è¿”å›ž null</p>
     */
    public Page getPageLock(TransactionId tid, PageId pid) {
        if (!transactionLockMap.containsKey(tid)) {
            return null;
        }
        for (Page p : transactionLockMap.get(tid)) {
            if (p.getPageId().equals(pid)) {
                return p;
            }
        }
        return null;
    }

    /**
     * å¦‚æžœæŒ‡å®šçš„äº‹åŠ¡åœ¨æŒ‡å®šçš„é¡µé¢ä¸Šæœ‰é”ï¼Œåˆ™è¿”å›žçœŸ
     */
    public boolean holdsLock(TransactionId tid, Page page, Permissions perm) {
        if (perm == null) {
            throw new NullPointerException();
        }
        return perm == Permissions.READ_ONLY ? page.hasReadLock(tid) : page.hasWriteLock(tid);
    }

    /**
     * å¦‚æžœæŒ‡å®šçš„äº‹åŠ¡åœ¨ä»»ä½•é¡µé¢ä¸Šä¸Šæœ‰é”ï¼Œåˆ™è¿”å›žçœŸ
     */
    public boolean holdsAnyLock(TransactionId tid) {
        for (Page page : transactionLockMap.getOrDefault(tid, new HashSet<>())) {
            if (holdsLock(tid, page, Permissions.READ_ONLY) || holdsLock(tid, page, Permissions.READ_WRITE)) {
                return true;
            }
        }
        return false;
    }


    /**
     * å°†æ‰€æœ‰è„é¡µåˆ·æ–°åˆ°ç£ç›˜ã€‚
     */
    public synchronized void flushAllDirtyPages() throws IOException {
        for (Page page : new HashSet<>(this.pagePool.values())) {
            if (page.isDirty()) {
                var pm = Database.getCatalog().getPageManager(page.getPageId().getTableName());
                pm.writePage(page);
                page.markDirty(false);
            }
        }
    }

    /**
     * ä¸å®‰å…¨çš„é©±é€ä¸€ä¸ªé¡µé¢
     *
     * @param pid
     * @see #evictPage(long, boolean, boolean, boolean)
     */
    public void unsafeDiscardPage(PageId pid) {
        synchronized (pagePool) {
            this.pagePool.remove(pid);
        }
    }

    /**
     * å°†æŸä¸ªé¡µé¢åˆ·æ–°åˆ°ç£ç›˜
     *
     * @param pid æŒ‡ç¤ºè¦åˆ·æ–°çš„é¡µé¢çš„ ID
     */
    public synchronized void unsafeFlushPage(PageId pid) throws IOException {
        Page page = this.pagePool.get(pid);
        if (page == null)
            return;
        if (page.isDirty()) {
            var pm = Database.getCatalog().getPageManager(page.getPageId().getTableName());
            pm.writePage(page);
            page.markDirty(false);
        }
    }


    /**
     * ä»Žç¼“å†²æ± ä¸­ä¸¢å¼ƒä¸€äº›é¡µé¢ã€‚å°†é¡µé¢åˆ·æ–°åˆ°ç£ç›˜ä»¥ç¡®ä¿è„é¡µåœ¨ç£ç›˜ä¸Šå¾—åˆ°æ›´æ–°ã€‚
     * <P><strong>é©±é€å°†èŽ·å–é¡µé¢ä¸Šçš„å†™é”ä»¥ä¿è¯æ²¡æœ‰å…¶ä»–äº‹åŠ¡å¼•ç”¨å®ƒ</strong></P>
     *
     * @param timeoutMillis      èŽ·å–é”æ—¶ç­‰å¾…çš„æ—¶é—´ï¼Œä¸º 0 è¡¨ç¤ºæ— é™ç­‰å¾…ï¼Œä¸ªä½æ•°è¡¨ç¤ºç«‹å³è¿”å›ž
     * @param many               æŒ‡ç¤ºæ˜¯å¦æ˜¯é©±é€ä¸€ä¸ªé¡µé¢è¿˜æ˜¯é©±é€å¤šä¸ªé¡µé¢
     * @param random             å½“ many ä¸º true æ—¶ï¼Œæ­¤å‚æ•°å†³å®šæ˜¯éšæœºé©±é€å¤šä¸ªé¡µé¢è¿˜æ˜¯å°è¯•é©±é€å…¨éƒ¨
     * @param evictDirtyAndFlush æŒ‡ç¤ºæ˜¯å¦èƒ½å¤Ÿé©±é€è„é¡µï¼Œå¦‚æžœèƒ½é©±é€è„é¡µï¼Œé©±é€å‰éœ€è¦è½ç›˜ï¼›å¦åˆ™ï¼Œå°†ç»ä¸ä¼šé©±é€è„é¡µ
     * @throws DbException å¦‚æžœæ— æ³•é©±é€è‡³å°‘ä¸€ä¸ªé¡µé¢
     */
    public void evictPage(long timeoutMillis, boolean many, boolean random, boolean evictDirtyAndFlush) throws DbException, IOException {
        // é¡µé¢ä»Žç¼“å­˜é©±é€æ—¶ï¼Œéœ€è¦èŽ·å–é¡µé¢ä¸Šçš„å†™é”
        // è¯•æƒ³ï¼Œå¦‚æžœé©±é€èŽ·å–å†™é”ä¸Žæ­¤æ–¹æ³•èŽ·å–é”å¹¶å‘å‘ç”Ÿï¼Œå¯èƒ½ä¼šå¯¼è‡´æ­¤é¡µé¢æ°¸è¿œç­‰å¾…é©±é€é¡µé¢ä¸Šçš„é”ï¼Œå› æ­¤é©±é€åŽå¿…é¡»é‡Šæ”¾é”
        // è€Œé¡µé¢èŽ·å–é”åŽï¼Œéœ€è¦åŒé‡åˆ¤æ–­è‡ªèº«æ˜¯å¦è¢«é©±é€
        // ä¹Ÿæœ‰å¯èƒ½è¿™é‡ŒèŽ·å–äº†é¡µé¢ä½†æ˜¯è¿˜æ²¡ä¸Šé”ï¼Œç¼“å­˜å°±é©±é€äº†å®ƒï¼Œå› æ­¤æœ€éœ€è¦åŒé‡éªŒè¯
        boolean evict = false;
        synchronized (pagePool) {
            for (Map.Entry<PageId, Page> it : new HashSet<>(this.pagePool.entrySet())) {
                AbstractPage page = (AbstractPage) it.getValue();
                if (!page.getReaders().isEmpty() && timeoutMillis == 0) {
                    Debug.log("è¿™ä¸ªé€¼ä¸å¯¹åŠ²");
                }
                if ((evictDirtyAndFlush || !page.isDirty())
                        && page.tryWriteLock(BUFFER_POOL_EVICT_TRANSACTION, timeoutMillis)) {
                    try {
                        if (!evictDirtyAndFlush && page.isDirty())
                            continue;
                        if (page.isDirty())
                            unsafeFlushPage(page.getPageId());
                        this.pagePool.remove(page.getPageId());
                    } finally {
                        page.writeUnLock(BUFFER_POOL_EVICT_TRANSACTION);
                    }

                    evict = true;
                    if (!many || (random && Math.random() < 0.25))
                        return;
                }
            }
        }
        if (!evict)
            throw new DbException("å†…å­˜å·²æ»¡ï¼Œä¸”æ— æ³•é©±é€é¡µé¢");
    }

    // for test
    /**
     * å°†æ‰€æœ‰é¡µåˆ·æ–°åˆ°ç£ç›˜ã€‚
     */
    public synchronized void flushAllPages() throws IOException {
        for (Page page : new HashSet<>(this.pagePool.values())) {
            var pm = Database.getCatalog().getPageManager(page.getPageId().getTableName());
            pm.writePage(page);
            page.markDirty(false);

        }
    }

}


