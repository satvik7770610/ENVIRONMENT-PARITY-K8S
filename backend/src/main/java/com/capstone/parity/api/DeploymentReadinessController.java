package com.capstone.parity.api;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.capstone.parity.service.DeploymentReadinessService;

@RestController
@RequestMapping("/api/deployment")
public class DeploymentReadinessController {
    private final DeploymentReadinessService service;

    public DeploymentReadinessController(DeploymentReadinessService service) {
        this.service = service;
    }

    @PostMapping("/readiness")
    public DeploymentReadinessResponse review(@RequestBody DeploymentReadinessRequest request,
            @RequestHeader(name = "X-GitHub-Token", required = false) String githubToken) {
        return service.review(request, githubToken);
    }
}

@RestControllerAdvice(assignableTypes = DeploymentReadinessController.class)
class DeploymentReadinessExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleInvalidInput(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleReviewUnavailable(IllegalStateException exception) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", exception.getMessage()));
    }
}
