package kz.iitu.spring_lab_01.tx;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferAuditRepository extends JpaRepository<TransferAudit, Long> {
}
