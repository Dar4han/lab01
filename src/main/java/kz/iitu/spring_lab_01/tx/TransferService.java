package kz.iitu.spring_lab_01.tx;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TransferService {

    private final AccountRepository repository;
    private final AuditService auditService;

    public TransferService(AccountRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    public List<Account> findAll() {
        return repository.findAll();
    }

    public Account requireByOwner(String ownerName) {
        return repository.findByOwnerName(ownerName)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + ownerName));
    }

    @Transactional
    public void transfer(Long fromId, Long toId, BigDecimal amount) {
        Account from = repository.findById(fromId).orElseThrow();
        Account to = repository.findById(toId).orElseThrow();

        from.debit(amount);
        to.credit(amount);
        repository.save(from);
        repository.save(to);
    }

    @Transactional
    public void transferThenFailUnchecked(Long fromId, Long toId, BigDecimal amount) {
        Account from = repository.findById(fromId).orElseThrow();
        Account to = repository.findById(toId).orElseThrow();
        from.debit(amount);
        repository.save(from);
        throw new IllegalStateException("Simulated failure after debit");
    }

    @Transactional
    public void transferThenFailChecked(Long fromId, Long toId, BigDecimal amount) throws CheckedTransferException {
        Account from = repository.findById(fromId).orElseThrow();
        Account to = repository.findById(toId).orElseThrow();
        from.debit(amount);
        to.credit(amount);
        repository.save(from);
        repository.save(to);
        throw new CheckedTransferException("Checked exception after both updates");
    }

    @Transactional(rollbackFor = Exception.class)
    public void transferThenFailCheckedWithRollback(Long fromId, Long toId, BigDecimal amount)
            throws CheckedTransferException {
        Account from = repository.findById(fromId).orElseThrow();
        Account to = repository.findById(toId).orElseThrow();
        from.debit(amount);
        to.credit(amount);
        repository.save(from);
        repository.save(to);
        throw new CheckedTransferException("Checked exception with rollbackFor");
    }

    @Transactional
    public void transferWithRequiredAuditThenFail(Long fromId, Long toId, BigDecimal amount) {
        transfer(fromId, toId, amount);
        auditService.writeRequired("transfer " + fromId + " -> " + toId + " amount=" + amount);
        throw new IllegalStateException("Outer transaction failed after REQUIRED audit");
    }

    @Transactional
    public void transferWithRequiresNewAuditThenFail(Long fromId, Long toId, BigDecimal amount) {
        transfer(fromId, toId, amount);
        auditService.writeRequiresNew("transfer " + fromId + " -> " + toId + " amount=" + amount);
        throw new IllegalStateException("Outer transaction failed after REQUIRES_NEW audit");
    }

    @Transactional
    public void rename(Long accountId, String newName) {
        Account account = repository.findById(accountId).orElseThrow();
        account.setOwnerName(newName);
        repository.save(account);
    }
}
