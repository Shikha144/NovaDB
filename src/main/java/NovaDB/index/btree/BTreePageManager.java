package novadb.index.btree;

import novadb.common.ByteArray;
import novadb.common.Catalog;
import novadb.common.DbFile;
import novadb.exception.DbException;
import novadb.storage.*;
import lombok.Data;

import java.io.IOException;

/**
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
@Data
public class BTreePageManager implements PageManager {
    private String tableName;

    private DbFile dbFile;


    public BTreePageManager(String tableName, DbFile dbFile) throws DbException, IOException {
        this.tableName = tableName;
        this.dbFile = dbFile;
    }


    @Override
    public synchronized Page readPage(PageId pid) throws IOException {
        if (pid.getPageNumber() == 0) {
            return readSuperPage();
        }
        ByteArray read = dbFile.read((long) pid.getPageNumber() * BufferPool.getPageSize(), BufferPool.getPageSize());
        return switch (read.readByte(0)) {
            case BTreePage.INTERNAL -> new BTreeInternalPage(read, pid);
            case BTreePage.LEAF -> new BTreeLeafPage(read, pid);
            default -> {
                throw new RuntimeException("ç±»åž‹ä¸åŒ¹é…");
            }
        };
    }


    private Page readSuperPage() throws IOException {
        // åˆå§‹åŒ–è¶…çº§é¡µ
        if (dbFile.getLength() < BufferPool.getPageSize()) {
            Page page = new BTreeSuperPage(BTreeSuperPage.createEmptyPageData(
                    Catalog.getFieldTypeFromIndexTableName(tableName)),
                    new PageId(tableName, 0)
            );
            writePage(page);
            return page;
        }
        return new BTreeSuperPage(dbFile.read(0, BufferPool.getPageSize()), new PageId(tableName, 0));
    }


    @Override
    public synchronized void writePage(Page page) throws IOException {
        dbFile.write((long) page.getPageId().getPageNumber() * BufferPool.getPageSize(), page.serialized());
    }


    @Override
    public void close() {
        dbFile.close();
    }
}

