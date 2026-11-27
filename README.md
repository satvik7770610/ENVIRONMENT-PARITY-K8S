# Environment Parity System — Backend MVP

Windows starter using Java 21, Spring Boot, MySQL, Flyway and local Ollama.

## Prerequisites
- JDK 21
- Maven 3.9+
- MySQL Server
- Ollama

## 1. Create database/user in MySQL Workbench
```sql
CREATE DATABASE environment_parity CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'parity_app'@'localhost' IDENTIFIED BY 'CHANGE_THIS_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX
ON environment_parity.* TO 'parity_app'@'localhost';
FLUSH PRIVILEGES;
```
Choose your own password. Do not commit credentials.

## 2. Pull the local model
```powershell
ollama pull qwen2.5-coder:3b
ollama list
```
For 16 GB RAM, begin with 3B. Try `qwen2.5-coder:7b` only if the smaller model performs well and memory use is acceptable.

## 3. Set environment variables in PowerShell
Run these from the `backend` directory (replace the password):
```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/environment_parity?serverTimezone=UTC"
$env:DB_USERNAME="parity_app"
$env:DB_PASSWORD="YOUR_LOCAL_PASSWORD"
$env:OLLAMA_BASE_URL="http://localhost:11434"
$env:OLLAMA_MODEL="qwen2.5-coder:3b"
```

## 4. Run the backend
```powershell
mvn spring-boot:run
```
Flyway creates the table at startup. Check:
```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

## 5. Run tests
```powershell
mvn test
```

## 6. Submit a parity scan
Save this as `sample-scan.json` in `backend`:
```json
{
  "applicationName": "orders-api",
  "sourceEnvironment": "development",
  "targetEnvironment": "production",
  "expected": {
    "java.version": "21",
    "server.port": "8080",
    "DATABASE_URL": "required",
    "logging.level": "INFO"
  },
  "actual": {
    "java.version": "17",
    "server.port": "8080",
    "logging.level": "DEBUG"
  }
}
```
Then run:
```powershell
$body = Get-Content .\sample-scan.json -Raw
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/scans `
  -ContentType "application/json" -Body $body | ConvertTo-Json -Depth 10
```

## 7. Request a repair proposal
Use the `scanId` returned from the scan:
```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/scans/1/repair-proposal `
  -ContentType "application/json" -Body '{}' | ConvertTo-Json -Depth 10
```
AI output is a proposal only. This MVP does not change files or deploy applications.

## 8. Run the frontend
Start the backend as described above, then serve the `frontend` directory from a local web server. For example, from the repository root:
```powershell
cd frontend
py -m http.server 5173
```
Open `http://localhost:5173`. The frontend connects to the backend at `http://localhost:8080`; local development origins are enabled by the backend CORS configuration. The page includes sample Development and Production manifests so you can try a comparison immediately.

## 9. Create an account and sign in
The backend creates the `app_users` table with Flyway when it starts. Open `http://localhost:5173/auth.html`, choose **Create account**, and register with your name, email, and a password of at least 8 characters. Passwords are stored as BCrypt hashes. Sign-in uses an HTTP session cookie and CSRF protection; parity API routes require an authenticated session. No default or seeded user password is created.

## 10. Container posture checks
From the signed-in dashboard, open **Container monitor** and submit a Kubernetes Pod or workload manifest. The service reports static checks for image pinning, resource requests and limits, health probes, non-root execution, privileged mode, and filesystem settings. It does not connect to a live cluster or report runtime CPU, memory, or container health metrics.

Open **Kubernetes preflight** to analyze a multi-resource YAML bundle before applying it. It checks Service selectors against Pod/workload labels, Ingress and HPA targets, and workload references to ConfigMaps, Secrets, service accounts, image pull secrets, and persistent volume claims. Include related resources in the same bundle; optional ConfigMap and Secret references are ignored when marked `optional: true`. This is offline reference analysis, not Kubernetes schema validation or a live-cluster admission check.

## 11. AI deployment-readiness review
Open **Deployment review** and enter a GitHub repository URL and branch. Public repositories work without a token. For private repositories, provide a fine-grained GitHub personal access token scoped to that repository with **Contents: Read-only** permission and an expiration. The token is sent in a request header only to GitHub for that review, is not stored or sent to the AI, and is cleared from the form when the request finishes. On each review, the backend reads the current branch tree through the GitHub API and selects up to 8 small deployment and application configuration files (such as Dockerfiles, Kubernetes/Helm manifests, CI workflows, and package manifests). You can add up to 4 manual files as well. The combined review is limited to 12 files / 30,000 characters; repository files are capped at 22,000 characters, and manual additions at 8,000 characters. `.env` and secret files are skipped, secret-like values and Kubernetes Secret manifests are masked before the files reach the configured Ollama model. The results show which paths were reviewed; this is a bounded file review, not a full code audit. The service never clones or executes repository code. Review generated changes and commands before using them; no file or deployment is changed automatically.

## 12. Cloud account setup foundation
The signed-in dashboard includes a **Cloud accounts** section with per-user AWS and Google Cloud connection profiles. AWS profiles get a generated external ID and unique `ParityMonitoring-<suffix>` role ARN. The backend includes a read-only CloudFormation role template at `src/main/resources/cloud/aws-monitoring-role.yaml`. After hosting this template at an HTTPS S3 URL, configure `APP_CLOUD_AWS_MONITORING_TEMPLATE_URL` with that URL and `APP_CLOUD_AWS_RUNTIME_ROLE_ARN` with the hosted backend's role ARN. The generated **Open AWS CloudFormation setup** link then opens AWS Quick Create for the user to sign into AWS, review the role permissions, and create the role in their account. After stack creation, **Verify AWS access** calls STS `AssumeRole` and marks the profile connected when the role trust and permissions work. The backend must run in AWS with its runtime role allowed to assume the generated customer roles. No long-lived cloud keys or temporary STS credentials are stored. The stack grants metrics, alarm, ECS/EKS status, and supporting inventory read actions; it does not grant deploy or log-content access. Live resource metrics, IaC plan/apply jobs, and continuous monitoring are follow-on work. GCP profiles record Workload Identity Federation metadata; their bootstrap and runtime verification are still follow-on work.

## Security and limitations
- Do not submit passwords, tokens, credentials, or real secret values.
- Secret-like configuration values are redacted in findings, but this starter is not a full secrets-management system.
- Risk scores are transparent heuristics, not calibrated probabilities.
- Kubernetes checks use static YAML parsing and heuristics. Full API schema validation and live-cluster compatibility checks are not implemented.
- Keep the backend and Ollama bound to localhost; do not expose them publicly.
