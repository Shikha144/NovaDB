package novadb.common;

import lombok.Data;
import lombok.Getter;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.NoSuchElementException;

/**
 * åœ¨ HelloDb ä¸­ï¼Œä¸Žç£ç›˜æ‰“äº¤é“æ˜¯å†æ­£å¸¸ä¸è¿‡çš„äº‹æƒ…ï¼Œæ­¤ç±»å°è£…äº†ä¸€äº›æ–¹æ³•æ¥ç®€åŒ–æ“ä½œï¼Œ<strong>æ­¤ç±»çš„ä»»ä½•æ–¹æ³•éƒ½æ˜¯ä¸¥æ ¼å¹¶å‘å®‰å…¨çš„</strong>
 * @Author happysnaker
 * @Date 2022/11/15
 * @Email happysnaker@foxmail.com
 */
public class DbFile {
    @Getter
    private final File file;

    public DbFile(File file) throws FileNotFoundException {
        this.file = file;
    }

    public DbFile(String file) throws FileNotFoundException {
        this(new File(file));
    }


    /**
     * å‘æ–‡ä»¶ä¸­æŒ‡å®šåç§»å†™å…¥æ•°æ®ï¼Œæ­¤æ–¹æ³•é»˜è®¤å¼ºåˆ¶åˆ·æ–°ç¼“å†²
     * @param offset åç§»
     * @param data æ•°æ®
     * @throws IOException
     */
    public synchronized void write(long offset, ByteArray data) throws IOException {
        write(offset, data, true);
    }

    /**
     * å‘æ–‡ä»¶ä¸­æŒ‡å®šåç§»å†™å…¥æ•°æ®
     * @param offset åç§»
     * @param data æ•°æ®
     * @param flush æŒ‡ç¤ºæ˜¯å¦è¦å¼ºåˆ¶åˆ·æ–°
     * @throws IOException
     */
    public synchronized void write(long offset, ByteArray data, boolean flush) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
            raf.seek(offset);
            for (int i = 0; i < data.length(); i++) {
                raf.write(data.get(i));
            }
//            raf.write(data.getByteArray());

            if (flush) {
                raf.getFD().sync();
                raf.getChannel().force(true);
            }
        }
    }

    /**
     * å‘æ–‡ä»¶æœ«å°¾è¿½åŠ æ•°æ®
     * @param data æ•°æ®
     * @param flush æŒ‡ç¤ºæ˜¯å¦è¦å¼ºåˆ¶åˆ·æ–°
     * @throws IOException
     */
    public synchronized void append(ByteArray data, boolean flush) throws IOException {
        write(file.length(), data, flush);
    }

    /**
     * ä»Žæ–‡ä»¶ä¸­æŒ‡å®šåç§»è¯»å–å›ºå®šå¤§å°çš„æ•°æ®ï¼Œå¹¶æ”¾å…¥å­—èŠ‚æ•°ç»„ä¸­
     * @param offset åç§»
     * @param buffer å­—èŠ‚æ•°ç»„
     * @throws IOException
     * @throws NoSuchElementException å¦‚æžœå†…å®¹ä¸è¶³ä»¥å¡«æ»¡å­—èŠ‚æ•°ç»„
     */
    public synchronized void read(long offset, ByteArray buffer) throws IOException, NoSuchElementException {
        byte[] bytes = new byte[buffer.length()];
        try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
            raf.seek(offset);
            int read = raf.read(bytes);
            if (read != bytes.length) {
                throw new NoSuchElementException("è¯»å–é•¿åº¦ä¸Žç¼“å†²åŒºé•¿åº¦ä¸ç›¸ç­‰");
            }
        }
        buffer.update(0, ByteBuffer.wrap(bytes));
    }

    /**
     * ä»Žæ–‡ä»¶ä¸­æŒ‡å®šåç§»è¯»å–å›ºå®šå¤§å°çš„æ•°æ®ï¼Œå¹¶è¿”å›žå­—èŠ‚æ•°ç»„
     * @param offset æŒ‡å®šåç§»
     * @param len è¦è¯»å–çš„é•¿åº¦
     * @return å›ºå®šå¤§å°çš„å­—èŠ‚æ•°ç»„
     * @throws IOException
     * @throws NoSuchElementException å¦‚æžœæ–‡ä»¶å†…å®¹ä»ŽæŒ‡å®šåç§»å¼€å§‹ä¸è¶³ len å­—èŠ‚æŠ›å‡º
     */
    public synchronized ByteArray read(long offset, int len) throws IOException, NoSuchElementException {
        ByteArray array = ByteArray.allocate(len);
        read(offset, array);
        return array;
    }

    /**
     *è®¾ç½®æ­¤æ–‡ä»¶çš„é•¿åº¦ã€‚ <p> å¦‚æžœ {@code length} æ–¹æ³•è¿”å›žçš„æ–‡ä»¶çš„å½“å‰é•¿åº¦å¤§äºŽ {@code newLength} å‚æ•°ï¼Œ
     * é‚£ä¹ˆæ–‡ä»¶å°†è¢«æˆªæ–­ã€‚åœ¨è¿™ç§æƒ…å†µä¸‹ï¼Œå¦‚æžœ {@code getFilePointer} æ–¹æ³•è¿”å›žçš„æ–‡ä»¶åç§»é‡å¤§äºŽ {@code newLength}ï¼Œ
     * é‚£ä¹ˆåœ¨æ­¤æ–¹æ³•è¿”å›žåŽåç§»é‡å°†ç­‰äºŽ {@code newLength}ã€‚ <p> å¦‚æžœ {@code length} æ–¹æ³•è¿”å›žçš„æ–‡ä»¶çš„å½“å‰é•¿åº¦å°äºŽ {@code newLength} å‚æ•°ï¼Œ
     * é‚£ä¹ˆæ–‡ä»¶å°†è¢«æ‰©å±•ã€‚åœ¨è¿™ç§æƒ…å†µä¸‹ï¼Œæ–‡ä»¶æ‰©å±•éƒ¨åˆ†çš„å†…å®¹æœªå®šä¹‰ã€‚
     *
     * @param      newLength    æ‰€éœ€çš„æ–‡ä»¶é•¿åº¦
     * @throws     IOException  If an I/O error occurs
     */
    public synchronized void setLength(long newLength) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
            raf.setLength(newLength);
        }
    }

    /**
     * èŽ·å–æ–‡ä»¶é•¿åº¦
     */
    public long getLength() throws IOException {
        return getFile().length();
    }

    /**
     * å…³é—­æ–‡ä»¶å¥æŸ„
     */
    public void close() {

    }
}

