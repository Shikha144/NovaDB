package novadb.index.btree;

import novadb.common.ByteArray;
import novadb.exception.DbException;
import novadb.execution.Predicate;
import novadb.index.EntryId;
import novadb.storage.BufferPool;
import novadb.storage.Field;
import novadb.storage.PageId;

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
public class BTreeInternalPage extends BTreePage {

    private final byte[] header;
    private final Field[] keys;
    private final int[] children;

    public BTreeInternalPage(ByteArray byteAr, PageId pid) {
        super(byteAr.readByte(), new PageId(pid.getTableName(), byteAr.readInt()), pid);

        int numSlots = getMaxNumEntries() + 1;
        header = new byte[getHeaderSize()];
        keys = new Field[numSlots];
        children = new int[numSlots];

        for (int i = 0; i < header.length; i++) {
            header[i] = byteAr.readByte();
        }

        keys[0] = null;
        for (int i = 1; i < keys.length; i++) {
            ByteArray data = byteAr.readByteArray(type.getLen());
            if (isSlotUsed(i, header)) {
                try {
                    keys[i] = type.parse(data);
                } catch (ParseException e) {
                    throw new RuntimeException(e);
                }
            } else {
                keys[i] = null;
            }
        }

        for (int i = 0; i < children.length; i++) {
            int pn = byteAr.readInt();
            if (isSlotUsed(i, header)) {
                children[i] = pn;
            }
        }
    }


    @Override
    public ByteArray serialized() {
        ByteArray byteAr = ByteArray.allocate(BufferPool.getPageSize());
        byteAr.writeByte(super.category).writeInt(super.parent.getPageNumber());
        for (byte b : header) {
            byteAr.writeByte(b);
        }
        for (int i = 1; i < keys.length; i++) {
            var key = keys[i];
            if (key != null) {
                byteAr.writeByteArray(key.serialized());
            } else {
                // padding
                byteAr.writeByteArray(ByteArray.allocate(type.getLen()));
            }
        }
        for (int child : children) {
            byteAr.writeInt(child);
        }
        return byteAr;
    }

    /**
     * æ­¤æ–¹æ³•è¿”å›žä¸€é¡µä¸­èƒ½å­˜å‚¨çš„æœ€å¤§çš„é”®æ•°ï¼Œå¦‚æžœæ­¤æ–¹æ³•è¿”å›ž mï¼Œé‚£ä¹ˆé¡µåº”è¯¥æœ‰ m + 1 ä¸ªæŒ‡é’ˆï¼Œä»¥åŠ m + 1 ä¸ªæ§½ä½ï¼Œç¬¬ 0 ä¸ªæ§½ä½åªä¼šå­˜å‚¨æŒ‡é’ˆè€Œä¸ä¼šå­˜å‚¨ key
     */
    @Override
    public int getMaxNumEntries() {
        int keySize = super.type.getLen();
        // è½¬æ¢æˆ bitï¼Œä¸€ä¸ª entry å¯ä»¥æ”¾ä¸€ä¸ª key å’Œä¸€ä¸ªæŒ‡é’ˆï¼Œç„¶åŽåŠ ä¸Šæ§½ä½æœ¬èº« 1bit
        int bitsPerEntryIncludingHeader = keySize * 8 + 4 * 8 + 1;
        // ä¸€ä¸ªçˆ¶æŒ‡é’ˆ 32bitï¼Œä¸€ä¸ªé¢å¤–çš„å­æŒ‡é’ˆ 32bitï¼Œä¸€ä¸ªç±»åˆ«å­—èŠ‚ 8bitï¼Œä¸€ä¸ªé¢å¤–çš„æ§½ä½ 1bit
        int extraBits = 2 * 4 * 8 + 8 + 1;
        // æ€»ç©ºé—´å‡åŽ»é¢å¤–ç©ºé—´ / entry å¤§å°
        return (BufferPool.getPageSize() * 8 - extraBits) / bitsPerEntryIncludingHeader;
    }


