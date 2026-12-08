package com.rentreceipt.service;

import com.rentreceipt.domain.FunnelEvent;
import com.rentreceipt.repo.FunnelEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FunnelService {

    private final FunnelEventRepository repo;

    public void record(UUID sessionId, String type) {
        repo.save(new FunnelEvent(sessionId, type));
    }

    /** visits -> receipts previewed -> leads -> downloads, counted as distinct sessions. */
    public Map<String, Long> counts() {
        Map<String, Long> out = new LinkedHashMap<>();
        out.put(FunnelEvent.VISIT, 0L);
        out.put(FunnelEvent.RECEIPTS_PREVIEWED, 0L);
        out.put(FunnelEvent.LEAD_CREATED, 0L);
        out.put(FunnelEvent.PDF_DOWNLOADED, 0L);
        for (Object[] row : repo.countSessionsByType()) {
            out.put((String) row[0], ((Number) row[1]).longValue());
        }
        return out;
    }
}
