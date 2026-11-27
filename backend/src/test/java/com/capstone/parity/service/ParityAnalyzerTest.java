package com.capstone.parity.service;
import static org.junit.jupiter.api.Assertions.*;
import com.capstone.parity.api.ScanRequest;
import com.capstone.parity.domain.ParityFinding;
import java.util.*;
import org.junit.jupiter.api.Test;
class ParityAnalyzerTest {
 private final ParityAnalyzer analyzer=new ParityAnalyzer();
 @Test void detectsMissingAndMismatch() {
  ScanRequest r=new ScanRequest("orders-api","dev","prod",Map.of("java.version","21","DATABASE_URL","required","server.port","8080"),
   Map.of("java.version","17","server.port","8080"));
  List<ParityFinding> f=analyzer.analyze(r);
  assertEquals(2,f.size());
  assertTrue(f.stream().anyMatch(x->x.type().equals("MISSING")&&x.key().equals("DATABASE_URL")));
  assertTrue(f.stream().anyMatch(x->x.type().equals("MISMATCH")&&x.key().equals("java.version")));
 }
 @Test void matchingConfigHasNoFindings() {
  ScanRequest r=new ScanRequest("orders-api","dev","prod",Map.of("server.port","8080"),Map.of("server.port","8080"));
  assertTrue(analyzer.analyze(r).isEmpty());
 }
 @Test void redactsSecretValues() {
  ScanRequest r=new ScanRequest("orders-api","dev","prod",Map.of("db.password","secret-one"),Map.of("db.password","secret-two"));
  ParityFinding f=analyzer.analyze(r).get(0);
  assertEquals("[REDACTED]",f.expectedValue()); assertEquals("[REDACTED]",f.actualValue());
 }
 @Test void riskLevelsAreStable() {
  assertEquals(0,analyzer.riskScore(List.of()));
  assertEquals("LOW",analyzer.riskLevel(10)); assertEquals("MEDIUM",analyzer.riskLevel(30));
  assertEquals("HIGH",analyzer.riskLevel(80));
 }
}
