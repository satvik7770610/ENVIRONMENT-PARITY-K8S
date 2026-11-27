package com.capstone.parity.service;
import com.capstone.parity.api.ScanRequest;
import com.capstone.parity.domain.ParityFinding;
import java.util.*;
import org.springframework.stereotype.Service;
@Service
public class ParityAnalyzer {
 public List<ParityFinding> analyze(ScanRequest request) {
  List<ParityFinding> findings=new ArrayList<>();
  TreeSet<String> keys=new TreeSet<>(); keys.addAll(request.expected().keySet()); keys.addAll(request.actual().keySet());
  for(String key:keys) {
   boolean exp=request.expected().containsKey(key), act=request.actual().containsKey(key);
   if(exp && !act) {
    findings.add(new ParityFinding(key,"MISSING","HIGH",safe(key,request.expected().get(key)),null,
      "Required configuration is missing from the target environment.",30));
   } else if(!exp && act) {
    findings.add(new ParityFinding(key,"UNEXPECTED","LOW",null,safe(key,request.actual().get(key)),
      "Configuration exists in the target but is not declared in the profile.",5));
   } else {
    String ev=request.expected().get(key), av=request.actual().get(key);
    if(!ev.equals(av)) {
     String k=key.toLowerCase(Locale.ROOT);
     boolean high=k.contains("version")||k.contains("image")||k.contains("database_url")||k.contains("runtime");
     findings.add(new ParityFinding(key,"MISMATCH",high?"HIGH":"MEDIUM",safe(key,ev),safe(key,av),
       "Expected and actual configuration values differ.",high?25:15));
    }
   }
  }
  return List.copyOf(findings);
 }
 private String safe(String key,String value) {
  if(value==null)return null;
  String k=key.toLowerCase(Locale.ROOT);
  if(k.contains("password")||k.contains("secret")||k.contains("token")||k.contains("credential")||k.contains("api_key")||k.contains("apikey")||k.contains("database_url")||k.contains("connection_string")||k.contains("jdbc")) return "[REDACTED]";
  return value;
 }
 public int riskScore(List<ParityFinding> findings){return Math.min(100,findings.stream().mapToInt(ParityFinding::riskWeight).sum());}
 public String riskLevel(int score){if(score>=60)return "HIGH"; if(score>=25)return "MEDIUM"; return "LOW";}
}
