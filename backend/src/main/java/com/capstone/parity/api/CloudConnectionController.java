package com.capstone.parity.api;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import com.capstone.parity.api.CloudConnectionRequests.Create;
import com.capstone.parity.api.CloudConnectionRequests.View;
import com.capstone.parity.api.CloudConnectionRequests.Setup;
import com.capstone.parity.persistence.AppUser;
import com.capstone.parity.service.CloudConnectionService;

@RestController
@RequestMapping("/api/cloud/connections")
public class CloudConnectionController {
    private final CloudConnectionService service;

    public CloudConnectionController(CloudConnectionService service) { this.service = service; }

    @GetMapping
    public List<View> list(Authentication authentication) { return service.list(user(authentication)); }

    @GetMapping("/setup")
    public Setup setup() {
        String runtimeRole = service.awsRuntimeRoleArn();
        return new Setup(runtimeRole, service.awsRuntimeIdentityConfigured(), service.awsTemplateConfigured());
    }

    @PostMapping
    public View create(Authentication authentication, @RequestBody Create request) {
        return service.create(user(authentication), request);
    }

    @PostMapping("/{id}/verify")
    public View verify(Authentication authentication, @PathVariable long id) {
        return service.verifyAws(user(authentication), id);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(Authentication authentication, @PathVariable long id) {
        service.delete(user(authentication), id);
        return Map.of("message", "Cloud connection removed.");
    }

    private AppUser user(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AppUser appUser)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in.");
        }
        return appUser;
    }
}

@RestControllerAdvice(assignableTypes = CloudConnectionController.class)
class CloudConnectionExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }
}
