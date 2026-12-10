package novadb.index.hash;

import novadb.common.ByteArray;
import novadb.common.Catalog;
import novadb.common.Database;
import novadb.index.EntryId;
import novadb.index.btree.BTreeLeafEntry;
import novadb.storage.*;


import java.text.ParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;


/**
 * å“ˆå¸Œé¡µ
 *
 * @Author happysnaker
 * @Date 2023/1/4
 * @Email happysnaker@foxmail.com
 */
public class HashPage extends AbstractPage {

    /**
     * å­˜å‚¨æ§½ä½ï¼Œè¡¨ç¤º tuple æ˜¯å¦å­˜åœ¨ï¼Œç”±äºŽä¸€å­—èŠ‚æœ‰å…«ä½ï¼Œå› æ­¤æœ€åŽä¸€å­—èŠ‚å¯èƒ½ä¼šæœ‰äº›ä½æ•°æœªä½¿ç”¨
     */
    byte[] header;
    /**
     * å­˜å‚¨é¡µä¸­çš„æ¡ç›®
     */
    HashEntry[] entries;

    Type type;

    public HashPage(ByteArray byteAr, PageId pid) {
        super.pid = pid;
        this.type = Catalog.getFieldTypeFromIndexTableName(pid.getTableName());


        header = new byte[getHeaderSize()];
        for (int i = 0; i < header.length; i++)
            header[i] = byteAr.readByte();

        entries = new HashEntry[getMaxNumEntries()];
        try {
            // åˆ†é…å¹¶è¯»å–è¯¥é¡µçš„å®žé™…è®°å½•
            for (int i = 0; i < entries.length; i++) {
                entries[i] = readNextEntry(byteAr, i);
                if (entries[i] != null) {
                    entries[i].setEntryId(new EntryId(pid, i));
                }
            }
        } catch (NoSuchElementException | ParseException e) {
            e.printStackTrace();
        }
    }

    private HashEntry readNextEntry(ByteArray data, int i) throws ParseException {
        ByteArray byteAr = data.readByteArray(type.getLen() + 4 + 4);
        if (isSlotUsed(i, header)) {
            return HashEntry.parse(byteAr, type, Catalog.getTableNameFromIndexTableName(pid.getTableName()));
        }
        return null;
    }

    @Override
    public ByteArray serialized() {
        ByteArray byteAr = ByteArray.allocate(BufferPool.getPageSize());
        for (byte b : header) {
            byteAr.writeByte(b);
        }
        for (var entry : entries) {
            byteAr.writeByteArray(entry == null ? ByteArray.allocate(type.getLen() + 8) : entry.serialized());
        }
        return byteAr;
    }

    private int getHeaderSize() {
        return (int) Math.ceil(getMaxNumEntries() / 8f);
    }

    @Override
    public int getMaxNumEntries() {
        int pageSize = BufferPool.getPageSize();
        int entrySize = type.getLen() + 4 + 4;
        return (int) Math.floor((pageSize * 8f) / (entrySize * 8f + 1));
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
     * è¯»å–ä¸€ä¸ª entry
     *
     * @param i æ§½ä½
     * @return
     */
    public HashEntry readEntry(int i) {
        if (!isSlotUsed(i, header)) {
            return null;
        }
        return entries[i];
    }

    /**
     * å¦‚æžœä¸å­˜åœ¨åˆ™æ·»åŠ ï¼Œæ­¤æ–¹æ³•æ˜¯åŽŸå­çš„
     *
     * @param i     å¾…æ”¾ç½®çš„ä¸‹æ ‡
     * @param entry å¾…æ”¾ç½®çš„æ¡ç›®ï¼Œå¦‚æžœæ”¾ç½®æˆåŠŸï¼Œæ¡ç›®çš„ ID å°†ä¼šè¢«è‡ªåŠ¨è®¾ç½®
     * @return è¿”å›žçœŸåˆ™æ”¾ç½®æˆåŠŸ
     */
    public synchronized boolean putIfAbsent(int i, HashEntry entry) {
        if (!isSlotUsed(i, header)) {
            this.entries[i] = entry;
            markSlotUsed(i, true, header);
            entry.setEntryId(new EntryId(pid, i));
            return true;
        }
        return false;
    }

    /**
     * æ¸…ç©ºæ‰€æœ‰çš„ä½¿ç”¨æœªï¼Œä¾›æ‰©å®¹ä½¿ç”¨
     */
    public synchronized void clear() {
        for (int i = 0; i < header.length; i++) {
            markSlotUsed(i, false, header);
        }
    }


    public Iterator<HashEntry> iterator() {
        List<HashEntry> list = new ArrayList<>();
        for (int i = 0; i < entries.length; i++) {
            if (isSlotUsed(i, header)) {
                list.add(entries[i]);
            }
        }
        return list.iterator();
    }
}

