package kz.iitu.spring_lab_01.web;

import kz.iitu.spring_lab_01.tx.Account;
import kz.iitu.spring_lab_01.tx.CheckedTransferException;
import kz.iitu.spring_lab_01.tx.IsolationDemoService;
import kz.iitu.spring_lab_01.tx.OptimisticLockDemoService;
import kz.iitu.spring_lab_01.tx.TransferAudit;
import kz.iitu.spring_lab_01.tx.TransferAuditRepository;
import kz.iitu.spring_lab_01.tx.TransferService;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/tx")
public class TxLabController {

    private final TransferService transferService;
    private final TransferAuditRepository auditRepository;
    private final IsolationDemoService isolationDemoService;
    private final OptimisticLockDemoService optimisticLockDemoService;
    private final JdbcTemplate jdbcTemplate;

    public TxLabController(TransferService transferService,
                           TransferAuditRepository auditRepository,
                           IsolationDemoService isolationDemoService,
                           OptimisticLockDemoService optimisticLockDemoService,
                           JdbcTemplate jdbcTemplate) {
        this.transferService = transferService;
        this.auditRepository = auditRepository;
        this.isolationDemoService = isolationDemoService;
        this.optimisticLockDemoService = optimisticLockDemoService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("accounts", transferService.findAll());
        model.addAttribute("audits", auditRepository.findAll());
        return "tx/lab";
    }

    @PostMapping("/transfer")
    public String transfer(@RequestParam Long fromId,
                           @RequestParam Long toId,
                           @RequestParam BigDecimal amount,
                           RedirectAttributes redirect) {
        try {
            transferService.transfer(fromId, toId, amount);
            redirect.addFlashAttribute("message", "Transfer " + amount + " completed.");
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", "Transfer rolled back: " + ex.getMessage());
        }
        return "redirect:/tx";
    }

    @PostMapping("/rollback-demo")
    public String rollbackDemo(@RequestParam Long fromId,
                               @RequestParam Long toId,
                               @RequestParam BigDecimal amount,
                               RedirectAttributes redirect) {
        try {
            transferService.transferThenFailUnchecked(fromId, toId, amount);
            redirect.addFlashAttribute("message", "Unexpected success");
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", "Unchecked exception after debit. Transaction rolled back: " + ex.getMessage());
        }
        return "redirect:/tx";
    }

    @PostMapping("/propagation")
    public String propagation(@RequestParam String mode,
                              @RequestParam Long fromId,
                              @RequestParam Long toId,
                              @RequestParam BigDecimal amount,
                              RedirectAttributes redirect) {
        try {
            if ("REQUIRES_NEW".equals(mode)) {
                transferService.transferWithRequiresNewAuditThenFail(fromId, toId, amount);
            } else {
                transferService.transferWithRequiredAuditThenFail(fromId, toId, amount);
            }
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error",
                    "Outer TX failed (" + mode + "): " + ex.getMessage()
                            + ". Check whether the audit row survived.");
        }
        return "redirect:/tx";
    }

    @PostMapping("/optimistic-lock")
    public String optimisticLock(@RequestParam Long accountId, RedirectAttributes redirect) {
        try {
            optimisticLockDemoService.conflictOnStaleUpdate(accountId);
            redirect.addFlashAttribute("message", "Unexpected: second update succeeded");
        } catch (OptimisticLockingFailureException ex) {
            redirect.addFlashAttribute("error",
                    "Optimistic lock conflict on account " + accountId + ": " + ex.getClass().getSimpleName());
        }
        return "redirect:/tx";
    }

    @GetMapping("/api/accounts")
    @ResponseBody
    public List<Account> accounts() {
        return transferService.findAll();
    }

    @GetMapping("/api/audits")
    @ResponseBody
    public List<TransferAudit> audits() {
        return auditRepository.findAll();
    }

    @GetMapping("/api/isolation")
    @ResponseBody
    public IsolationDemoService.IsolationObservation isolation(
            @RequestParam(defaultValue = "READ_COMMITTED") String level) throws InterruptedException {
        int isolation = "REPEATABLE_READ".equalsIgnoreCase(level)
                ? TransactionDefinition.ISOLATION_REPEATABLE_READ
                : TransactionDefinition.ISOLATION_READ_COMMITTED;
        Long aliceId = transferService.requireByOwner("Alice").getId();
        return isolationDemoService.observeNonRepeatableRead(isolation, aliceId, new BigDecimal("1.00"));
    }

    @GetMapping("/api/flyway")
    @ResponseBody
    public List<Map<String, Object>> flywayHistory() {
        return jdbcTemplate.queryForList(
                "SELECT \"installed_rank\", \"version\", \"description\", \"type\", \"script\", \"success\" FROM \"flyway_schema_history\" ORDER BY \"installed_rank\"");
    }

    @PostMapping("/api/checked")
    @ResponseBody
    public ResponseEntity<Map<String, String>> checked(@RequestParam boolean rollbackFor) {
        Long alice = transferService.requireByOwner("Alice").getId();
        Long bob = transferService.requireByOwner("Bob").getId();
        Map<String, String> body = new LinkedHashMap<>();
        try {
            if (rollbackFor) {
                transferService.transferThenFailCheckedWithRollback(alice, bob, new BigDecimal("1.00"));
            } else {
                transferService.transferThenFailChecked(alice, bob, new BigDecimal("1.00"));
            }
        } catch (CheckedTransferException ex) {
            body.put("exception", ex.getMessage());
            body.put("rollbackFor", String.valueOf(rollbackFor));
            body.put("hint", rollbackFor
                    ? "rollbackFor=Exception.class should undo Alice/Bob changes"
                    : "checked exception does not roll back by default");
            return ResponseEntity.ok(body);
        }
        return ResponseEntity.ok(body);
    }
}
