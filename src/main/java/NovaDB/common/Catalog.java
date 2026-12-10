package novadb.common;

import novadb.exception.DbException;
import novadb.exception.DuplicateValueException;
import novadb.exception.ParseException;
import novadb.index.btree.BTreeIndex;
import novadb.index.btree.BTreePageManager;
import novadb.index.Index;
import novadb.index.IndexType;
import novadb.index.hash.HashIndex;
import novadb.index.hash.HashPageManager;
import novadb.log.UndoLogId;
import novadb.log.UndoLogPageManager;
import novadb.storage.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ç›®å½•ï¼Œä¿å­˜è¡¨åˆ°æ¨¡å¼ã€é¡µé¢ç®¡ç†ç±»çš„æ˜ å°„
 *
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
public class Catalog {
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    private static class IndexKey {
        String tableName;
        int fieldIndex;
        IndexType type;
    }

    /**
     * ç›®å½•é¡¹
     */
    final Map<String, Pair<TableDesc, PageManager>> catalogMap = new ConcurrentHashMap<>();
    /**
     * ç´¢å¼•æ˜ å°„ï¼Œä¸€ä¸ªå­—æ®µä¸Šçš„ç´¢å¼•æ˜¯ä¸€ä¸ªå•ä¾‹ç±»
     */
    final Map<IndexKey, Index> indexMap = new ConcurrentHashMap<>();
    /**
     * ç›®å½•æ–‡ä»¶
     */
    final DbFile dbFile;


    public Catalog(DbFile file) throws FileNotFoundException {
        assert file.getFile().exists();
        this.dbFile = file;
    }


    /**
     * èŽ·å–æ‰€æœ‰çš„çœŸå®žè¡¨å
     * @return
     */
    public List<String> getAllReallyTableName() {
        List<String> ans = new ArrayList<>();
        for (Map.Entry<String, Pair<TableDesc, PageManager>> it : catalogMap.entrySet()) {
            if (it.getValue().getVal() instanceof HeapPageManager) {
                ans.add(it.getKey());
            }
        }
        return ans;
    }

    /**
     * å°†è¡¨æ¨¡å¼ä¸Ž pm æ·»åŠ åˆ°æ˜ å°„ä¸­
     */
    public void addTable(TableDesc table, PageManager pm) {
        catalogMap.put(table.getTableName(), new Pair<>(table, pm));
    }


    /**
     * èŽ·å– TableDesc
     *
     * @param tableName è¡¨å
     * @return TableDesc
     * @throws java.util.NoSuchElementException å¦‚æžœä¸å­˜åœ¨
     */
    public TableDesc getTableDesc(String tableName) throws NoSuchElementException {
        if (!catalogMap.containsKey(tableName)) {
            throw new NoSuchElementException();
        }
        return catalogMap.get(tableName).getKey();
    }


    /**
     * èŽ·å– PageManager
     *
     * @param tableName è¡¨å
     * @return PageManager
     * @throws java.util.NoSuchElementException å¦‚æžœä¸å­˜åœ¨
     */
    public PageManager getPageManager(String tableName) throws NoSuchElementException {
        if (!catalogMap.containsKey(tableName)) {
            throw new NoSuchElementException();
        }
        return catalogMap.get(tableName).getVal();
    }


    /**
     * èŽ·å–å•ä¾‹ Index ç±»
     *
     * @param tableName  å®žé™…çš„è¡¨å
     * @param fieldIndex å­—æ®µä¸‹æ ‡
     * @param type       ç´¢å¼•ç±»åž‹
     * @return Index
     * @throws NoSuchElementException
     */
    public Index getIndex(String tableName, int fieldIndex, IndexType type) throws NoSuchElementException {
        IndexKey key = new IndexKey(tableName, fieldIndex, type);
        if (!indexMap.containsKey(key)) {
            throw new NoSuchElementException();
        }
        return indexMap.get(key);
    }

