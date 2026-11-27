
package com.capstone.parity.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.capstone.parity.ai.OllamaClient;
import com.capstone.parity.api.KubernetesParityRequest;
import com.capstone.parity.api.KubernetesParityResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class KubernetesRepairService {

    private final KubernetesParityService parityService;
    private final OllamaClient ollamaClient;
    private final ObjectMapper objectMapper;

    public KubernetesRepairService(
            KubernetesParityService parityService,
            OllamaClient ollamaClient,
            ObjectMapper objectMapper) {

        this.parityService = parityService;
        this.ollamaClient = ollamaClient;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> generateRepairProposal(
            KubernetesParityRequest request) {

        // Step 1: Perform deterministic Kubernetes parity analysis.
        KubernetesParityResponse analysis =
                parityService.analyze(request);

        // Step 2: Convert findings into structured data for Ollama.
        List<Map<String, Object>> findings =
                objectMapper.convertValue(
                        analysis.findings(),
                        new TypeReference<List<Map<String, Object>>>() {}
                );

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("parityAnalysis", analysis);

        // Step 3: Skip AI generation if no differences exist.
        if (findings.isEmpty()) {

            response.put("repairStatus", "NOT_REQUIRED");

            response.put(
                    "proposal",
                    "No repair is required. The compared Kubernetes configurations are identical."
            );

            response.put(
                    "warning",
                    "No configuration changes were made."
            );

            return response;
        }

        // Step 4: Generate a proposal using the existing Ollama client.
        String proposal = ollamaClient.generateRepairProposal(
                analysis.applicationName(),
                analysis.sourceEnvironment(),
                analysis.targetEnvironment(),
                findings
        );

        // Step 5: Return the proposal without applying changes.
        response.put("repairStatus", "PROPOSAL_ONLY");
        response.put("proposal", proposal);

        response.put(
                "warning",
                "AI output is untrusted. Review and validate all recommendations. "
                + "No Kubernetes YAML files were modified and no deployment was executed."
        );

        return response;
    }
}
