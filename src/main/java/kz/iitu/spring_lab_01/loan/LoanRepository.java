package kz.iitu.spring_lab_01.loan;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByDueDateBeforeAndReturnedFalse(LocalDate date);
}
