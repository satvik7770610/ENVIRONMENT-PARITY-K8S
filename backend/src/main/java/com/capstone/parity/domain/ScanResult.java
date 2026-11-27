package com.capstone.parity.domain;
import java.util.List;
public record ScanResult(Long scanId, String applicationName, String sourceEnvironment,
 String targetEnvironment, boolean parityAchieved, int riskScore, String riskLevel,
 List<ParityFinding> findings, String riskDisclaimer) {}
