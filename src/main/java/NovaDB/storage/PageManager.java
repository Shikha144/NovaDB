package novadb.storage;

import novadb.common.DbFile;
import lombok.Getter;

import java.io.File;
import java.io.IOException;

/**
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
public interface PageManager {
    /**
     * ä»Žç£ç›˜ä¸­è¯»å–ä¸€é¡µ
     * @param pid é¡µ ID
     * @return é¡µ
     */
    Page readPage(PageId pid) throws IOException;

    /**
     * å‘ç£ç›˜ä¸­å†™å…¥é¡µ
     * @param page å¾…å†™å…¥çš„é¡µ
     */
    void writePage(Page page) throws IOException;

    /**
     * èŽ·å–ä¸Žæ­¤ç±»é¡µå…³è”çš„è¡¨
     */
    String getTableName();

    /**
     * å…³é—­æ–‡ä»¶é€šé“
     */
    void close();
}