    /**
     * è®¡ç®— B+ å†…éƒ¨é¡µé¡µçœ‰ä¸­çš„å­—èŠ‚æ•°ï¼Œæ¯ä¸ªæ¡ç›®å ç”¨ entrySize å­—èŠ‚
     *
     * @return æ ‡å¤´ä¸­çš„å­—èŠ‚æ•°
     */
    private int getHeaderSize() {
        // å®žé™…éœ€è¦ getMaxNumEntries() + 1 ä¸ªæ§½ä½
        int slotsPerPage = getMaxNumEntries() + 1, hb = (slotsPerPage / 8);
        if (hb * 8 < slotsPerPage) {
            hb++;
        }
        return hb;
    }

    /**
     * è¿”å›žé¡µé¢çš„ç©ºæ§½ä½ï¼Œä»Ž 1 å¼€å§‹
     */
    @Override
    public List<Integer> getEmptySlots() {
        List<Integer> ans = new ArrayList<>();
        for (int i = 1; i < keys.length; i++) {
            if (!isSlotUsed(i, header)) {
                ans.add(i);
            }
        }
        return ans;
    }

    /**
     * ä»Žé¡µé¢ä¸­åˆ é™¤æŒ‡å®šæ¡ç›®ï¼ˆé”®+1ä¸ªå­æŒ‡é’ˆï¼‰ã€‚ recordId ç”¨äºŽæŸ¥æ‰¾æŒ‡å®šæ¡ç›®ï¼Œå› æ­¤ä¸èƒ½ä¸ºç©ºã€‚åˆ é™¤åŽï¼Œæ¡ç›®çš„ recordId åº”è®¾ç½®ä¸º nullï¼Œä»¥åæ˜ å®ƒä¸å†å­˜å‚¨åœ¨ä»»ä½•é¡µé¢ä¸Šã€‚
     *
     * @param e                è¦åˆ é™¤çš„æ¡ç›®
     * @param deleteRightChild - å¦‚æžœä¸ºçœŸï¼Œåˆ™åˆ é™¤å³å­©å­ã€‚å¦åˆ™åˆ é™¤å·¦å­©å­
     * @throws DbException å¦‚æžœæ­¤æ¡ç›®ä¸åœ¨æ­¤é¡µé¢ä¸Šï¼Œæˆ–è€…æ¡ç›®æ§½å·²ç»ä¸ºç©ºã€‚
     */
    public void deleteEntry(BTreeInternalEntry e, boolean deleteRightChild) throws DbException {
        EntryId eid = e.getEntryId();
        if (eid == null)
            throw new DbException("tried to delete entry with null rid");
        if ((eid.getPid().getPageNumber() != pid.getPageNumber()) || (!eid.getPid().getTableName().equals(pid.getTableName())))
            throw new DbException("tried to delete entry on invalid page or table");
        if (!isSlotUsed(eid.getEntryNumber(), header))
            throw new DbException("tried to delete null entry.");
        if (deleteRightChild) {
            markSlotUsed(eid.getEntryNumber(), false, header);
        } else {
            // é¡µé¢çš„å·¦è¾¹æŒ‡é’ˆå¯èƒ½å·²ç»è¢«åˆ é™¤äº†
            for (int i = eid.getEntryNumber() - 1; i >= 0; i--) {
                if (isSlotUsed(i, header)) {
                    children[i] = children[eid.getEntryNumber()];
                    markSlotUsed(eid.getEntryNumber(), false, header);
                    break;
                }
            }
        }
        e.setEntryId(null);
    }


