package com.capstone.parity.persistence;
import jakarta.persistence.*;
import java.time.Instant;
@Entity @Table(name="parity_scans")
public class ParityScanEntity {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id") private AppUser user;
 @Column(name="application_name",nullable=false,length=160) private String applicationName;
 @Column(name="source_environment",nullable=false,length=80) private String sourceEnvironment;
 @Column(name="target_environment",nullable=false,length=80) private String targetEnvironment;
 @Column(name="risk_score",nullable=false) private int riskScore;
 @Column(name="risk_level",nullable=false,length=20) private String riskLevel;
 @Column(name="findings_json",nullable=false,columnDefinition="json") private String findingsJson;
 @Column(name="expected_json",nullable=false,columnDefinition="json") private String expectedJson;
 @Column(name="actual_json",nullable=false,columnDefinition="json") private String actualJson;
 @Column(name="created_at",insertable=false,updatable=false) private Instant createdAt;
 protected ParityScanEntity() {}
 public ParityScanEntity(AppUser user,String app,String source,String target,int score,String level,String findings,String expected,String actual) {
  this.user=user; this.applicationName=app; this.sourceEnvironment=source; this.targetEnvironment=target; this.riskScore=score;
  this.riskLevel=level; this.findingsJson=findings; this.expectedJson=expected; this.actualJson=actual;
 }
 public Long getId(){return id;} public AppUser getUser(){return user;} public String getApplicationName(){return applicationName;}
 public String getSourceEnvironment(){return sourceEnvironment;} public String getTargetEnvironment(){return targetEnvironment;}
 public int getRiskScore(){return riskScore;} public String getRiskLevel(){return riskLevel;}
 public String getFindingsJson(){return findingsJson;} public String getExpectedJson(){return expectedJson;}
 public String getActualJson(){return actualJson;} public Instant getCreatedAt(){return createdAt;}
}
