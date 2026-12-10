package novadb.index.hash;

import novadb.common.ByteArray;
import novadb.common.ByteList;
import novadb.common.Catalog;
import novadb.common.DbFile;
import novadb.exception.DbException;
import novadb.storage.BufferPool;
import novadb.storage.Page;
import novadb.storage.PageId;
import novadb.storage.PageManager;
import lombok.Data;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * @Author happysnaker
 * @Date 2023/1/4
 * @Email happysnaker@foxmail.com
 */
@Data
public class HashPageManager implements PageManager {

    private String tableName;

    private DbFile dbFile;


    public HashPageManager(String tableName, DbFile dbFile) throws DbException, IOException {
        this.tableName = tableName;
        this.dbFile = dbFile;
    }

    @Override
    public synchronized Page readPage(PageId pid) throws IOException {
        long offset = (long) pid.getPageNumber() * BufferPool.getPageSize();
        if (dbFile.getLength() < offset + BufferPool.getPageSize()) {
            throw new NoSuchElementException();
        }
        return new HashPage(dbFile.read(offset, BufferPool.getPageSize()), pid);
    }

    @Override
    public synchronized void writePage(Page page) throws IOException {
        dbFile.write((long) page.getPageId().getPageNumber() * BufferPool.getPageSize(), page.serialized());
    }

    /**
     * åˆ›å»º n ä¸ªæ–°é¡µï¼Œå½“ n <= 0 æ—¶ï¼Œæ­¤æ–¹æ³•è¿”å›žæ€»é¡µæ•°
     * @return è¿”å›žæ€»çš„é¡µé¢æ•°é‡
     */
    public synchronized int malloc(int n) throws IOException {
        if (n == 0) {
            return (int) ((dbFile.getLength()) / BufferPool.getPageSize());
        }
        ByteArray data = ByteArray.allocate(n * BufferPool.getPageSize());
        dbFile.setLength(dbFile.getLength() + (long) n * BufferPool.getPageSize());
        int size = (int) ((dbFile.getLength()) / BufferPool.getPageSize());
        return size;
    }

    public synchronized Iterator<HashPage> iterator() throws IOException {
        List<HashPage> pageList = new ArrayList<>();
        for (int i = 0; i < malloc(0); i++) {
            pageList.add((HashPage) readPage(new PageId(tableName, i)));
        }
        return pageList.iterator();
    }


    @Override
    public void close() {
    }
}

