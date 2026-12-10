package novadb.common;

import novadb.log.CheckPoint;
import novadb.log.LogBuffer;
import novadb.log.Recovery;
import novadb.replication.RaftLogManager;
import novadb.storage.BufferPool;
import novadb.storage.PageId;
import novadb.transaction.LockTable;
import novadb.transaction.ReadView;
import novadb.transaction.TransactionManager;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * @Author happysnaker
 * @Date 2022/11/17
 * @Email happysnaker@foxmail.com
 */
public class Database {
    /**
     * ä¼ è¾“æ—¶ä½¿ç”¨çš„é­”æ•°
     */
    public static final short PHANTOM_NUMBER = 250;

    /**
     * æ•°æ®åº“çš„ç‰ˆæœ¬
     */
    public static final byte VERSION = 0x1b;

    /**
     * æŒ‡ç¤ºæ•°æ®åº“æ˜¯å¦å¼€å¯
     */
    public static boolean open = false;

    /**
     * æ˜¯å¦å¼€å¯ä¸»ä»Žå¤åˆ¶
     */
    public static boolean enableReplication = false;

    public static int ISOLATION_LEVEL = ReadView.READ_REPEAT;

    private static AtomicReference<Database> _instance;

    public static String REPOSITORY_DIR;

    public final Catalog catalog;

    public final BufferPool bufferPool;

    public final LogBuffer logBuffer;

    public final TransactionManager transactionManager;

    public final CheckPoint checkPoint;

    public final LockTable lockTable;

    public RaftLogManager raftLogManager;

    public static volatile ScheduledExecutorService service = null;

    /**
     * è¿è¡Œæ•°æ®åº“å®žä¾‹
     */
    public static void run() {
        try {
            open = true;
            if (REPOSITORY_DIR == null) {
                REPOSITORY_DIR = "repo";
            }
            _instance = new AtomicReference<>(new Database());

            getCatalog().loadCatalog();

            if (!recoveryTest)
                Recovery.recovery();

//            æ¼”ç¤ºæ²¡æœ‰æ¿€çƒˆæ£€æŸ¥ç‚¹åˆ·ç›˜æ—¶æ¢å¤ä¾‹ç¨‹çš„æ­£ç¡®æ€§ï¼Œéœ€è¦æ³¨é‡ŠæŽ‰æ­¤è¡Œä»£ç 
            Runtime.getRuntime().addShutdownHook(new Thread(Database::shutDown));
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }


    public static File getDbFile(String fileName) {
        if (!new File(REPOSITORY_DIR).exists()) {
            boolean b = new File(REPOSITORY_DIR).mkdir();
        }
        return new File(REPOSITORY_DIR + "/" + fileName);
    }

    private Database() throws Exception {
        lockTable = new LockTable();

        File catalogFile = getDbFile("catalog");
        if (!catalogFile.exists()) {
            boolean b = catalogFile.createNewFile();
        }
        catalog = new Catalog(new DbFile(catalogFile));

        File transactionManagerFile = getDbFile("db.tx");
        if (!transactionManagerFile.exists()) {
            boolean b = transactionManagerFile.createNewFile();
        }

        transactionManager = new TransactionManager(new DbFile(transactionManagerFile));
        bufferPool = new BufferPool(BufferPool.DEFAULT_PAGES);

        File logBufferFile = getDbFile("db.redo.log");
        if (!logBufferFile.exists()) {
            boolean b = logBufferFile.createNewFile();
        }
        logBuffer = new LogBuffer(new DbFile(logBufferFile));
        checkPoint = new CheckPoint();


        if (enableReplication) {
            File binLogFile = getDbFile("db.bin.log");
            if (!binLogFile.exists()) {
                boolean b = binLogFile.createNewFile();
            }
            raftLogManager = new RaftLogManager(new DbFile(binLogFile));
        }

        if (service == null) {
            service = Executors.newScheduledThreadPool(2);
            service.scheduleAtFixedRate(new Runnable() {
                @Override
                public void run() {
                    if (Database.open) {
                        Debug.log("åŽå°çº¿ç¨‹è¿è¡Œï¼Œæ‰§è¡Œæ¨¡ç³Šæ£€æŸ¥ç‚¹");
                        Database.getCheckPoint().fuzzleCheckPoint();
                    }
                }
            }, CheckPoint.RATE, CheckPoint.RATE, TimeUnit.SECONDS);
        }
    }

    /**
     * è¿”å›žé™æ€æ•°æ®åº“å®žä¾‹çš„ raftLogManager
     */
    public static RaftLogManager getRaftLogManager() {
        return _instance.get().raftLogManager;
    }

    /**
     * è¿”å›žé™æ€æ•°æ®åº“å®žä¾‹çš„ lockTable
     */
    public static LockTable getLockTable() {
        return _instance.get().lockTable;
    }

    /**
     * è¿”å›žé™æ€æ•°æ®åº“å®žä¾‹çš„ TransactionManager
     */
    public static TransactionManager getTransactionManager() {
        return _instance.get().transactionManager;
    }

    /**
     * è¿”å›žé™æ€æ•°æ®åº“å®žä¾‹çš„æ£€æŸ¥ç‚¹å®žä¾‹
     */
    public static CheckPoint getCheckPoint() {
        return _instance.get().checkPoint;
    }

    /**
     * è¿”å›žé™æ€æ•°æ®åº“å®žä¾‹çš„æ—¥å¿—ç®¡ç†
     */
    public static LogBuffer getLogBuffer() {
        return _instance.get().logBuffer;
    }


    /**
     * è¿”å›žé™æ€æ•°æ®åº“å®žä¾‹çš„ç¼“å†²æ± 
     */
    public static BufferPool getBufferPool() {
        return _instance.get().bufferPool;
    }

    /**
     * è¿”å›žé™æ€æ•°æ®åº“å®žä¾‹çš„ç›®å½•
     */
    public static Catalog getCatalog() {
        return _instance.get().catalog;
    }

    /**
     * ç”¨äºŽæµ‹è¯•çš„æ–¹æ³•â€”â€”åˆ›å»ºç¼“å†²æ± çš„æ–°å®žä¾‹å¹¶è¿”å›žå®ƒ
     */
    public static BufferPool resetBufferPool(int pages) {
        java.lang.reflect.Field bufferPoolF = null;
        try {
            bufferPoolF = Database.class.getDeclaredField("bufferPool");
            bufferPoolF.setAccessible(true);
            bufferPoolF.set(_instance.get(), new BufferPool(pages));
        } catch (NoSuchFieldException | IllegalAccessException | IllegalArgumentException | SecurityException e) {
            e.printStackTrace();
        }
        return _instance.get().bufferPool;
    }

    /**
     * é‡ç½®æ•°æ®åº“ï¼Œä»…ç”¨äºŽå•å…ƒæµ‹è¯•ã€‚
     */
    public static void reset() throws Exception {
        shutDown();
        run();
    }

    public static void shutDown() {
        if (!recoveryTest)
            getCheckPoint().sharkCheckPoint();
        open = false;
        getCatalog().close();
    }

    public static boolean recoveryTest = false;
}

