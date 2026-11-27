package com.capstone.parity.domain;
public record ParityFinding(String key, String type, String severity, String expectedValue,
 String actualValue, String message, int riskWeight) {}
