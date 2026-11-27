package com.capstone.parity.service;
import com.capstone.parity.api.ScanRequest;
import com.capstone.parity.domain.*;
import com.capstone.parity.persistence.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class ScanService {
 private final ParityAnalyzer analyzer; private final ParityScanRepository repository; private final ObjectMapper mapper;
 public ScanService(ParityAnalyzer a,ParityScanRepository r,ObjectMapper m){analyzer=a;repository=r;mapper=m;}
 @Transactional
 public ScanResult scan(ScanRequest request, AppUser user) {
  List<ParityFinding> findings=analyzer.analyze(request); int score=analyzer.riskScore(findings); String level=analyzer.riskLevel(score);
  try {
   ParityScanEntity e=repository.save(new ParityScanEntity(user,request.applicationName(),request.sourceEnvironment(),
    request.targetEnvironment(),score,level,mapper.writeValueAsString(findings),
    mapper.writeValueAsString(request.expected()),mapper.writeValueAsString(request.actual())));
   return new ScanResult(e.getId(),request.applicationName(),request.sourceEnvironment(),request.targetEnvironment(),
    findings.isEmpty(),score,level,findings,"Heuristic score only; not a calibrated probability of deployment failure.");
  } catch(JsonProcessingException ex){throw new IllegalStateException("Could not serialize scan result.",ex);}
 }
}
