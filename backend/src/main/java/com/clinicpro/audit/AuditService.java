package com.clinicpro.audit;

import com.clinicpro.domain.AccessLog;
import com.clinicpro.repo.AccessLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AccessLogRepository repository;

    public AuditService(AccessLogRepository repository) {
        this.repository = repository;
    }

    /** REQUIRES_NEW so a failed login still leaves its audit row even if the caller rolls back. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(Long userId, String usernameTried, String action, String target,
                    HttpServletRequest request, boolean success) {
        AccessLog entry = new AccessLog();
        entry.setUserId(userId);
        entry.setUsernameTried(usernameTried);
        entry.setAction(action);
        entry.setTarget(target);
        entry.setIp(request != null ? clientIp(request) : null);
        entry.setSuccess(success);
        repository.save(entry);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
