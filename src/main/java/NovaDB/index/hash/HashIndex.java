package novadb.index.hash;

import novadb.common.Catalog;
import novadb.common.Database;
import novadb.common.Permissions;
import novadb.exception.DbException;
import novadb.execution.Predicate;
import novadb.index.EntryId;
import novadb.index.Index;
import novadb.index.IndexType;
import novadb.storage.*;
import novadb.transaction.TransactionId;

import java.io.IOException;
import java.util.*;

/**
 * @Author happysnaker
 * @Date 2023/1/4
 * @Email happysnaker@foxmail.com
 */
public class HashIndex implements Index {

    String tableName;
    HashPageManager pm;
    Type type;
    /**
     * æ­¤å“ˆå¸Œç´¢å¼•æ˜¯å¦ä¸ºå”¯ä¸€ç´¢å¼•
     */
    boolean unique;

    public HashIndex(String indexTableName) {
        this.tableName = indexTableName;
        this.pm = (HashPageManager) Database.getCatalog().getPageManager(tableName);
        this.type = Catalog.getFieldTypeFromIndexTableName(tableName);
        TableDesc td = Database.getCatalog().getTableDesc(Catalog.getTableNameFromIndexTableName(tableName));
        Set<IndexType> set = IndexType.intToIndexSet(
                td.getIndexType(Catalog.getFieldIndexFromIndexTableName(tableName)));
        this.unique = set.contains(IndexType.HASH_UNIQUE);
    }

    /**
     * ç»™å®šä¸€ä¸ªå“ˆå¸Œå€¼ï¼Œæ­¤æ–¹æ³•å°†è¿”å›žä»Žå“ˆå¸Œå€¼æ˜ å°„çš„ä½ç½®å¼€å§‹åˆ°æ­¤æ˜ å°„å€¼å‰ä¸€ä¸ªä½ç½®ç»“æŸçš„æ‰€æœ‰ EntryId çš„è¿­ä»£å™¨
     *
     * @param hash ç»™å®šå“ˆå¸Œå€¼
     * @return è¿­ä»£å™¨
     * @throws IOException
     */
    private Iterator<EntryId> iterator(int hash) throws IOException {
        int m = pm.malloc(0), n = (int) Math.floor((BufferPool.getPageSize() * 8f) / ((type.getLen() + 8) * 8f + 1));
        if (m == 0) {
            return new ArrayList<EntryId>().iterator();
        }
        int x = (hash % (n * m)) / n, y = (hash % (n * m)) % n;
        int i = x, j = y;
        List<EntryId> it = new ArrayList<>();
        do {
            EntryId id = new EntryId(new PageId(tableName, i), j);
            it.add(id);
            j++;
            if (j == n) {
                i = (i + 1) % m;
                j = 0;
            }
        } while (i != x || j != y);
        return it.iterator();
    }

    /**
     * ä¸ºäº†é¿å…æ­»é”ï¼Œå“ˆå¸Œç´¢å¼•æ¯ä¸€æ¬¡åªä¼šé”å®šä¸€ä¸ªé¡µï¼Œæ­¤æ–¹æ³•èƒ½å¤Ÿä¿è¯èŽ·å–æŸä¸ªé¡µé¢æ—¶èƒ½å¤Ÿå®‰å…¨çš„é‡Šæ”¾å…¶ä»–é¡µé¢ä¸Šçš„é”
     *
     * @throws DbException
     */
    private HashPage safelyGetPage(PageId pid, HashPageHolder holder, Permissions perm) throws DbException {
        HashPage page = holder.getHashPage(pid, perm);
        for (Page holderPage : new HashSet<>(holder.getPages())) {
            if (!page.equals(holderPage)) {
                holder.releasePageIfHolder(holderPage, perm);
            }
        }
        return page;
    }

    @Override
    public void insert(TransactionId tid, Field key, RecordId recordId) throws DbException, IOException {
        HashPageHolder holder = new HashPageHolder(tid, tableName);
        holder.init();
        try {
            doInsert(new HashEntry(key, recordId), holder);
        } finally {
            holder.end();
        }
    }

