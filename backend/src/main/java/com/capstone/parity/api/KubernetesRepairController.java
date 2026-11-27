
package com.capstone.parity.api;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.capstone.parity.service.KubernetesRepairService;

@RestController
@RequestMapping("/api/kubernetes")
public class KubernetesRepairController {

    private final KubernetesRepairService repairService;

    public KubernetesRepairController(
            KubernetesRepairService repairService) {
        this.repairService = repairService;
    }

    @PostMapping("/repair-proposal")
    public Map<String, Object> generateProposal(
            @RequestBody KubernetesParityRequest request) {

        return repairService.generateRepairProposal(request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleInvalidRequest(
            IllegalArgumentException exception) {

        return ResponseEntity.badRequest().body(
                Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpectedError(
            Exception exception) {

        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(
                Map.of(
                        "error",
                        "Kubernetes repair proposal generation failed."
                ));
    }
}
