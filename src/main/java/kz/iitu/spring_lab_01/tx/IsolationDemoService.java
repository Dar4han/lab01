package kz.iitu.spring_lab_01.tx;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class IsolationDemoService {

    private final AccountRepository repository;
    private final PlatformTransactionManager transactionManager;
    private final EntityManager entityManager;

    public IsolationDemoService(AccountRepository repository,
                                PlatformTransactionManager transactionManager,
                                EntityManager entityManager) {
        this.repository = repository;
        this.transactionManager = transactionManager;
        this.entityManager = entityManager;
    }

    public IsolationObservation observeNonRepeatableRead(int isolationLevel, Long accountId, BigDecimal delta)
            throws InterruptedException {
        CountDownLatch firstReadDone = new CountDownLatch(1);
        CountDownLatch writerDone = new CountDownLatch(1);
        AtomicReference<BigDecimal> firstRead = new AtomicReference<>();
        AtomicReference<BigDecimal> secondRead = new AtomicReference<>();
        AtomicReference<Throwable> readerError = new AtomicReference<>();

        Thread reader = new Thread(() -> {
            TransactionTemplate template = new TransactionTemplate(transactionManager);
            template.setIsolationLevel(isolationLevel);
            template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            template.executeWithoutResult(status -> {
                Account account = repository.findById(accountId).orElseThrow();
                firstRead.set(account.getBalance());
                firstReadDone.countDown();
                try {
                    if (!writerDone.await(8, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Writer did not finish in time");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
                entityManager.flush();
                entityManager.clear();
                Account reloaded = repository.findById(accountId).orElseThrow();
                secondRead.set(reloaded.getBalance());
            });
        });
        reader.setUncaughtExceptionHandler((t, e) -> readerError.set(e));
        reader.start();

        if (!firstReadDone.await(8, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Reader did not complete the first read");
        }

        TransactionTemplate writer = new TransactionTemplate(transactionManager);
        writer.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        writer.executeWithoutResult(status -> {
            Account account = repository.findById(accountId).orElseThrow();
            account.credit(delta);
            repository.saveAndFlush(account);
        });
        writerDone.countDown();
        reader.join(10_000);

        if (readerError.get() != null) {
            throw new IllegalStateException("Reader transaction failed", readerError.get());
        }

        return new IsolationObservation(
                isolationName(isolationLevel),
                firstRead.get(),
                secondRead.get(),
                firstRead.get() != null && secondRead.get() != null && firstRead.get().compareTo(secondRead.get()) != 0
        );
    }

    private static String isolationName(int isolationLevel) {
        return switch (isolationLevel) {
            case TransactionDefinition.ISOLATION_READ_COMMITTED -> "READ_COMMITTED";
            case TransactionDefinition.ISOLATION_REPEATABLE_READ -> "REPEATABLE_READ";
            case TransactionDefinition.ISOLATION_SERIALIZABLE -> "SERIALIZABLE";
            default -> "DEFAULT";
        };
    }

    public record IsolationObservation(
            String isolation,
            BigDecimal firstRead,
            BigDecimal secondRead,
            boolean sawChangedValue
    ) {
    }
}
