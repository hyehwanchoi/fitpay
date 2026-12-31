package com.payments.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 트랜잭션이 끝난 뒤에 할 일을 예약한다. 다른 서비스에 한 일은 롤백되지 않기 때문에 필요하다. */
public final class AfterTransaction {

    private static final Logger log = LoggerFactory.getLogger(AfterTransaction.class);

    public static void onRollback(Runnable undo) {
        register(TransactionSynchronization.STATUS_ROLLED_BACK, undo);
    }

    public static void onCommit(Runnable work) {
        register(TransactionSynchronization.STATUS_COMMITTED, work);
    }

    private static void register(int wanted, Runnable work) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == wanted) {
                            try {
                                work.run();
                            } catch (RuntimeException e) {
                                log.atError()
                                        .addKeyValue("event.action", "after_transaction.failed")
                                        .setCause(e)
                                        .log("after_transaction.failed");
                            }
                        }
                    }
                });
    }

    private AfterTransaction() {}
}
