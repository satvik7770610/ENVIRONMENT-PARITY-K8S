package com.capstone.parity.api;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.capstone.parity.service.KubernetesPreflightService;

@RestController
@RequestMapping("/api/kubernetes/preflight")
public class KubernetesPreflightController {
    private final KubernetesPreflightService service;

    public KubernetesPreflightController(KubernetesPreflightService service) {
        this.service = service;
    }

    @PostMapping
    public KubernetesPreflightResponse analyze(@RequestBody KubernetesPreflightRequest request) {
        return service.analyze(request);
    }
}

@RestControllerAdvice(assignableTypes = KubernetesPreflightController.class)
class KubernetesPreflightExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalidInput(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> failedAnalysis(Exception exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "The Kubernetes preflight analysis could not be completed."));
    }
}
