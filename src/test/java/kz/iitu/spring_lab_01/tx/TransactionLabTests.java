package kz.iitu.spring_lab_01.tx;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.TransactionDefinition;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class TransactionLabTests {

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransferAuditRepository auditRepository;

    @Autowired
    private IsolationDemoService isolationDemoService;

    @Autowired
    private OptimisticLockDemoService optimisticLockDemoService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long aliceId;
    private Long bobId;

    @BeforeEach
    void resetData() {
        auditRepository.deleteAll();
        jdbcTemplate.update("UPDATE accounts SET owner_name = 'Alice', balance = 1000.00, status = 'ACTIVE', version = 0 WHERE id = 1");
        jdbcTemplate.update("UPDATE accounts SET owner_name = 'Bob', balance = 500.00, status = 'ACTIVE', version = 0 WHERE id = 2");
        accountRepository.flush();
        aliceId = transferService.requireByOwner("Alice").getId();
        bobId = transferService.requireByOwner("Bob").getId();
    }

    @Test
    void successfulTransferMovesMoneyAtomically() {
        transferService.transfer(aliceId, bobId, new BigDecimal("100.00"));

        assertThat(balance("Alice")).isEqualByComparingTo("900.00");
        assertThat(balance("Bob")).isEqualByComparingTo("600.00");
    }

    @Test
    void insufficientFundsRollsBackBothAccounts() {
        assertThatThrownBy(() -> transferService.transfer(aliceId, bobId, new BigDecimal("5000.00")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient funds");

        assertThat(balance("Alice")).isEqualByComparingTo("1000.00");
        assertThat(balance("Bob")).isEqualByComparingTo("500.00");
    }

    @Test
    void uncheckedExceptionAfterDebitRollsBack() {
        assertThatThrownBy(() -> transferService.transferThenFailUnchecked(aliceId, bobId, new BigDecimal("100.00")))
                .isInstanceOf(IllegalStateException.class);

        assertThat(balance("Alice")).isEqualByComparingTo("1000.00");
        assertThat(balance("Bob")).isEqualByComparingTo("500.00");
    }

    @Test
    void checkedExceptionDoesNotRollbackByDefault() {
        assertThatThrownBy(() -> transferService.transferThenFailChecked(aliceId, bobId, new BigDecimal("100.00")))
                .isInstanceOf(CheckedTransferException.class);

        assertThat(balance("Alice")).isEqualByComparingTo("900.00");
        assertThat(balance("Bob")).isEqualByComparingTo("600.00");
    }

    @Test
    void checkedExceptionRollsBackWhenRollbackForIsSet() {
        assertThatThrownBy(() -> transferService.transferThenFailCheckedWithRollback(aliceId, bobId, new BigDecimal("100.00")))
                .isInstanceOf(CheckedTransferException.class);

        assertThat(balance("Alice")).isEqualByComparingTo("1000.00");
        assertThat(balance("Bob")).isEqualByComparingTo("500.00");
    }

    @Test
    void requiredAuditIsRolledBackWithOuterTransaction() {
        assertThatThrownBy(() -> transferService.transferWithRequiredAuditThenFail(aliceId, bobId, new BigDecimal("10.00")))
                .isInstanceOf(IllegalStateException.class);

        assertThat(balance("Alice")).isEqualByComparingTo("1000.00");
        assertThat(auditRepository.findAll()).isEmpty();
    }

    @Test
    void requiresNewAuditSurvivesOuterRollback() {
        assertThatThrownBy(() -> transferService.transferWithRequiresNewAuditThenFail(aliceId, bobId, new BigDecimal("10.00")))
                .isInstanceOf(IllegalStateException.class);

        assertThat(balance("Alice")).isEqualByComparingTo("1000.00");
        assertThat(auditRepository.findAll())
                .extracting(TransferAudit::getMessage)
                .anyMatch(message -> message.startsWith("[REQUIRES_NEW]"));
    }

    @Test
    void readCommittedCanSeeCommittedUpdateOnSecondRead() throws InterruptedException {
        IsolationDemoService.IsolationObservation observation = isolationDemoService.observeNonRepeatableRead(
                TransactionDefinition.ISOLATION_READ_COMMITTED,
                aliceId,
                new BigDecimal("25.00"));

        assertThat(observation.isolation()).isEqualTo("READ_COMMITTED");
        assertThat(observation.sawChangedValue()).isTrue();
        assertThat(observation.secondRead()).isEqualByComparingTo(observation.firstRead().add(new BigDecimal("25.00")));
    }

    @Test
    void repeatableReadObservationIsRecordedForH2() throws InterruptedException {
        IsolationDemoService.IsolationObservation observation = isolationDemoService.observeNonRepeatableRead(
                TransactionDefinition.ISOLATION_REPEATABLE_READ,
                aliceId,
                new BigDecimal("25.00"));

        assertThat(observation.isolation()).isEqualTo("REPEATABLE_READ");
        assertThat(observation.firstRead()).isNotNull();
        assertThat(observation.secondRead()).isNotNull();
    }

    @Test
    void staleUpdateCausesOptimisticLockFailure() {
        assertThatThrownBy(() -> optimisticLockDemoService.conflictOnStaleUpdate(aliceId))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        assertThat(balance("Alice")).isEqualByComparingTo("1010.00");
        assertThat(transferService.requireByOwner("Alice").getVersion()).isGreaterThanOrEqualTo(1L);
    }

    @Test
    void flywayAppliedAllVersionedMigrations() {
        List<Map<String, Object>> history = jdbcTemplate.queryForList(
                "SELECT \"version\", \"description\", \"success\" FROM \"flyway_schema_history\" ORDER BY \"installed_rank\"");

        assertThat(history)
                .extracting(row -> String.valueOf(row.get("VERSION")))
                .contains("1", "2", "3", "4");
        assertThat(history).allMatch(row -> Boolean.TRUE.equals(row.get("SUCCESS")));
    }

    private BigDecimal balance(String owner) {
        return transferService.requireByOwner(owner).getBalance();
    }
}
