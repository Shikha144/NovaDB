package novadb.transaction;

import novadb.TestBase;
import novadb.TestUtil;
import novadb.common.Database;
import novadb.exception.DbException;
import novadb.exception.DeadLockException;
import novadb.storage.PageId;
import novadb.storage.RecordId;
import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.fail;

/**
 * @Author happysnaker
 * @Date 2022/12/3
 * @Email happysnaker@foxmail.com
 */
public class LockTableTest extends TestBase {
    LockTable lt = new LockTable();

    private void runThreadAndLock(TransactionId tid, RecordId recordId, boolean shouldAcquire) {
        TestUtil.TestRunnable task = new TestUtil.TestRunnable() {
            @Override
            public void run() throws Exception {
                lt.lock(tid, recordId);
                setDone(true);
            }
        };
        try {
            TestUtil.runManyThread(List.of(task), 1000 * 5);
            if (!shouldAcquire) {
                fail();
            }
        } catch (IllegalStateException e) {
            if (shouldAcquire) {
                fail();
            }
        }
    }


    /**
     * äº‹åŠ¡ 1 èŽ·å– xï¼Œäº‹åŠ¡ 2 èŽ·å– xï¼Œäº‹åŠ¡ 2 åº”è¯¥å µå¡ž
     */
    @Test
    public void testLockSame() {
        TransactionId tid1 = new TransactionId(0);
        TransactionId tid2 = new TransactionId(1);
        RecordId r1 = new RecordId(new PageId("t", 1), 1);

        lt.lock(tid1, r1);
        runThreadAndLock(tid2, r1, false);
    }


    /**
     * äº‹åŠ¡ 1 èŽ·å– xï¼Œäº‹åŠ¡ 2 èŽ·å– xï¼Œäº‹åŠ¡ 2 åº”è¯¥å µå¡žï¼Œç„¶åŽäº‹åŠ¡ 1 é‡Šæ”¾é”ï¼Œäº‹åŠ¡ 2 åº”è¯¥æˆåŠŸèŽ·å–é”
     */
    @Test
    public void testLockSameAndRelease() {
        TransactionId tid1 = new TransactionId(0);
        TransactionId tid2 = new TransactionId(1);
        RecordId r1 = new RecordId(new PageId("t", 1), 1);

        lt.lock(tid1, r1);
        runThreadAndLock(tid2, r1, false);

        lt.releaseAll(tid1);
        runThreadAndLock(tid2, r1, true);
    }


    /**
     * äº‹åŠ¡ 1 èŽ·å– xï¼Œäº‹åŠ¡ 2 èŽ·å– yï¼Œäº‹åŠ¡ 3 èŽ·å– zï¼Œç„¶åŽäº‹åŠ¡ 1 èŽ·å– yï¼Œäº‹åŠ¡ 2 èŽ·å– zï¼Œäº‹åŠ¡ 3 èŽ·å– xï¼Œè¿™åº”è¯¥æ­»é”
     */
    @Test
    public void testDeadLock() throws InterruptedException {
        TransactionId tid1 = new TransactionId(0);
        TransactionId tid2 = new TransactionId(1);
        TransactionId tid3 = new TransactionId(2);
        RecordId r1 = new RecordId(new PageId("t", 1), 1);
        RecordId r2 = new RecordId(new PageId("t", 1), 2);
        RecordId r3 = new RecordId(new PageId("t", 1), 3);

        lt.lock(tid1, r1);
        lt.lock(tid2, r2);
        lt.lock(tid3, r3);

        // tid1 lock r2
        new Thread(() -> lt.lock(tid1, r2)).start();
        // ensure tid1 lock r2
        Thread.sleep(1000);

        // tid2 lock r3
        new Thread(() -> lt.lock(tid2, r3)).start();
        // ensure tid2 lock r3
        Thread.sleep(1000);

        try {
            lt.lock(tid3, r1);
            fail();
        } catch (DeadLockException ignore) {
            // should dead lock
        }
    }


    /**
     * å¤šçº¿ç¨‹æŒ‰é¡ºåºèŽ·å–åŒä¸€æŠŠæŠŠé”ï¼Œä¸é‡Šæ”¾ï¼Œæœ€å¤šåªæœ‰ä¸€ä¸ªçº¿ç¨‹èƒ½èŽ·å–é”
     */
    @Test
    public void testLockSameByManyThread() {
        RecordId r = new RecordId(new PageId("t", 1), 1);
        int n = 10240;
        AtomicInteger sum = new AtomicInteger(0);
        List<TestUtil.TestRunnable> tasks = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            tasks.add(new TestUtil.TestRunnable() {
                @Override
                public void run() throws Exception {
                    TransactionId tid = Database.getTransactionManager().begin();

                    lt.lock(tid, r);
                    sum.incrementAndGet();
                    setDone(true);
                }
            });
        }

        try {
            TestUtil.runManyThread(tasks, 1000 * 10);
            fail();
        } catch (IllegalStateException e) {
            Assert.assertEquals(1, sum.get());
        }
    }

    /**
     * å¤šçº¿ç¨‹æŒ‰é¡ºåºèŽ·å– 3 æŠŠé”ï¼Œç„¶åŽé‡Šæ”¾ï¼Œä¸åº”è¯¥æ­»é”ï¼Œæ¯ä¸ªçº¿ç¨‹åº”è¯¥éƒ½èƒ½èŽ·å–åˆ°é”
     */
    @Test
    public void testOrderedLockByManyThread() {
        RecordId r1 = new RecordId(new PageId("t", 1), 1);
        RecordId r2 = new RecordId(new PageId("t", 1), 2);
        RecordId r3 = new RecordId(new PageId("t", 1), 3);
        int n = 10240;
        // ä¸å®‰å…¨çš„é›†åˆ
        Set<TransactionId> s1 = new HashSet<>();
        Set<TransactionId> s2 = new HashSet<>();
        Set<TransactionId> s3 = new HashSet<>();
        List<TestUtil.TestRunnable> tasks = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            tasks.add(new TestUtil.TestRunnable() {
                @Override
                public void run() throws Exception {
                    TransactionId tid = Database.getTransactionManager().begin();

                    lt.lock(tid, r1);
                    s1.add(tid); // ç”±äºŽèŽ·å–äº†é”ï¼Œåº”è¯¥èƒ½å®‰å…¨æ“ä½œä¸å®‰å…¨çš„é›†åˆå¯¹è±¡
                    lt.lock(tid, r2);
                    s2.add(tid);
                    lt.lock(tid, r3);
                    s3.add(tid);

                    lt.releaseAll(tid);
                    setDone(true);
                }
            });
        }

        TestUtil.runManyThread(tasks, 1000 * 60);
        Assert.assertEquals(s1.size(), n);
        Assert.assertEquals(s2.size(), n);
        Assert.assertEquals(s3.size(), n);
    }
}