    /**
     * æ’å…¥ä¸€ä¸ª Entryï¼Œå½“å“ˆå¸Œé¡µå·²æ»¡æ—¶å¼€å§‹æ‰©å®¹å¹¶é‡è¯•æ–¹æ³•
     *
     * @param entry  å¾…æ’å…¥çš„ Entry
     * @param holder æœ¬æ¬¡æ“ä½œçš„ holder
     */
    private void doInsert(HashEntry entry, HashPageHolder holder) throws DbException, IOException {
        int hash = entry.getKey().getObject().hashCode();
        Iterator<EntryId> it = null;
        try {
            it = iterator(hash);
            while (it.hasNext()) {
                EntryId next = it.next();
                HashPage page = safelyGetPage(next.getPid(), holder, Permissions.READ_WRITE);

                if (page.putIfAbsent(next.getEntryNumber(), entry)) {
                    page.markDirty(true);
                    return;
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        resize(holder);
        doInsert(entry, holder);
    }

    /**
     * å“ˆå¸Œè¡¨æ‰©å®¹ï¼Œåˆ›å»ºä¸¤å€çš„æ–°é¡µï¼Œå¹¶å°†æ‰€æœ‰çš„ Entry é‡æ–°è®¡ç®—å“ˆå¸Œå€¼æ’å…¥
     * <p>
     * å¦‚æžœå…¶ä»–çº¿ç¨‹æŠ¢å…ˆæ‰©å®¹ï¼Œåˆ™æœ¬æ¬¡æ‰©å®¹å°†é™é»˜è¿”å›ž
     * <p>
     * å¼€å§‹æ‰©å®¹æ—¶ï¼Œæ­¤çº¿ç¨‹æŒæœ‰æ‰©å®¹é”ï¼Œæ“ä½œå°†æ˜¯ç»å¯¹å¹¶å‘å®‰å…¨çš„
     *
     * @param holder
     * @throws IOException
     */
    private void resize(HashPageHolder holder) throws DbException, IOException {
        // é¡µå·²æ»¡ï¼Œæœªæ’å…¥æˆåŠŸï¼Œå¼€å§‹æ‰©å®¹
        int identificationStamp = pm.malloc(0);
        holder.resizeLock();
        try {
            // å¦‚æžœåˆ«çš„çº¿ç¨‹å·²ç»æ‰©å®¹äº†ï¼Œé‚£ä¹ˆè¿™ä¸€æ¬¡å°±å…ˆä¸æ‰©å®¹ï¼Œç›´æŽ¥é‡è¯•
            if (pm.malloc(0) > identificationStamp) {
                return;
            }

            // å¼€å§‹æ‰©å®¹
            pm.malloc(identificationStamp == 0 ? 1 : identificationStamp);

            List<HashEntry> entries = new ArrayList<>();
            Iterator<HashPage> pageIterator = pm.iterator();
            while (pageIterator.hasNext()) {
                HashPage page = pageIterator.next();
                Iterator<HashEntry> entryIterator = page.iterator();
                while (entryIterator.hasNext()) {
                    entries.add(entryIterator.next());
                }
                page.clear();
                page.markDirty(true);
            }

            // é‡æ–°è®¡ç®—å“ˆå¸Œå€¼
            for (HashEntry entry : entries) {
                doInsert(entry, holder);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            holder.resizeUnLock();
        }
    }

    @Override
    public void delete(TransactionId tid, Field key, RecordId recordId) throws DbException {
        throw new RuntimeException("unimplemented method");
    }

    @Override
    public List<RecordId> search(TransactionId tid, Predicate.Op op, Field operand) throws DbException {
        if (op != Predicate.Op.EQUALS) {
            throw new DbException("Hash index only support equals op, but not " + op);
        }
        HashPageHolder holder = new HashPageHolder(tid, tableName);
        holder.init();
        try {
            return doSearch(operand, holder);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            try {
                holder.end();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private List<RecordId> doSearch(Field key, HashPageHolder holder) throws IOException, DbException {
        List<RecordId> ret = new ArrayList<>();
        Iterator<EntryId> iterator = iterator(key.getObject().hashCode());
        while (iterator.hasNext()) {
            EntryId entryId = iterator.next();
            HashPage page = safelyGetPage(entryId.getPid(), holder, Permissions.READ_ONLY);

            HashEntry entry = page.readEntry(entryId.getEntryNumber());
            if (entry == null) {
                return ret;
            }

            if (entry.getKey().compare(Predicate.Op.EQUALS, key)) {
                ret.add(entry.getRecordId());
                if (unique) {
                    return ret;
                }
            }
        }
        return ret;
    }
}

