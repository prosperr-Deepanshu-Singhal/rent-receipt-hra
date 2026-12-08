package com.rentreceipt.service;

import com.rentreceipt.domain.FunnelEvent;
import com.rentreceipt.domain.UserSession;
import com.rentreceipt.repo.UserSessionRepository;
import com.rentreceipt.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final UserSessionRepository repo;
    private final FunnelService funnel;

    @Transactional
    public UUID create() {
        UserSession s = repo.save(new UserSession());
        funnel.record(s.getId(), FunnelEvent.VISIT);
        return s.getId();
    }

    public void requireExists(UUID sessionId) {
        if (sessionId == null || !repo.existsById(sessionId)) {
            throw ApiException.notFound("Session");
        }
    }
}
