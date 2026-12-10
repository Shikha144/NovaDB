package novadb.replication;

import novadb.common.*;
import novadb.exception.DbException;
import novadb.exception.ParseException;
import novadb.execution.OpIterator;
import novadb.parser.Parser;
import novadb.transaction.TransactionId;
import novadb.transaction.TransactionManager;
import lombok.Getter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Raft é›†ç¾¤ä¸­çš„æ—¥å¿—ç®¡ç†å™¨ï¼Œè¿™æ˜¯ Raft ç®—æ³•ä¸­çš„æ ¸å¿ƒç±»
 *
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
public class RaftLogManager {
    public static int HOLDER = 500;
    /**
     * äº‹åŠ¡äº§ç”Ÿçš„è¯­å¥è¢«å­˜å‚¨åœ¨æ­¤å˜é‡ä¸­
     */
    public final Map<TransactionId, List<String>> sqlMap = new ConcurrentHashMap<>();

    /**
     * å½“å‰æœ€å¤§çš„æ—¥å¿—ä¸‹æ ‡ç´¢å¼•ï¼ˆæ—¥å¿—æ–‡ä»¶ä¸­æœ€åŽä¸€ä¸ªæ—¥å¿—ï¼‰
     */
    @Getter private volatile long maxIndex;

    /**
     * å½“å‰å·²ç»æäº¤çš„æœ€å¤§æ—¥å¿—ç´¢å¼•ï¼Œæäº¤æ€»æ˜¯è¿žç»­çš„
     */
    @Getter private volatile long commitIndex;

    /**
     * ä¸Šä¸€æ¬¡è¢«åº”ç”¨åˆ°çŠ¶æ€æœºçš„æ—¥å¿—ç´¢å¼•ç¼–å·
     */
    @Getter private volatile long lastApplied;

    /**
     * æ—¥å¿—ï¼Œå†…å­˜ä¸­åªä¼šå­˜å‚¨ä¸€å®šé‡çš„æ—¥å¿—ï¼Œå¦‚æžœå†…å­˜ä¸­æ²¡æœ‰æ—¥å¿—ï¼Œè¯´æ˜Žç£ç›˜ä¸Šä¸€å®šä¸å­˜åœ¨æ—¥å¿—
     */
    private final ArrayList<LogEntry> entries = new ArrayList<>();

    /**
     * æ—¥å¿—æ–‡ä»¶
     */
    private DbFile dbFile;

    /**
     * æ·»åŠ ä¸€æ¡äº‹åŠ¡æ‰§è¡Œè¯­å¥
     *
     * @param tid äº‹åŠ¡
     * @param sql sqlï¼Œä¸åŒ…å« begin å’Œ commitï¼Œæ­¤ sql å¿…é¡»è¦è¢«äº‹åŠ¡æˆåŠŸæ‰§è¡Œ
     */
    public void addSql(TransactionId tid, String sql) {
        sqlMap.putIfAbsent(tid, new ArrayList<>());
        sqlMap.get(tid).add(sql);
    }

    /**
     * äº‹åŠ¡æäº¤æ—¶åˆ›å»ºä¸€æ¡æ—¥å¿—
     *
     * @param tid å¾…æäº¤çš„äº‹åŠ¡
     * @return æ—¥å¿—ï¼Œä»…åŒ…å«äº‹åŠ¡ ID å’Œäº‹åŠ¡ SQL
     */
    public LogEntry createLogEntry(TransactionId tid) {
        var log = LogEntry.builder()
                .sqlList(sqlMap.get(tid))
                .term(-1)
                .xid(tid.getXid())
                .build();
        sqlMap.remove(tid);
        return log;
    }

