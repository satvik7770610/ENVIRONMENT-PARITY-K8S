package com.capstone.parity.api;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Map;
public record ScanRequest(
 @NotBlank @Size(max=160) String applicationName,
 @NotBlank @Size(max=80) String sourceEnvironment,
 @NotBlank @Size(max=80) String targetEnvironment,
 @NotEmpty Map<@NotBlank String,@NotBlank String> expected,
 @NotEmpty Map<@NotBlank String,@NotBlank String> actual
) {}
