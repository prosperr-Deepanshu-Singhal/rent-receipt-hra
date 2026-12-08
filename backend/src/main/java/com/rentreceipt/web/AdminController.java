package com.rentreceipt.web;

import com.rentreceipt.domain.TaxRuleConfig;
import com.rentreceipt.service.AdminLeadService;
import com.rentreceipt.service.FunnelService;
import com.rentreceipt.service.RuleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Map;

/** Internal leads page. Requires the admin login (see SecurityConfig). */
@RestController
@RequestMapping("/admin/api")
@RequiredArgsConstructor
public class AdminController {

    private final AdminLeadService leads;
    private final FunnelService funnel;
    private final RuleService rules;

    @GetMapping("/me")
    public Map<String, String> me(Principal principal) {
        return Map.of("username", principal.getName());
    }

    @GetMapping("/leads")
    public List<Dtos.AdminLead> leads(@RequestParam(required = false) Integer minScore,
                                      @RequestParam(required = false) String type) {
        return leads.list(minScore, type);
    }

    @GetMapping("/leads/export.csv")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Integer minScore,
                                         @RequestParam(required = false) String type) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("leads.csv").build().toString())
                .body(leads.csv(minScore, type).getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/funnel")
    public Map<String, Long> funnel() {
        return funnel.counts();
    }

    @GetMapping("/rules")
    public List<TaxRuleConfig> rules() {
        return rules.allRules();
    }
}