    /**
     * åœ¨è®°å½• ID æŒ‡å®šçš„ä½ç½®æ›´æ–°æ¡ç›®çš„é”®å’Œ/æˆ–å­æŒ‡é’ˆã€‚
     *
     * @param e - å…·æœ‰æ›´æ–°çš„é”®å’Œ/æˆ–å­æŒ‡é’ˆçš„æ¡ç›®
     * @throws DbException å¦‚æžœè¿™ä¸ªæ¡ç›®ä¸åœ¨è¿™ä¸ªé¡µé¢ä¸Šï¼Œæ¡ç›®æ§½å·²ç»æ˜¯ç©ºçš„ï¼Œæˆ–è€…æ›´æ–°è¿™ä¸ªé”®ä¼šä½¿é¡µé¢ä¸Šçš„æ¡ç›®ä¹±åº
     */
    public void updateEntry(BTreeInternalEntry e) throws DbException {
        var eid = e.getEntryId();
        if (eid == null)
            throw new DbException("tried to update entry with null rid");
        if ((eid.getPid().getPageNumber() != pid.getPageNumber()) || (!eid.getPid().getTableName().equals(pid.getTableName())))
            throw new DbException("tried to update entry on invalid page or table");
        if (!isSlotUsed(eid.getEntryNumber(), header))
            throw new DbException("tried to update null entry.");

        for (int i = eid.getEntryNumber() + 1; i < keys.length; i++) {
            if (isSlotUsed(i, header)) {
                if (keys[i].compare(Predicate.Op.LESS_THAN, e.getKey())) {
                    throw new DbException("attempt to update entry with invalid key " + e.getKey() +
                            " HINT: updated key must be less than or equal to keys on the right");
                }
                break;
            }
        }
        for (int i = eid.getEntryNumber() - 1; i >= 0; i--) {
            if (isSlotUsed(i, header)) {
                if (i > 0 && keys[i].compare(Predicate.Op.GREATER_THAN, e.getKey())) {
                    throw new DbException("attempt to update entry with invalid key " + e.getKey() +
                            " HINT: updated key must be greater than or equal to keys on the left");
                }
                children[i] = e.getLeftChild().getPageNumber();
                break;
            }
        }
        children[eid.getEntryNumber()] = e.getRightChild().getPageNumber();
        keys[eid.getEntryNumber()] = e.getKey();
    }


