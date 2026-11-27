
package com.capstone.parity.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.capstone.parity.service.KubernetesParityService;

@RestController
@RequestMapping("/api/kubernetes")
public class KubernetesParityController {

    private final KubernetesParityService parityService;

    public KubernetesParityController(
            KubernetesParityService parityService) {
        this.parityService = parityService;
    }

    @PostMapping("/parity")
    public KubernetesParityResponse compare(
            @RequestBody KubernetesParityRequest request) {
        return parityService.analyze(request);
    }
}

@RestControllerAdvice(assignableTypes = KubernetesParityController.class)
class KubernetesParityExceptionHandler {

    record ErrorResponse(String error) {
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleInvalidInput(
            IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(
                new ErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedError(
            Exception exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(
                        "The Kubernetes parity analysis could not be completed."));
    }
}
