package novadb.log;

import novadb.common.ByteArray;
import novadb.common.Database;
import novadb.common.DbFile;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.storage.*;
import novadb.transaction.TransactionId;
import lombok.Data;
import lombok.Getter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * æ­¤ç±»å®žçŽ°ä¸Ž {@link HeapPageManager} åŸºæœ¬ä¸€è‡´
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
@Data
public class UndoLogPageManager implements PageManager {
    @Getter
    private String tableName;
    @Getter
    private DbFile dbFile;

    private final Set<UndoLogId> pool;

    public UndoLogPageManager(String tableName, DbFile dbFile) throws DbException, IOException {
        this.tableName = tableName;
        this.dbFile = dbFile;
        this.pool = ConcurrentHashMap.newKeySet();
    }

    /**
     * è¿”å›žæ­¤ HeapFile ä¸­çš„é¡µæ•°ã€‚
     * <p><strong>è¿™ä¸ªå‡½æ•°å¿…é¡»è¦å®žæ—¶è¿›è¡Œè®¡ç®—ï¼Œè€Œä¸èƒ½ç¼“å­˜ä¸‹æ¥</strong></p>
     */
    public int numPages() throws IOException {
        return (int) (dbFile.getLength() / BufferPool.getPageSize());
    }

    @Override
    public synchronized Page readPage(PageId pid) throws IOException {
        long offset = (long) pid.getPageNumber() * BufferPool.getPageSize();
        if (pid.getPageNumber() == 0) {
            UndoLogSuperPage page = null;
            if (dbFile.getLength() < BufferPool.getPageSize()) {
                page = new UndoLogSuperPage(ByteArray.allocate(BufferPool.getPageSize()), pid);
                writePage(page);
            } else {
                page = new UndoLogSuperPage(dbFile.read(offset, BufferPool.getPageSize()), pid);
            }
            return page;
        }
        if (offset >= dbFile.getLength()) {
            throw new NoSuchElementException();
        }
        return new UndoLogPage(dbFile.read(offset, BufferPool.getPageSize()), pid);
    }

    @Override
    public synchronized void writePage(Page page) throws IOException {
        dbFile.write((long) page.getPageId().getPageNumber() * BufferPool.getPageSize(), page.serialized());
    }

    @Override
    public void close() {
        dbFile.close();
    }

    /**
     * åˆå§‹åŒ–ç©ºé—²ç©ºé—´ï¼Œæ­¤æ–¹æ³•å¿…é¡»è¦ç­‰åˆ° {@link novadb.common.Catalog} åˆå§‹åŒ–å®Œæ¯•åŽè°ƒç”¨
     *
     * @throws IOException
     */
    public void loadFreePage() throws IOException {
        int numPages = (int) (dbFile.getLength() / BufferPool.getPageSize());
        for (int i = 1; i < numPages; i++) {
            Page page = readPage(new PageId(tableName, i));
            List<Integer> emptySlots = page.getEmptySlots();
            if (emptySlots.size() > 0) {
                pool.addAll(toUndoLogIdSet(emptySlots, page.getPageId()));
            }
        }
    }

    public Set<UndoLogId> toUndoLogIdSet(List<Integer> emptySlots, PageId pageId) {
        Set<UndoLogId> set = new HashSet<>();
        for (Integer emptySlot : emptySlots) {
            set.add(new UndoLogId(pageId, emptySlot));
        }
        return set;
    }


    /**
     * åˆ†é…ä¸€ä¸ªç©ºé—²çš„æ’æ§½ï¼Œå¦‚æžœæ’æ§½æ•°ä¸å¤Ÿï¼Œåˆ™æ–°å»ºä¸€ä¸ªé¡µé¢
     *
     * @return Pair<PageId, Integer>
     */
    public synchronized UndoLogId malloc() throws IOException {
        if (pool.isEmpty()) {
            if (dbFile.getLength() == 0) {
                // å…ˆåˆ›å»ºè¶…çº§é¡µ
                readPage(new PageId(tableName, 0));
            }
            createNewPage();
            return malloc();
        }
        UndoLogId rid = null;
        for (UndoLogId recordId : pool) {
            rid = recordId;
            break;
        }
        pool.remove(rid);
        return rid;
    }

    /**
     * å›žæ”¶ä¸€ä¸ªæ’æ§½
     *
     * @param rid
     */
    public synchronized void free(UndoLogId rid) {
        pool.add(rid);
    }


    private synchronized void createNewPage() throws IOException {
        int numPages = (int) (dbFile.getLength() / BufferPool.getPageSize());
        UndoLogPage page = new UndoLogPage(UndoLogPage.createEmptyPageData(), new PageId(tableName, numPages));
        writePage(page);
        for (UndoLogId recordId : toUndoLogIdSet(page.getEmptySlots(), page.getPageId())) {
            if (pool.contains(recordId)) {
                throw new RuntimeException("å¼‚å¸¸é”™è¯¯");
            }
            pool.add(recordId);
        }
    }


    /**
     * è¿”å›ž UndoLogPage çš„è¿­ä»£å™¨ï¼Œä»Žç¬¬ä¸€é¡µå¼€å§‹ï¼Œä»–åº”è¯¥è°ƒç”¨ {@link BufferPool} è¯»å–é¡µé¢ï¼Œå¹¶ä»¥åªè¯»æ¨¡å¼é”å®šé¡µé¢
     */
    public Iterator<UndoLogPage> iterator(TransactionId tid) throws IOException, DbException {
        int n = (int) (this.dbFile.getLength() / BufferPool.getPageSize());
        List<UndoLogPage> pages = new ArrayList<>();
        for (int i = 1; i < n; i++) {
            pages.add((UndoLogPage) Database.getBufferPool()
                    .getPage(tid, new PageId(tableName, i), Permissions.READ_ONLY));
        }
        return pages.iterator();
    }

    public void malloc(UndoLogId id) {
        pool.remove(id);
    }
}

