package novadb.storage;

import novadb.common.ByteArray;
import novadb.common.DbFile;
import novadb.exception.DbException;
import lombok.Data;
import lombok.Getter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
@Data
public class HeapPageManager implements PageManager {
    @Getter
    private String tableName;
    @Getter
    private DbFile dbFile;

    private final Set<RecordId> pool;

    public HeapPageManager(String tableName, DbFile dbFile) throws DbException, IOException {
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
        if (offset >= dbFile.getLength()) {
            throw new NoSuchElementException();
        }
        return new HeapPage(dbFile.read(offset, BufferPool.getPageSize()), pid);
    }

    @Override
    public synchronized void writePage(Page page) throws IOException {
        ByteArray serialized = page.serialized();
        assert serialized.length() == BufferPool.getPageSize();
        dbFile.write((long) page.getPageId().getPageNumber() * BufferPool.getPageSize(), serialized);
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
        for (int i = 0; i < numPages; i++) {
            Page page = readPage(new PageId(tableName, i));
            List<Integer> emptySlots = page.getEmptySlots();
            if (emptySlots.size() > 0) {
                pool.addAll(toRecordIdSet(emptySlots, page.getPageId()));
            }
        }
    }

    public Set<RecordId> toRecordIdSet(List<Integer> emptySlots, PageId pageId) {
        Set<RecordId> set = new HashSet<>();
        for (Integer emptySlot : emptySlots) {
            set.add(new RecordId(pageId, emptySlot));
        }
        return set;
    }

    /**
     * åˆ†é…ä¸€ä¸ªç©ºé—²çš„æ’æ§½ï¼Œå¦‚æžœæ’æ§½æ•°ä¸å¤Ÿï¼Œåˆ™æ–°å»ºä¸€ä¸ªé¡µé¢
     *
     * @return Pair<PageId, Integer>
     */
    public synchronized RecordId malloc() throws IOException {
        if (pool.isEmpty()) {
            createNewPage();
            return malloc();
        }
        RecordId rid = null;
        for (RecordId recordId : pool) {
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
    public synchronized void free(RecordId rid) {
        pool.add(rid);
    }


    private synchronized void createNewPage() throws IOException {
        int numPages = (int) (dbFile.getLength() / BufferPool.getPageSize());
        HeapPage page = new HeapPage(HeapPage.createEmptyPageData(), new PageId(tableName, numPages));
        writePage(page);
        for (RecordId recordId : toRecordIdSet(page.getEmptySlots(), page.getPageId())) {
            if (pool.contains(recordId)) {
                throw new RuntimeException("å¼‚å¸¸é”™è¯¯");
            }
            pool.add(recordId);
        }
    }


    public synchronized void malloc(RecordId recordId) {
        pool.remove(recordId);
    }
}