    /**
     * ä»Žç£ç›˜ä¸­è¯»å–ä¸€å®šæ•°é‡çš„æ—¥å¿—
     *
     * @param endOffset æ—¥å¿—è¯»å–æ€»æ˜¯ä»ŽåŽå‘å‰è¯»å–ï¼Œæ­¤å‚æ•°è¡¨ç¤ºå¾…è¯»å–æœ€åŽä¸€ä¸ªæ—¥å¿—çš„ç»“æŸåç§» + 1ï¼Œæ¢å¥è¯è¯´ï¼Œæ˜¯ä¸‹ä¸€ä¸ªæ—¥å¿—çš„å¼€å§‹åç§»
     * @param endIndex  æœ€åŽä¸€ä¸ªæ—¥å¿—çš„æ—¥å¿—ä¸‹æ ‡
     * @param readSize  å¾…è¯»å–çš„æ—¥å¿—æ•°é‡ï¼Œå¦‚æžœå¤§äºŽæ–‡ä»¶ä¸­æ€»æ—¥å¿—æ•°é‡ï¼Œåˆ™ä»¥æ–‡ä»¶ä¸­æ€»æ—¥å¿—æ•°é‡ä¸ºå‡†
     * @return è¿”å›žè¯»å–çš„æ—¥å¿—åˆ—è¡¨ï¼Œåˆ—è¡¨é¡ºåºä¸ºç£ç›˜ä¸­æ—¥å¿—é¡ºåºï¼Œå³ç´¢å¼•å°çš„åœ¨å‰
     */
    private List<LogEntry> readLogEntry(long endOffset, long endIndex, int readSize) throws IOException, ParseException {
        List<LogEntry> ans = new ArrayList<>();
        while (endOffset > 24 && readSize > 0) {
            int length = dbFile.read(endOffset - 4, 4).readInt(); // 2
            long offset = endOffset - 4 - length;
            ByteArray read = dbFile.read(offset, length + 4);
            LogEntry entry = LogEntry.parse(read);

            entry.setIndex(endIndex);
            entry.setFileOffset(offset);
            ans.add(entry);

            endIndex--;
            readSize--;
            endOffset = offset;
        }
        Collections.reverse(ans);
        return ans;
    }

    /**
     * æ‰¾åˆ° {@link #entries} ä¸­æ—¥å¿—ç´¢å¼•ç­‰äºŽå‚æ•°çš„ä¸‹æ ‡
     *
     * @param logIndex æ—¥å¿—ç´¢å¼•
     * @return {@link #entries} çš„ä¸‹æ ‡ï¼Œå¦‚æžœæ²¡æœ‰è¿”å›ž -1
     */
    private int findListIndexByLogIndex(long logIndex) {
        int i = entries.size() - 1;
        while (i >= 0) {
            if (entries.get(i).getIndex() == logIndex) {
                return i;
            }
            --i;
        }
        return i;
    }

