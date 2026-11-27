package com.capstone.parity.api;

import com.capstone.parity.ai.OllamaClient;
import com.capstone.parity.persistence.AppUser;
import com.capstone.parity.persistence.ParityScanEntity;
import com.capstone.parity.persistence.ParityScanRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController @RequestMapping("/api/scans")
public class RepairController {
    private final ParityScanRepository repository;
    private final ObjectMapper mapper;
    private final OllamaClient ollama;

    public RepairController(ParityScanRepository repository, ObjectMapper mapper, OllamaClient ollama) {
        this.repository = repository;
        this.mapper = mapper;
        this.ollama = ollama;
    }

    @PostMapping("/{scanId}/repair-proposal")
    public Map<String, Object> propose(@PathVariable Long scanId, Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AppUser user)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in.");
        }
        ParityScanEntity scan = repository.findByIdAndUser_Id(scanId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Scan not found"));
        try {
            List<Map<String, Object>> findings = mapper.readValue(scan.getFindingsJson(),
                    new TypeReference<List<Map<String, Object>>>() {});
            String proposal = ollama.generateRepairProposal(scan.getApplicationName(), scan.getSourceEnvironment(),
                    scan.getTargetEnvironment(), findings);
            return Map.of("scanId", scanId, "status", "PROPOSAL_ONLY", "proposal", proposal,
                    "warning", "AI output is untrusted. Review and validate it; no files were changed.");
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Repair proposal failed.");
        }
    }
}
