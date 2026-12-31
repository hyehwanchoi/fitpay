package com.payments.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 같은 일을 n번 동시에 실행하고, 실패한 것들의 예외를 모아 준다. */
public final class Concurrent {

    public static List<Throwable> run(int n, ThrowingTask task) throws InterruptedException {
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(n)) {
            for (int i = 0; i < n; i++) {
                int index = i;
                pool.submit(
                        () -> {
                            try {
                                start.await();
                                task.run(index);
                            } catch (Throwable e) {
                                failures.add(e);
                            }
                        });
            }
            start.countDown();
        }
        return failures;
    }

    public interface ThrowingTask {
        void run(int index) throws Exception;
    }

    private Concurrent() {}
}