    /**
     * ä»¥ç‰¹å®šæ¨¡å¼åˆ›å»ºä¸€ä¸ªè¡¨ï¼Œè¿™ä¼šå¯¼è‡´è¡¨æ¨¡å¼å†™å…¥æ–‡ä»¶å¹¶åŠ å…¥å†…å­˜
     *
     * @param table è¡¨æ¨¡å¼
     * @throws IOException             io å¼‚å¸¸
     * @throws DuplicateValueException è¡¨åé‡å¤
     */
    public synchronized void createTable(TableDesc table) throws IOException, DuplicateValueException, DbException {
        assert table.getTableName() != null;
        if (catalogMap.containsKey(table.getTableName())) {
            throw new DuplicateValueException("è¡¨åé‡å¤");
        }
        ByteArray data = table.serialized();
        dbFile.append(data, true);
        try {
            processCatalog(data.readString(data.readInt()));
        } catch (ParseException e) {
            throw new RuntimeException(e);
        }
    }

    public void loadCatalog() {
        ByteArray byteAr = null;
        try {
            byteAr = dbFile.read(0L, (int) dbFile.getLength());
            while (byteAr.hasNextInt()) {
                int len = byteAr.readInt();
                processCatalog(byteAr.readString(len));
            }



            for (Pair<TableDesc, PageManager> it : this.catalogMap.values()) {
                if (it.getVal() instanceof HeapPageManager pm) {
                    pm.loadFreePage();
                }
                if (it.getVal() instanceof UndoLogPageManager pm) {
                    pm.loadFreePage();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }


    /**
     * è§£æžä¸€è¡Œ catalog è®°å½•ï¼Œè¿™å°†åˆå§‹åŒ–å †æ–‡ä»¶ã€æ—¥å¿—æ–‡ä»¶ä»¥åŠç´¢å¼•æ–‡ä»¶
     * @param catalog
     * @throws ParseException
     */
    private void processCatalog(String catalog) throws ParseException {
        // table_name (field_name field_type index_type) (field_name field_type index_type)
        int firstSpaceIndex = catalog.indexOf(' ');
        if (firstSpaceIndex == -1) {
            throw new ParseException("Catalog æ ¼å¼ä¸æ­£ç¡®");
        }
        String tableName = catalog.substring(0, firstSpaceIndex);
        catalog = catalog.substring(firstSpaceIndex + 1);
        int left = -1, right = -1;
        List<String> fieldNameAr = new ArrayList<>();
        List<Type> fieldTypeAr = new ArrayList<>();
        List<Integer> indexTypeAr = new ArrayList<>();
        while ((left = catalog.indexOf('(')) != -1 && (right = catalog.indexOf(')')) != -1) {
            String[] items = catalog.substring(left + 1, right).split("\\s+");
            if (items.length != 3)
                throw new ParseException("Catalog æ ¼å¼ä¸æ­£ç¡®");
            try {
                fieldNameAr.add(items[0]);
                fieldTypeAr.add(Type.valueOf(items[1]));
                indexTypeAr.add(Integer.valueOf(items[2]));
            } catch (Exception e) {
                throw new ParseException(e);
            }
            catalog = catalog.substring(right + 1);
        }
        File heapFile = Database.getDbFile(tableName + ".dat");
        File undoFile = Database.getDbFile(tableName + UndoLogId.UNDO_LOG_TABLE_NAME_SUFFIX + ".log");

        try {
            if (!heapFile.exists()) {
                boolean b = heapFile.createNewFile();
            }
            if (!undoFile.exists()) {
                boolean b = undoFile.createNewFile();
            }
            String[] fieldAr = fieldNameAr.toArray(new String[0]);
            Type[] typeAr = fieldTypeAr.toArray(new Type[0]);
            int[] indexAr = indexTypeAr.stream().mapToInt(a -> a).toArray();
            TableDesc tableDesc = new TableDesc(tableName, fieldAr, typeAr, indexAr);
            HeapPageManager heapPageManager = new HeapPageManager(tableName, new DbFile(heapFile));
            UndoLogPageManager undoLogPageManager = new UndoLogPageManager(
                    tableName + UndoLogId.UNDO_LOG_TABLE_NAME_SUFFIX, new DbFile(undoFile));
            addTable(tableDesc, heapPageManager);
            addTable(new TableDesc(tableName + UndoLogId.UNDO_LOG_TABLE_NAME_SUFFIX, fieldAr, typeAr,
                    indexAr), undoLogPageManager);


            // åˆå§‹åŒ–ç´¢å¼•
            for (int i = 0; i < indexTypeAr.size(); i++) {
                for (IndexType indexType : IndexType.intToIndexSet(indexTypeAr.get(i))) {

                    if (indexType == IndexType.PRIMARY_KEY || indexType == IndexType.BTREE_UNIQUE
                            || indexType == IndexType.HASH_UNIQUE) {
                        continue;
                    }

                    String indexTableName = String.format("%s-%d-%s", tableName, i, indexType.toString());
                    File indexFile = Database.getDbFile(indexTableName + ".index");
                    if (!indexFile.exists()) {
                        boolean b = indexFile.createNewFile();
                    }

                    if (indexType == IndexType.BTREE) {
                        addTable(new TableDesc(indexTableName, fieldAr, typeAr, indexAr),
                                new BTreePageManager(indexTableName, new DbFile(indexFile)));
                        Index index = new BTreeIndex(indexTableName);
                        this.indexMap.put(new IndexKey(getTableNameFromIndexTableName(indexTableName), i, indexType), index);
                    } else if (indexType == IndexType.HASH) {
                        addTable(new TableDesc(indexTableName, fieldAr, typeAr, indexAr),
                                new HashPageManager(indexTableName, new DbFile(indexFile)));
                        Index index = new HashIndex(indexTableName);
                        this.indexMap.put(new IndexKey(getTableNameFromIndexTableName(indexTableName), i, indexType), index);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }


    public void close() {
        this.dbFile.close();
        for (Pair<TableDesc, PageManager> it : catalogMap.values()) {
            it.getVal().close();
        }
    }

    /**
     * æ ¹æ®ç´¢å¼•çš„ tableName èŽ·å–ç´¢å¼•å­—æ®µçš„ä¸‹æ ‡
     *
     * @param tableName ç´¢å¼• tableNameï¼Œå½¢å¼ä¸º tableName-fieldIndex-indexName
     * @return ç´¢å¼•å­—æ®µç±»åž‹
     */
    public static int getFieldIndexFromIndexTableName(String tableName) {
        String[] strings = tableName.split("-");
        assert strings.length >= 3;
        return Integer.parseInt(strings[1]);
    }



    /**
     * æ ¹æ®ç´¢å¼•çš„ tableName èŽ·å–ç´¢å¼•å­—æ®µçš„ç±»åž‹
     *
     * @param tableName ç´¢å¼• tableNameï¼Œå½¢å¼ä¸º tableName-fieldIndex-indexName
     * @return ç´¢å¼•å­—æ®µç±»åž‹
     */
    public static Type getFieldTypeFromIndexTableName(String tableName) {
        String[] strings = tableName.split("-");
        assert strings.length >= 3;
        return Database.getCatalog()
                .getTableDesc(tableName)
                .getFieldType(Integer.parseInt(strings[1]));
    }

    /**
     * æ ¹æ®ç´¢å¼•çš„ tableName èŽ·å–çœŸå®žçš„è¡¨å
     *
     * @param tableName ç´¢å¼• tableNameï¼Œå½¢å¼ä¸º tableName-fieldIndex-indexName
     * @return çœŸå®žçš„è¡¨å
     */
    public static String getTableNameFromIndexTableName(String tableName) {
        String[] strings = tableName.split("-");
        assert strings.length >= 3;
        return strings[0];
    }
}

