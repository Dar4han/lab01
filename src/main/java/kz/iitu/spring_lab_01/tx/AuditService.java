package kz.iitu.spring_lab_01.tx;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final TransferAuditRepository auditRepository;

    public AuditService(TransferAuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void writeRequired(String message) {
        auditRepository.save(new TransferAudit("[REQUIRED] " + message));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void writeRequiresNew(String message) {
        auditRepository.save(new TransferAudit("[REQUIRES_NEW] " + message));
    }
}
