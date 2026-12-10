package novadb.index.btree;

import novadb.common.ByteArray;
import novadb.common.Catalog;
import novadb.exception.DbException;
import novadb.execution.Predicate;
import novadb.index.EntryId;
import novadb.storage.BufferPool;
import novadb.storage.Field;
import novadb.storage.PageId;
import lombok.Getter;
import lombok.Setter;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
public class BTreeLeafPage extends BTreePage {
    private final byte[] header;
    private final BTreeLeafEntry[] entries;

    @Getter
    @Setter
    private int leftSibling;
    @Getter
    @Setter
    private int rightSibling;

    public BTreeLeafPage(ByteArray byteAr, PageId pid){
        super(byteAr.readByte(), new PageId(pid.getTableName(), byteAr.readInt()), pid);

        assert category == LEAF;

        this.leftSibling = byteAr.readInt();
        this.rightSibling = byteAr.readInt();

        int numSlots = getMaxNumEntries();

        this.header = new byte[getHeaderSize()];
        this.entries = new BTreeLeafEntry[numSlots];

        for (int i = 0; i < header.length; i++) {
            header[i] = byteAr.readByte();
        }
        for (int i = 0; i < entries.length; i++) {
            try {
                entries[i] = BTreeLeafEntry.parse(byteAr, type, Catalog.getTableNameFromIndexTableName(pid.getTableName()));
                entries[i].setEntryId(new EntryId(pid, i));
            } catch (ParseException e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Override
    public ByteArray serialized() {
        ByteArray byteAr = ByteArray.allocate(BufferPool.getPageSize());
        byteAr.writeByte(category)
                .writeInt(parent.getPageNumber())
                .writeInt(leftSibling)
                .writeInt(rightSibling);
        for (byte b : header) {
            byteAr.writeByte(b);
        }
        for (BTreeLeafEntry entry : entries) {
            byteAr.writeByteArray(entry.serialized());
        }
        return byteAr;
    }

    @Override
    public int getMaxNumEntries() {
        // key çš„é•¿åº¦ + pageNo + recordNo
        int bitsPerTupleIncludingHeader = (type.getLen() + 4 + 4) * 8 + 1;
        // ä¸‰ä¸ªé¢å¤–æŒ‡é’ˆï¼Œä¸€å­—èŠ‚ç±»åˆ«
        int extraBits = 3 * 4 * 8 + 8;
        return (BufferPool.getPageSize() * 8 - extraBits) / bitsPerTupleIncludingHeader;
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
        for (int i = 0; i < entries.length; i++) {
            if (!isSlotUsed(i, header)) {
                ans.add(i);
            }
        }
        return ans;
    }


    /**
     * ä»Žé¡µé¢ä¸­åˆ é™¤æŒ‡å®šçš„å…ƒç»„ï¼›åº”è¯¥æ›´æ–°å…ƒç»„ä»¥åæ˜ å®ƒä¸å†å­˜å‚¨åœ¨ä»»ä½•é¡µé¢ä¸Šã€‚
     *
     * @param t è¦åˆ é™¤çš„æ¡ç›®
     * @throws DbException å¦‚æžœè¿™ä¸ªå…ƒç»„ä¸åœ¨è¿™ä¸ªé¡µé¢ä¸Šï¼Œæˆ–è€…å…ƒç»„æ’æ§½å·²ç»æ˜¯ç©ºçš„ã€‚
     */
    public void deleteEntry(BTreeLeafEntry t) throws DbException {
        var eid = t.getEntryId();
        if ((eid.getPid().getPageNumber() != pid.getPageNumber()) || (!eid.getPid().getTableName().equals(pid.getTableName())))
            throw new DbException("tried to delete tuple on invalid page or table");
        if (!isSlotUsed(eid.getEntryNumber(), header))
            throw new DbException("tried to delete null tuple.");
        markSlotUsed(eid.getEntryNumber(), false, header);
        t.setEntryId(null);
    }


    /**
     * å°†æŒ‡å®šçš„å…ƒç»„æ·»åŠ åˆ°é¡µé¢ï¼Œä»¥ä¾¿æ‰€æœ‰è®°å½•ä¿æŒæŽ’åºé¡ºåºï¼›åº”è¯¥æ›´æ–°å…ƒç»„ä»¥åæ˜ å®ƒçŽ°åœ¨å­˜å‚¨åœ¨è¯¥é¡µé¢ä¸Šã€‚
     *
     * @param t è¦æ·»åŠ çš„å…ƒç»„ã€‚
     * @throws DbException å¦‚æžœé¡µé¢å·²æ»¡ï¼ˆæ²¡æœ‰ç©ºæ§½ï¼‰æˆ– tupledesc ä¸åŒ¹é…ã€‚
     */
    public void insertEntry(BTreeLeafEntry t) throws DbException {
        if (t.getKey().getType() != type)
            throw new DbException("type mismatch, in addTuple");

        // find the first empty slot
        int emptySlot = -1;
        for (int i = 0; i < entries.length; i++) {
            if (!isSlotUsed(i, header)) {
                emptySlot = i;
                break;
            }
        }

        if (emptySlot == -1)
            throw new DbException("called addBTreeLeafEntry on page with no empty slots.");

        // find the last key less than or equal to the key being inserted
        int lessOrEqKey = -1;
        Field key = t.getKey();
        for (int i = 0; i < entries.length; i++) {
            if (isSlotUsed(i, header)) {
                if (entries[i].getKey().compare(Predicate.Op.LESS_THAN_OR_EQ, key))
                    lessOrEqKey = i;
                else
                    break;
            }
        }


        int goodSlot = -1;
        if (emptySlot < lessOrEqKey) {
            for (int i = emptySlot; i < lessOrEqKey; i++) {
                moveEntry(i + 1, i);
            }
            goodSlot = lessOrEqKey;
        } else {
            for (int i = emptySlot; i > lessOrEqKey + 1; i--) {
                moveEntry(i - 1, i);
            }
            goodSlot = lessOrEqKey + 1;
        }

        // insert new record into the correct spot in sorted order
        markSlotUsed(goodSlot, true, header);
        EntryId id = new EntryId(pid, goodSlot);
        t.setEntryId(id);
        entries[goodSlot] = t;
    }

    /**
     * å°†è®°å½•ä»Žä¸€ä¸ªæ§½ç§»åŠ¨åˆ°å¦ä¸€ä¸ªæ§½ï¼Œå¹¶æ›´æ–°ç›¸åº”çš„è¡¨å¤´å’Œ EntryId
     */
    private void moveEntry(int from, int to) {
        if (!isSlotUsed(to, header) && isSlotUsed(from, header)) {
            markSlotUsed(to, true, header);
            EntryId id = new EntryId(pid, to);
            entries[to] = entries[from];
            entries[to].setEntryId(id);
            markSlotUsed(from, false, header);
        }
    }


    class BTreeLeafPageIterator implements Iterator<BTreeLeafEntry> {
        int curBTreeLeafEntry = 0;
        BTreeLeafEntry nextToReturn = null;
        final BTreeLeafPage p = BTreeLeafPage.this;

        BTreeLeafEntry getEntry(int i) throws NoSuchElementException {

            if (i >= entries.length)
                throw new NoSuchElementException();

            try {
                if (!isSlotUsed(i, header)) {
                    return null;
                }
                return entries[i];
            } catch (ArrayIndexOutOfBoundsException e) {
                throw new NoSuchElementException();
            }
        }


        public boolean hasNext() {
            if (nextToReturn != null)
                return true;

            try {
                while (true) {
                    nextToReturn = getEntry(curBTreeLeafEntry++);
                    if (nextToReturn != null)
                        return true;
                }
            } catch (NoSuchElementException e) {
                return false;
            }
        }

        public BTreeLeafEntry next() {
            BTreeLeafEntry next = nextToReturn;

            if (next == null) {
                if (hasNext()) {
                    next = nextToReturn;
                    nextToReturn = null;
                    return next;
                } else
                    throw new NoSuchElementException();
            } else {
                nextToReturn = null;
                return next;
            }
        }

        public void remove() {
            throw new UnsupportedOperationException();
        }
    }



    /**
     * èŽ·å–ä¸šå†…æœ‰æ•ˆ Entry çš„è¿­ä»£å™¨
     */
    public Iterator<BTreeLeafEntry> iterator() {
        return new BTreeLeafPageIterator();
    }

    /**
     * è°ƒç”¨è¿­ä»£å™¨ï¼Œå°†ä»–ä»¬è½¬æ¢ä¸ºæ•°ç»„è¿”å›ž
     *
     * @see #iterator()
     */
    public BTreeLeafEntry[] getEntryAr() {
        List<BTreeLeafEntry> list = new ArrayList<>();
        var iterator = this.iterator();
        while (iterator.hasNext()) {
            list.add(iterator.next());
        }
        return list.toArray(new BTreeLeafEntry[0]);
    }
}

