package kz.iitu.spring_lab_01.loan;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

@Component
public class OverdueReportJob {

    private static final Logger log = LoggerFactory.getLogger(OverdueReportJob.class);

    private final LoanRepository loans;

    public OverdueReportJob(LoanRepository loans) {
        this.loans = loans;
    }

    @Scheduled(fixedDelay = 30, initialDelay = 0, timeUnit = TimeUnit.SECONDS)
    public void reportOverdueLoans() {
        long n = loans.countByDueDateBeforeAndReturnedFalse(LocalDate.now());
        log.info("{} overdue loans (thread {})", n, Thread.currentThread().getName());
    }
}