    /**
     * å°†æŒ‡å®šæ¡ç›®æ·»åŠ åˆ°é¡µé¢ï¼›æ¡ç›®çš„ recordId åº”è¯¥æ›´æ–°ä»¥åæ˜ å®ƒçŽ°åœ¨å­˜å‚¨åœ¨è¿™ä¸ªé¡µé¢ä¸Šã€‚
     *
     * @param e è¦æ·»åŠ çš„æ¡ç›®ã€‚
     * @throws DbException å¦‚æžœé¡µé¢å·²æ»¡ï¼ˆæ²¡æœ‰ç©ºæ§½ï¼‰æˆ–å…³é”®å­—æ®µç±»åž‹ã€è¡¨ ID æˆ–å­é¡µé¢ç±»åˆ«ä¸åŒ¹é…ï¼Œæˆ–è€…æ¡ç›®æ— æ•ˆ
     */
    public void insertEntry(BTreeInternalEntry e) throws DbException {
        if (!e.getKey().getType().equals(type))
            throw new DbException("key field type mismatch, in insertEntry");

        if (!e.getLeftChild().getTableName().equals(pid.getTableName()) || !e.getRightChild().getTableName().equals(pid.getTableName()))
            throw new DbException("table id mismatch in insertEntry");

        // if this is the first entry, add it and return
        if (getEmptySlots().size() == getMaxNumEntries()) {
            children[0] = e.getLeftChild().getPageNumber();
            children[1] = e.getRightChild().getPageNumber();
            keys[1] = e.getKey();
            markSlotUsed(0, true, header);
            markSlotUsed(1, true, header);
            e.setEntryId(new EntryId(pid, 1));
            return;
        }

        // find the first empty slot, starting from 1
        int emptySlot = -1;
        for (int i = 1; i < keys.length; i++) {
            if (!isSlotUsed(i, header)) {
                emptySlot = i;
                break;
            }
        }

        if (emptySlot == -1)
            throw new DbException("called insertEntry on page with no empty slots.");

        // find the child pointer matching the left or right child in this entry
        int lessOrEqKey = -1;
        for (int i = 0; i < keys.length; i++) {
            if (isSlotUsed(i, header)) {
                if (children[i] == e.getLeftChild().getPageNumber() || children[i] == e.getRightChild().getPageNumber()) {
                    if (i > 0 && keys[i].compare(Predicate.Op.GREATER_THAN, e.getKey())) {
                        throw new DbException("attempt to insert invalid entry with left child " +
                                e.getLeftChild().getPageNumber() + ", right child " +
                                e.getRightChild().getPageNumber() + " and key " + e.getKey() +
                                " HINT: one of these children must match an existing child on the page" +
                                " and this key must be correctly ordered in between that child's" +
                                " left and right keys");
                    }
                    lessOrEqKey = i;
                    if (children[i] == e.getRightChild().getPageNumber()) {
                        children[i] = e.getLeftChild().getPageNumber();
                    }
                } else if (lessOrEqKey != -1) {
                    // éªŒè¯ä¸‹ä¸€ä¸ªé”®æ˜¯å¦å¤§äºŽæˆ–ç­‰äºŽæˆ‘ä»¬æ­£åœ¨æ’å…¥çš„é”®
                    if (keys[i].compare(Predicate.Op.LESS_THAN, e.getKey())) {
                        throw new DbException("attempt to insert invalid entry with left child " +
                                e.getLeftChild().getPageNumber() + ", right child " +
                                e.getRightChild().getPageNumber() + " and key " + e.getKey() +
                                " HINT: one of these children must match an existing child on the page" +
                                " and this key must be correctly ordered in between that child's" +
                                " left and right keys");
                    }
                    break;
                }
            }
        }

        if (lessOrEqKey == -1) {
            throw new DbException("attempt to insert invalid entry with left child " +
                    e.getLeftChild().getPageNumber() + ", right child " +
                    e.getRightChild().getPageNumber() + " and key " + e.getKey() +
                    " HINT: one of these children must match an existing child on the page" +
                    " and this key must be correctly ordered in between that child's" +
                    " left and right keys");
        }

        // å‘åŽæˆ–å‘å‰ç§»åŠ¨æ¡ç›®ä»¥å¡«å……ç©ºæ§½å¹¶ä¸ºæ–°æ¡ç›®è…¾å‡ºç©ºé—´ï¼ŒåŒæ—¶ä¿æŒæ¡ç›®æŒ‰æŽ’åºé¡ºåº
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

        // insert new entry into the correct spot in sorted order
        markSlotUsed(goodSlot, true, header);
        keys[goodSlot] = e.getKey();
        children[goodSlot] = e.getRightChild().getPageNumber();
        e.setEntryId(new EntryId(pid, goodSlot));
    }

    /**
     * å°†æ¡ç›®ä»Žä¸€ä¸ªæ’æ§½ç§»åŠ¨åˆ°å¦ä¸€ä¸ªæ’æ§½ï¼Œå¹¶æ›´æ–°ç›¸åº”çš„æ ‡å¤´
     */
    private void moveEntry(int from, int to) {
        if (!isSlotUsed(to, header) && isSlotUsed(from, header)) {
            markSlotUsed(to, true, header);
            keys[to] = keys[from];
            children[to] = children[from];
            markSlotUsed(from, false, header);
        }
    }



    /**
     * ä»Žé¡µé¢ä¸­åˆ é™¤æŒ‡å®šæ¡ç›®ï¼ˆé”®+å³å­æŒ‡é’ˆï¼‰ã€‚ recordId ç”¨äºŽæŸ¥æ‰¾æŒ‡å®šæ¡ç›®ï¼Œå› æ­¤ä¸èƒ½ä¸ºç©ºã€‚åˆ é™¤åŽï¼Œæ¡ç›®çš„ recordId åº”è®¾ç½®ä¸º nullï¼Œä»¥åæ˜ å®ƒä¸å†å­˜å‚¨åœ¨ä»»ä½•é¡µé¢ä¸Šã€‚
     *
     * @param e è¦åˆ é™¤çš„æ¡ç›®
     * @throws DbException å¦‚æžœæ­¤æ¡ç›®ä¸åœ¨æ­¤é¡µé¢ä¸Šï¼Œæˆ–è€…æ¡ç›®æ§½å·²ç»ä¸ºç©ºã€‚
     */
    public void deleteKeyAndRightChild(BTreeInternalEntry e) throws DbException {
        deleteEntry(e, true);
    }

