package novadb.index.btree;

import novadb.common.ByteArray;
import novadb.common.Database;
import novadb.exception.DbException;
import novadb.storage.*;
import lombok.Getter;
import lombok.Setter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
public class BTreeSuperPage extends AbstractPage {
    @Getter
    @Setter
    private PageId btreeRootPageId;
    @Getter
    private final Type type;
    private final byte[] header;


    private static class EmptyBTreePage extends AbstractPage {

        byte category;

        public EmptyBTreePage(PageId pid, byte category) {
            setPid(pid);
            this.category = category;
        }

        @Override
        public ByteArray serialized() {
            return ByteArray.allocate(BufferPool.getPageSize()).writeByte(category);
        }

        @Override
        public int getMaxNumEntries() {
            return 0;
        }

        @Override
        public List<Integer> getEmptySlots() {
            return null;
        }
    }

    /**
     * ä»Žç£ç›˜ä¸­è¯»å–ç‰¹å®šå­—èŠ‚æµåˆå§‹åŒ–è¶…çº§é¡µ
     *
     * @param byteAr å­—èŠ‚æµ
     */
    public BTreeSuperPage(ByteArray byteAr, PageId pid) {
        assert pid.getPageNumber() == 0;
        super.pid = pid;
        this.header = new byte[getHeaderSize()];

        switch (byteAr.readByte()) {
            case 0 -> {
                this.type = Type.INT_TYPE;
            }
            case 1 -> {
                this.type = Type.DOUBLE_TYPE;
            }
            case 2 -> {
                this.type = Type.STRING_TYPE;
            }
            default -> {
                throw new RuntimeException("æ— æ³•è§£æžçš„ç±»åž‹");
            }
        }
        this.btreeRootPageId = new PageId(pid.getTableName(), byteAr.readInt());
        for (int i = 0; i < header.length; i++) {
            header[i] = byteAr.readByte();
        }
        markSlotUsed(0, true, header);
    }

    /**
     * åˆ›å»ºä¸€ä¸ªç©ºçš„è¶…çº§é¡µ
     *
     * @param type ç´¢å¼•ç±»åž‹
     * @return è¿”å›žå­—èŠ‚æ•°ç»„
     */
    public static ByteArray createEmptyPageData(Type type) {
        ByteArray byteArray = ByteArray.allocate(BufferPool.getPageSize());
        switch (type) {
            case INT_TYPE -> byteArray.writeByte((byte) 0);
            case DOUBLE_TYPE -> byteArray.writeByte((byte) 1);
            case STRING_TYPE -> byteArray.writeByte((byte) 2);
        }
        return byteArray;
    }


    @Override
    public ByteArray serialized() {
        ByteArray byteArray = ByteArray.allocate(BufferPool.getPageSize());

        switch (type) {
            case INT_TYPE -> byteArray.writeByte((byte) 0);
            case DOUBLE_TYPE -> byteArray.writeByte((byte) 1);
            case STRING_TYPE -> byteArray.writeByte((byte) 2);
        }

        byteArray.writeInt(getBtreeRootPageId().getPageNumber());

        for (byte b : header) {
            byteArray.writeByte(b);
        }
        return byteArray;
    }

    /**
     * æ­¤æ–¹æ³•è¿”å›žé¡µé¢æ’æ§½æ•°ç›®
     *
     * @return é¡µé¢æ’æ§½æ•°ç›®
     */
    @Override
    public int getMaxNumEntries() {
        return (BufferPool.getPageSize() - 4 - 1) * 8;
    }

    /**
     * è®¡ç®— B+ å†…éƒ¨é¡µé¡µçœ‰ä¸­çš„å­—èŠ‚æ•°ï¼Œæ¯ä¸ªæ¡ç›®å ç”¨ entrySize å­—èŠ‚
     *
     * @return æ ‡å¤´ä¸­çš„å­—èŠ‚æ•°
     */
    private int getHeaderSize() {
        // å®žé™…éœ€è¦ getMaxNumEntries() + 1 ä¸ªæ§½ä½
        int slotsPerPage = getMaxNumEntries(), hb = (slotsPerPage / 8);
        if (hb * 8 < slotsPerPage) {
            hb++;
        }
        return hb;
    }

    @Override
    public List<Integer> getEmptySlots() {
        List<Integer> ans = new ArrayList<>();
        for (int i = 0; i < getMaxNumEntries(); i++) {
            if (!isSlotUsed(i, header)) {
                ans.add(i);
            }
        }
        return ans;
    }


    /**
     * èŽ·å–ä¸€ä¸ªç©ºé¡µï¼Œå¹¶ä¸”åŽŸå­çš„å°†å…¶æ ‡è®°ä¸ºå·²ä½¿ç”¨ï¼Œå…¶ä»–çº¿ç¨‹æ— æ³•ç»§ç»­èŽ·å–æ­¤ç©ºé¡µï¼Œé™¤éžé¡µè¢«æ˜¾ç¤ºçš„é‡Šæ”¾
     * <p>æ­¤æ–¹æ³•ä¼šè‡ªåŠ¨è°ƒç”¨ {@link novadb.storage.PageManager} å†™å…¥ä¸€ä¸ªç©ºé¡µï¼Œ<strong>ä»¥åŠï¼Œå°†è‡ªèº«æ§½ä½çš„å˜åŒ–å†™å…¥ç£ç›˜</strong>ï¼Œå› æ­¤
     * <strong>æ­¤æ–¹æ³•åœ¨è°ƒç”¨æ—¶æ— éœ€èŽ·å–é¡µé¢ä¸Šçš„é”ï¼Œä¹Ÿæ— éœ€æ ‡è®°è„é¡µ</strong></p>
     *
     * @param category ç©ºé¡µçš„ç±»åˆ«
     * @return è¿”å›žæ–°åˆ›å»ºçš„ç©ºé¡µ IDï¼Œåº”è¯¥é€šè¿‡ {@link BTreePageHolder} æ¥å®žé™…èŽ·å–é¡µé¢
     */
    public synchronized PageId malloc(byte category) throws IOException {
        for (int i = 0; i < getMaxNumEntries(); i++) {
            if (!isSlotUsed(i, header)) {
                markSlotUsed(i, true, header);
                PageManager pm = Database.getCatalog().getPageManager(pid.getTableName());
                // å‘ç£ç›˜ä¸­å†™å…¥ç©ºé¡µï¼Œä»…è®¾ç½®é¡µçš„ç±»åˆ«
                PageId pageId = new PageId(pid.getTableName(), i);
                pm.writePage(new EmptyBTreePage(pageId, (byte) category));
                pm.writePage(this);
                return pageId;
            }
        }
        throw new RuntimeException("ç©ºé—´å·²è€—å°½");
    }


    /**
     * å›žæ”¶ä¸€ä¸ªé¡µé¢, <strong>è¯­ä¹‰ä¸Ž malloc ç›¸å</strong>
     *
     * @param pid å¾…å›žæ”¶çš„é¡µé¢
     */
    public synchronized void free(PageId pid) throws DbException {
        if (!pid.getTableName().equals(super.pid.getTableName())) {
            throw new DbException("æ¨¡å¼ä¸åŒ¹é…");
        }
        markSlotUsed(pid.getPageNumber(), false, header);
        try {
            Database.getCatalog().getPageManager(pid.getTableName()).writePage(this);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}

