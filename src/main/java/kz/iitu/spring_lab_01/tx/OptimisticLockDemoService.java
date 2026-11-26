package kz.iitu.spring_lab_01.tx;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;

@Service
public class OptimisticLockDemoService {

    private final AccountRepository repository;
    private final PlatformTransactionManager transactionManager;

    public OptimisticLockDemoService(AccountRepository repository, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.transactionManager = transactionManager;
    }

    public void conflictOnStaleUpdate(Long accountId) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        Account firstCopy = template.execute(status -> repository.findById(accountId).orElseThrow());
        Account secondCopy = template.execute(status -> repository.findById(accountId).orElseThrow());

        template.executeWithoutResult(status -> {
            Account managed = repository.findById(accountId).orElseThrow();
            managed.credit(new BigDecimal("10.00"));
            repository.saveAndFlush(managed);
        });

        if (secondCopy == null || firstCopy == null) {
            throw new IllegalStateException("Account copies were not loaded");
        }
        secondCopy.credit(new BigDecimal("5.00"));
        template.executeWithoutResult(status -> repository.saveAndFlush(secondCopy));
    }
}
