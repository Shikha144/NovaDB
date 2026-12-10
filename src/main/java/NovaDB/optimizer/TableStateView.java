package novadb.optimizer;

import novadb.common.Database;
import novadb.exception.DbException;
import novadb.storage.BufferPool;
import novadb.storage.Record;
import lombok.Data;
import lombok.Getter;
import lombok.NonNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * æ“ä½œ {@link TableState} çš„å”¯ä¸€å…¥å£
 *
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
public class TableStateView {
    /**
     * å…¨å±€å•ä¾‹å®žä¾‹
     */
    private final static TableStateView instance = new TableStateView();
    /**
     * ä¿®æ”¹é˜ˆå€¼ï¼Œè¾¾åˆ°é˜ˆå€¼åŽéœ€è¦é‡å»º TableState
     */
    public static int MODIFY_THRESHOLD = 1000;
    /**
     * è¡¨ä¸­è®°å½•å°äºŽæ­¤å‚æ•°æ—¶ï¼Œæ¯ä¸€æ¬¡èŽ·å–éƒ½åº”è¯¥é‡å»º
     */
    public static int MIN_THRESHOLD = 5;

    private final int ioCostFactorPerPage;

    private final Map<String, TableState> tableStateMap = new ConcurrentHashMap<>();
    private final Map<String, Integer> modifyCountMap = new ConcurrentHashMap<>();

    private TableStateView() {
        this.ioCostFactorPerPage = (BufferPool.getPageSize() / BufferPool.DEFAULT_PAGE_SIZE) * 500;
    }

    /**
     * èŽ·å–æ­¤å•ä¾‹å®žä¾‹
     */
    public static TableStateView getInstance() {
        return instance;
    }

    /**
     * æ ¹æ®è¡¨åï¼ŒèŽ·å– {@link TableState}ï¼Œç”±æ­¤å‡½æ•°è‡ªè¡Œå†³å®šæ˜¯å¦éœ€è¦é‡å»º {@link TableState}
     *
     * @param tableName è¡¨å
     * @return è¡¨çŠ¶æ€
     */
    public TableState getTableState(String tableName) throws DbException {
        TableState state = tableStateMap.get(tableName);
        if (state == null) {
            synchronized (this) {
                if ((state = tableStateMap.get(tableName)) == null) {
                    state = new TableState(tableName, ioCostFactorPerPage);
                    tableStateMap.put(tableName, state);
                }
            }
        } else {
            if (state.getNumRecords() <= MIN_THRESHOLD) {
                synchronized (this) {
                    if (state == tableStateMap.get(tableName)) {
                        tableStateMap.remove(tableName);
                    }
                    return getTableState(tableName);
                }
            }
        }
        return state;
    }

    /**
     * è¿”å›žä¸€äº›è¡¨å¯¹åº”çš„ TableState
     *
     * @param tableNames è¡¨åé›†åˆ
     * @return stateMap, ä½¿ç”¨è€…åº”è¯¥ä»…ä»…åªæ˜¯æŸ¥é˜… TableStateï¼Œè€Œä¸åº”è¯¥ä¿®æ”¹ TableState
     * @throws DbException å¦‚æžœåˆ›å»º TableState å¤±è´¥
     */
    public Map<String, TableState> getTableStateMap(Set<String> tableNames) throws DbException {
        Map<String, TableState> map = new HashMap<>();
        for (String tableName : tableNames) {
            map.put(tableName, getTableState(tableName));
        }
        return map;
    }

    /**
     * ä¸€ä¸ªå¸®åŠ©æ–¹æ³•ï¼Œç»´æŠ¤ TableState è§†å›¾ï¼Œå¹¶åœ¨ä¿®æ”¹æ¬¡æ•°è¾¾åˆ°é˜ˆå€¼åŽé‡å»º TableState
     *
     * @param tableName è¡¨
     * @param record    è®°å½•
     * @param insert    æ˜¯æ’å…¥è¿˜æ˜¯åˆ é™¤
     * @throws DbException
     */
    private void updateTableState(String tableName, Record record, boolean insert) throws DbException {
        TableState state = getTableState(tableName);

        modifyCountMap.put(tableName, modifyCountMap.getOrDefault(tableName, 0) + 1);
        if (modifyCountMap.get(tableName) == MODIFY_THRESHOLD) {
            synchronized (this) {
                if (modifyCountMap.get(tableName) == MODIFY_THRESHOLD) {
                    tableStateMap.remove(tableName);
                    state = getTableState(tableName);
                    assert state != null;
                    modifyCountMap.put(tableName, 0);
                }
            }
        }

        if (insert) {
            state.insertRecord(record);
        } else {
            state.deleteRecord(record);
        }
    }


    /**
     * æ’å…¥ä¸€ä¸ªå…ƒç»„ï¼Œä¿®æ”¹çŠ¶æ€è§†å›¾
     *
     * @param tableName çœŸå®žçš„è¡¨å
     * @param record    å…ƒç»„è®°å½•
     * @throws DbException
     */
    public void insertRecord(@NonNull String tableName, @NonNull Record record) throws DbException {
        if (!record.getTableDesc().getTableName().equals(tableName)) {
            throw new DbException("è®°å½•ä¸å±žäºŽæ­¤è¡¨ " + tableName);
        }
        updateTableState(tableName, record, true);
    }


    /**
     * åˆ é™¤ä¸€ä¸ªå…ƒç»„ï¼Œä¿®æ”¹çŠ¶æ€è§†å›¾
     *
     * @param tableName çœŸå®žçš„è¡¨å
     * @param record    å…ƒç»„è®°å½•
     * @throws DbException
     */
    public void deleteRecord(@NonNull String tableName, @NonNull Record record) throws DbException {
        if (!record.getTableDesc().getTableName().equals(tableName)) {
            throw new DbException("è®°å½•ä¸å±žäºŽæ­¤è¡¨ " + tableName);
        }
        updateTableState(tableName, record, false);
    }


    /**
     * æ›´æ–°ä¸€ä¸ªå…ƒç»„ï¼Œä¿®æ”¹çŠ¶æ€è§†å›¾
     *
     * @param tableName çœŸå®žçš„è¡¨å
     * @param oldRecord æ—§è®°å½•
     * @param newRecord æ–°è®°å½•
     * @throws DbException
     */
    public void updateRecord(@NonNull String tableName, @NonNull Record oldRecord, @NonNull Record newRecord) throws DbException {
        deleteRecord(tableName, oldRecord);
        insertRecord(tableName, newRecord);
    }
}

