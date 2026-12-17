package zone.ancap.mechamises.application.xaccount.service;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/** Keep the single active connection stable during a job, without holding a SQLite transaction. */
public final class AccountSession implements AutoCloseable {
    private static final ReentrantReadWriteLock CONNECTION = new ReentrantReadWriteLock(true);
    private final Lock lock;

    private AccountSession(Lock lock) {
        this.lock = lock;
        // A reader may already own the review monitor while another reader waits for it.
        // Do not queue behind a waiting writer in that situation.
        if (lock == CONNECTION.writeLock() || !lock.tryLock()) lock.lock();
    }

    public static AccountSession use() {
        return new AccountSession(CONNECTION.readLock());
    }

    public static AccountSession change() {
        return new AccountSession(CONNECTION.writeLock());
    }

    @Override
    public void close() {
        lock.unlock();
    }
}