    /**
     * å°†æ—¥å¿—åº”ç”¨åˆ°çŠ¶æ€æœºä¸­
     * <ul>
     * <li> å¦‚æžœ Log æœªå­˜åœ¨ xidï¼Œåˆ™å¼€å¯äº‹åŠ¡ï¼Œå°†äº‹åŠ¡ ID å†™å…¥ Log æ–‡ä»¶ä¸­ï¼Œç„¶åŽé‡æ”¾äº‹åŠ¡æ‰§è¡Œã€‚</li>
     * <li> å¦‚æžœ Log å­˜åœ¨ xidï¼Œå¦‚æžœäº‹åŠ¡å¤„äºŽå›žæ»šçŠ¶æ€ï¼Œè¿™ç§æƒ…å†µé‡æ–°å¼€å¯äº‹åŠ¡ï¼Œé‡æ–°å†™å…¥ Log æ–‡ä»¶ï¼Œé‡æ”¾äº‹åŠ¡æ‰§è¡Œå³å¯ã€‚</li>
     * <li> å¦‚æžœ Log å­˜åœ¨ xidï¼Œå¦‚æžœäº‹åŠ¡å¤„äºŽæ´»è·ƒçŠ¶æ€ï¼Œåˆ™æäº¤äº‹åŠ¡ï¼ŒlastApplied è‡ªå¢žã€‚</li>
     * <li> å¦‚æžœ Log å­˜åœ¨ xidï¼Œå¦‚æžœäº‹åŠ¡å¤„äºŽæäº¤çŠ¶æ€ï¼Œè¿™æ˜¯ç”±äºŽäº‹åŠ¡æ‰§è¡Œå®Œæ¯•ï¼ŒlastApplied å¿˜è®°è‡ªå¢žè€Œçªç„¶å®•æœºï¼Œè¿™ç§æƒ…å†µç”±äºŽäº‹åŠ¡å·²ç»æ‰§è¡Œå®Œæ¯•ï¼ŒlastApplied è‡ªå¢žå³å¯ã€‚</li>
     * </ul>
     *
     * @param log å¾…æäº¤çš„æ—¥å¿—
     */
    private void apply(LogEntry log) throws DbException, IOException {
        assert log.getFileOffset() != -1;

        var tid = new TransactionId(log.getXid());
        TransactionManager tm = Database.getTransactionManager();

        if (tid.getXid() != -1 && tm.isActive(tid)) {
            tm.commit(tid, false);
        } else if (tid.getXid() == -1 || tm.isAborted(tid)) {
            TransactionId begin = tm.begin();
            log.setXid(begin.getXid());
            dbFile.write(log.getFileOffset(), new ByteArray(begin.getXid()));

            // æ—¥å¿—çš„ sql åœ¨ä¸»èŠ‚ç‚¹èƒ½å¤Ÿæ­£ç¡®æ‰§è¡Œï¼Œä»ŽèŠ‚ç‚¹ä¹Ÿå¿…é¡»è¦èƒ½å¤Ÿæ­£ç¡®æ‰§è¡Œ
            for (String sql : log.getSqlList()) {
                try {
                    OpIterator parser = Parser.parser(sql, begin);
                    if (parser != null) {
                        parser.open();
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            tm.commit(begin, false);
        }
    }


    /**
     * æŽ¨è¿› {@link #lastApplied} åˆ° {@link #commitIndex}ï¼Œå°†æ—¥å¿—æäº¤
     */
    public synchronized void commit() throws DbException {
        if (lastApplied == commitIndex) {
            return;
        }
        // æäº¤ lastApplied + 1 åˆ° commitIndex ä¹‹é—´çš„æ—¥å¿—
        List<LogEntry> commitList;
        if (findListIndexByLogIndex(lastApplied + 1) == -1) {
            LogEntry first = entries.get(0);
            try {
                commitList = readLogEntry(
                        first.getFileOffset(), first.getIndex() - 1, (int) (first.getIndex() - lastApplied - 1));
                commitList.addAll(entries.stream()
                        .filter(e -> e.getIndex() <= commitIndex)
                        .sorted((e1, e2) -> (int) (e1.getIndex() - e2.getIndex()))
                        .toList());
            } catch (IOException | ParseException e) {
                throw new DbException(e);
            }
        } else {
            commitList = entries.stream()
                    .filter(e -> e.getIndex() > lastApplied && e.getIndex() <= commitIndex)
                    .sorted((e1, e2) -> (int) (e1.getIndex() - e2.getIndex()))
                    .toList();
        }

        for (LogEntry entry : commitList) {
            try {
                apply(entry);
                lastApplied++;
                dbFile.write(16, new ByteArray(lastApplied)); // è¿™é‡Œå¯ä»¥æ”¾åœ¨å¾ªçŽ¯å¤–é¢ç»Ÿä¸€è®¾ç½®...
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        Debug.log("Commit log successfully! Current lastApplied is " + lastApplied);
    }


    /**
     * è¿½åŠ ä¸€æ¡æ—¥å¿—ï¼Œå¹¶å†™å…¥æ–‡ä»¶
     *
     * @param log æ—¥å¿—ï¼Œå‚æ•°ä¼šè®¾ç½®æ—¥å¿—çš„åç§»ä¸Ž ID
     */
    public synchronized void appendLogEntry(LogEntry log) throws IOException {
        maxIndex++;
        log.setIndex(maxIndex);
        log.setFileOffset(dbFile.getLength());

        // æˆ‘ä»¬å‡å®šè¿™ä¸¤ä¸ªå†™ä¸­é—´ä¸ä¼šå®•æœºï¼Œå¦åˆ™å¯èƒ½éœ€è¦åŒå†™æŠ€æœ¯æˆ–é¢„å†™æ—¥å¿—æ¥ä¿éšœ
        dbFile.append(log.serialized(), true);
        dbFile.write(0, new ByteArray(maxIndex), true);

        entries.add(log);
        while (entries.size() > HOLDER) {
            entries.remove(0);
        }

        Debug.log("Append log " + log + " success, current latest id " + getLastLogEntry().getIndex());
    }

    /**
     * è®¾ç½®æäº¤ç´¢å¼•ï¼Œè¿™ä¼šé€‰æ‹©å‚æ•°å’Œå½“å‰æœåŠ¡å™¨æœ€åŽä¸€ä¸ªæ—¥å¿—ç´¢å¼•çš„æœ€å°å€¼
     */
    public synchronized void setCommitIndex(long commitIndex) {
        this.commitIndex = Math.min(commitIndex, entries.get(entries.size() - 1).getIndex());
        try {
            dbFile.write(8, new ByteArray(commitIndex));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    /**
     * èŽ·å–æœ€æ–°çš„æ—¥å¿—
     *
     * @return æœ€æ–°çš„æ—¥å¿—ï¼Œè‹¥æ— åˆ™ä¸º null
     */
    public synchronized LogEntry getLastLogEntry() {
        if (entries.size() == 0) {
            return null;
        }
        return entries.get(entries.size() - 1);
    }

    /**
     * èŽ·å–åŒ¹é…ä¸‹æ ‡ç´¢å¼•çš„æ—¥å¿—
     *
     * @return å¯èƒ½ä¸º nullï¼Œä¾‹å¦‚ä¸å­˜åœ¨ä»»ä½•æ—¥å¿—æˆ–ä¸‹æ ‡å¤§äºŽæœ€æ–°çš„æ—¥å¿—
     */
    public synchronized LogEntry getLogEntry(int index) {
        if (entries.size() == 0 || index > maxIndex || index < 0) {
            return null;
        }
        int i = findListIndexByLogIndex(index);
        if (i != -1) {
            return entries.get(i);
        }

        LogEntry first = entries.get(0);
        try {
            return readLogEntry(
                    first.getFileOffset(), first.getIndex() - 1, (int) (first.getIndex() - index)).get(0);
        } catch (IOException | ParseException e) {
            throw new RuntimeException(e);
        }
    }


    /**
     * å¼ºåˆ¶è¿½åŠ å¹¶è¦†ç›–å·²æœ‰çš„æ—¥å¿—ï¼Œæ­¤æ–¹æ³•ä¼šå¯¼è‡´åŽŸå…ˆçš„æ—¥å¿—ä¸¢å¤±ï¼Œæ­¤æ–¹æ³•è¿˜ä¼šå°è¯•æäº¤æŽ¨è¿› {@link #lastApplied}
     *
     * @param entries           ä»Žç¼–å·å°åˆ°å¤§æŽ’åºçš„æ—¥å¿—åˆ—è¡¨
     * @param nextIndex        åŒ¹é…çš„ä½ç½®ï¼Œå¦‚æžœè¿™ä¸ªä½ç½®å­˜åœ¨æ—¥å¿—ï¼Œåˆ™ä¼šä¸¢å¼ƒåŽé¢(åŒ…æ‹¬è¿™ä¸ªä½ç½®)æ‰€æœ‰çš„æ—¥å¿—
     * @param leaderCommitIndex é¢†å¯¼äººæœ€æ–°çš„æäº¤ç´¢å¼•ï¼Œä½œä¸ºè‡ªèº«æäº¤ç´¢å¼•çš„å‚è€ƒ
     */
    public synchronized void forceAppendEntries(List<LogEntry> entries, int nextIndex, long leaderCommitIndex) throws IOException, DbException {
        // éœ€è¦ä¸¢å¼ƒå·²æœ‰çš„æ—¥å¿—
        if (nextIndex <= maxIndex) {
            // é¢„å…ˆè®°å½•ï¼Œé˜²æ­¢ç­‰ä¼šä¸¢å¼ƒäº†æ‰€æœ‰çš„å†…å­˜æ—¥å¿—å¯¼è‡´æ‰¾ä¸åˆ°æ—¥å¿—
            // getLogEntry æ–¹æ³•å‡å®šå†…å­˜æ—¥å¿—ä¸ºç©ºï¼Œåˆ™ç£ç›˜ä¸­ä¸å­˜åœ¨æ—¥å¿—
            LogEntry entry = getLogEntry(nextIndex);

            // ä¸¢å¼ƒå†…å­˜ä¸­çš„æ—¥å¿—
            int i = findListIndexByLogIndex(nextIndex);
            if (i == -1) {
                this.entries.clear();
            } else {
                for (int j = this.entries.size() - 1; j >= 0; j--) {
                    if (this.entries.get(j).getIndex() >= nextIndex) {
                        this.entries.remove(j);
                    }
                }
            }

            // ä¸¢å¼ƒç£ç›˜ä¸­çš„æ—¥å¿—
            dbFile.setLength(entry.getFileOffset());
        }

        this.maxIndex = nextIndex - 1;

        for (LogEntry entry : entries) {
            appendLogEntry(entry);
        }

        this.commitIndex = Math.min(maxIndex, leaderCommitIndex);
        commit();
    }

    /**
     * èŽ·å–æ—¥å¿—åˆ—è¡¨
     * @param fromIndex èµ·å§‹æ—¥å¿—ç´¢å¼•åŒ…å«åœ¨å†…
     * @param toIndex ç»ˆæ­¢æ—¥å¿—ç´¢å¼•åŒ…å«åœ¨å†…
     * @return æ—¥å¿—åˆ—è¡¨ï¼Œè¿”å›žçš„æ—¥å¿—ä»¥æ·±æ‹·è´å½¢å¼è¿”å›žï¼Œå¹¶ä¸”å…¶ä¸­ xid è¢«è®¾ç½®ä¸º -1
     */
    public synchronized List<LogEntry> getLogEntries(int fromIndex, int toIndex) {
        if (entries.get(0).getIndex() <= fromIndex) {
            return entries.stream()
                    .filter(e -> e.getIndex() >= fromIndex && e.getIndex() <= toIndex)
                    .map(LogEntry::clone)
                    .peek(e -> e.setXid(-1))
                    .sorted((e1, e2) -> (int) (e1.getIndex() - e2.getIndex()))
                    .collect(Collectors.toList());
        }
        List<LogEntry> list = new ArrayList<>();
        for (int i = fromIndex; i <= toIndex; i++) {
            list.add(getLogEntry(i));
        }
        return list;
    }

    public RaftLogManager(DbFile dbFile) throws Exception {
        this.dbFile = dbFile;
        if (dbFile.getLength() == 0) {
            dbFile.write(0, new ByteList()
                    .writeLong(-1)
                    .writeLong(-1)
                    .writeLong(-1));
        }
        ByteArray head = dbFile.read(0, 24);
        this.maxIndex = head.readLong();
        this.commitIndex = head.readLong();
        this.lastApplied = head.readLong();

        entries.addAll(readLogEntry(dbFile.getLength(), maxIndex, HOLDER));
    }
}