    /**
     * ä»Žé¡µé¢ä¸­åˆ é™¤æŒ‡å®šæ¡ç›®ï¼ˆé”®+å·¦å­æŒ‡é’ˆï¼‰ã€‚ recordId ç”¨äºŽæŸ¥æ‰¾æŒ‡å®šæ¡ç›®ï¼Œå› æ­¤ä¸èƒ½ä¸ºç©ºã€‚åˆ é™¤åŽï¼Œæ¡ç›®çš„ recordId åº”è®¾ç½®ä¸º nullï¼Œä»¥åæ˜ å®ƒä¸å†å­˜å‚¨åœ¨ä»»ä½•é¡µé¢ä¸Šã€‚
     *
     * @param e è¦åˆ é™¤çš„æ¡ç›®
     * @throws DbException å¦‚æžœæ­¤æ¡ç›®ä¸åœ¨æ­¤é¡µé¢ä¸Šï¼Œæˆ–è€…æ¡ç›®æ§½å·²ç»ä¸ºç©ºã€‚
     */
    public void deleteKeyAndLeftChild(BTreeInternalEntry e) throws DbException {
        deleteEntry(e, false);
    }


    /**
     * è¿­ä»£å™¨ï¼Œç”¨ä»¥è¿­ä»£é¡µå†… Entry
     */
    private class BTreeInternalPageIterator implements Iterator<BTreeInternalEntry> {
        int curEntry = 1;
        PageId prevChildId = null;
        BTreeInternalEntry nextToReturn = null;

        protected PageId getChildId(int i) throws NoSuchElementException {
            if (i < 0 || i >= children.length)
                throw new NoSuchElementException();

            try {
                if (!isSlotUsed(i, header)) {
                    return null;
                }
                return new PageId(pid.getTableName(), children[i]);
            } catch (ArrayIndexOutOfBoundsException e) {
                throw new NoSuchElementException();
            }
        }

        protected Field getKey(int i) throws NoSuchElementException {
            if (i <= 0 || i >= keys.length)
                throw new NoSuchElementException();

            try {
                if (!isSlotUsed(i, header)) {
                    return null;
                }
                return keys[i];

            } catch (ArrayIndexOutOfBoundsException e) {
                throw new NoSuchElementException();
            }
        }

        public boolean hasNext() {
            if (nextToReturn != null)
                return true;

            try {
                if (prevChildId == null) {
                    prevChildId = getChildId(0);
                    if (prevChildId == null) {
                        return false;
                    }
                }
                while (true) {
                    int entry = curEntry++;
                    Field key = getKey(entry);
                    PageId childId = getChildId(entry);
                    if (key != null && childId != null) {
                        nextToReturn = new BTreeInternalEntry(key, prevChildId, childId);
                        nextToReturn.setEntryId(new EntryId(pid, entry));
                        prevChildId = childId;
                        return true;
                    }
                }
            } catch (NoSuchElementException e) {
                return false;
            }
        }

        public BTreeInternalEntry next() {
            BTreeInternalEntry next = nextToReturn;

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
    public Iterator<BTreeInternalEntry> iterator() {
        return new BTreeInternalPageIterator();
    }

    /**
     * è°ƒç”¨è¿­ä»£å™¨ï¼Œå°†ä»–ä»¬è½¬æ¢ä¸ºæ•°ç»„è¿”å›ž
     *
     * @see #iterator()
     */
    public BTreeInternalEntry[] getEntryAr() {
        List<BTreeInternalEntry> list = new ArrayList<>();
        var iterator = this.iterator();
        while (iterator.hasNext()) {
            list.add(iterator.next());
        }
        return list.toArray(new BTreeInternalEntry[0]);
    }
}
