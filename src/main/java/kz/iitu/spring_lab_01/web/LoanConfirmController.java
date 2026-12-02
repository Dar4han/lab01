package kz.iitu.spring_lab_01.web;

import kz.iitu.spring_lab_01.loan.LoanNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/loans")
public class LoanConfirmController {

    private static final Logger log = LoggerFactory.getLogger(LoanConfirmController.class);

    private final LoanNotificationService notifications;

    public LoanConfirmController(LoanNotificationService notifications) {
        this.notifications = notifications;
    }

    @PostMapping("/{id}/confirm")
    public Map<String, Object> confirm(@PathVariable long id) {
        String thread = Thread.currentThread().getName();
        log.info("confirm requested for {} on {}", id, thread);
        notifications.loanConfirmed(id);
        return Map.of("accepted", true, "thread", thread);
    }

    @PostMapping("/{id}/confirm-direct")
    public Map<String, Object> confirmDirect(@PathVariable long id) {
        String thread = Thread.currentThread().getName();
        long started = System.nanoTime();
        notifications.confirmWithoutProxy(id);
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;
        return Map.of("accepted", true, "thread", thread, "elapsedMs", elapsedMs);
    }
}
