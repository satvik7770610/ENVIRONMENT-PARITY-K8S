package com.capstone.parity.api;

import com.capstone.parity.domain.ScanResult;
import com.capstone.parity.persistence.AppUser;
import com.capstone.parity.persistence.ParityScanEntity;
import com.capstone.parity.persistence.ParityScanRepository;
import com.capstone.parity.service.ScanService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@RestController @RequestMapping("/api/scans")
public class ScanController {
    private final ScanService service;
    private final ParityScanRepository repository;
    private final ObjectMapper mapper;

    public ScanController(ScanService service, ParityScanRepository repository, ObjectMapper mapper) {
        this.service = service;
        this.repository = repository;
        this.mapper = mapper;
    }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ScanResult scan(@Valid @RequestBody ScanRequest request, Authentication authentication) {
        return service.scan(request, user(authentication));
    }

    @GetMapping
    public List<Map<String, Object>> listScans(Authentication authentication) {
        return repository.findAllByUser_IdOrderByCreatedAtDesc(user(authentication).getId()).stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("scanId", e.getId());
            m.put("applicationName", e.getApplicationName());
            m.put("sourceEnvironment", e.getSourceEnvironment());
            m.put("targetEnvironment", e.getTargetEnvironment());
            m.put("riskScore", e.getRiskScore());
            m.put("riskLevel", e.getRiskLevel());
            m.put("createdAt", e.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
    }

    @GetMapping("/{id}")
    public Map<String, Object> getScan(@PathVariable Long id, Authentication authentication) {
        ParityScanEntity e = repository.findByIdAndUser_Id(id, user(authentication).getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Scan not found"));
        try {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("scanId", e.getId());
            m.put("applicationName", e.getApplicationName());
            m.put("sourceEnvironment", e.getSourceEnvironment());
            m.put("targetEnvironment", e.getTargetEnvironment());
            m.put("riskScore", e.getRiskScore());
            m.put("riskLevel", e.getRiskLevel());
            m.put("parityAchieved", e.getRiskScore() == 0);
            m.put("findings", mapper.readValue(e.getFindingsJson(), new TypeReference<List<Map<String, Object>>>() {}));
            m.put("expected", mapper.readValue(e.getExpectedJson(), new TypeReference<Map<String, String>>() {}));
            m.put("actual", mapper.readValue(e.getActualJson(), new TypeReference<Map<String, String>>() {}));
            m.put("createdAt", e.getCreatedAt());
            return m;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to deserialize scan data");
        }
    }

    private AppUser user(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AppUser user) return user;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in.");
    }
}
