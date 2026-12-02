package kz.iitu.spring_lab_01.loan;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

@Service
public class LoanNotificationService {

    private static final Logger log = LoggerFactory.getLogger(LoanNotificationService.class);

    @Async
    public CompletableFuture<Void> loanConfirmed(long loanId) {
        log.info("sending confirmation for {} on {}", loanId, Thread.currentThread().getName());
        sleep(Duration.ofSeconds(2));
        return CompletableFuture.completedFuture(null);
    }

    public void confirmWithoutProxy(long loanId) {
        log.info("self-invocation for {} on {}", loanId, Thread.currentThread().getName());
        loanConfirmed(loanId);
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
