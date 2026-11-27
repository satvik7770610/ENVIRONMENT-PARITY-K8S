const SAMPLE_SOURCE = `apiVersion: apps/v1
kind: Deployment
metadata:
  name: payments-api
  namespace: platform
spec:
  replicas: 3
  selector:
    matchLabels:
      app: payments-api
  template:
    metadata:
      labels:
        app: payments-api
    spec:
      containers:
        - name: api
          image: acme/payments:2.4.1
          ports:
            - containerPort: 8080
          resources:
            requests:
              cpu: 250m
              memory: 256Mi
            limits:
              cpu: "1"
              memory: 512Mi
          readinessProbe:
            httpGet:
              path: /health/ready
              port: 8080
---
apiVersion: v1
kind: Service
metadata:
  name: payments-api
  namespace: platform
spec:
  type: ClusterIP
  selector:
    app: payments-api
  ports:
    - port: 80
      targetPort: 8080
---
apiVersion: v1
kind: ConfigMap
metadata:
  name: payments-config
  namespace: platform
data:
  LOG_LEVEL: INFO
  FEATURE_CHECKOUT_V2: "true"`;

const SAMPLE_TARGET = `apiVersion: apps/v1
kind: Deployment
metadata:
  name: payments-api
  namespace: platform
spec:
  replicas: 1
  selector:
    matchLabels:
      app: payments-api
  template:
    metadata:
      labels:
        app: payments-api
    spec:
      containers:
        - name: api
          image: acme/payments:2.3.8
          ports:
            - containerPort: 8080
          resources:
            requests:
              cpu: 100m
              memory: 128Mi
            limits:
              cpu: 500m
              memory: 256Mi
          readinessProbe:
            httpGet:
              path: /health
              port: 8080
---
apiVersion: v1
kind: Service
metadata:
  name: payments-api
  namespace: platform
spec:
  type: NodePort
  selector:
    app: payment-api
  ports:
    - port: 80
      targetPort: 8081
---
apiVersion: v1
kind: ConfigMap
metadata:
  name: payments-config
  namespace: platform
data:
  LOG_LEVEL: DEBUG
  FEATURE_CHECKOUT_V2: "false"`;

const $ = (id) => document.getElementById(id);
const sourceYaml = $('sourceYaml');
const targetYaml = $('targetYaml');
let toastTimer;
let selectedReviewFiles = [];
const CONTAINER_SAMPLE = `apiVersion: apps/v1
kind: Deployment
metadata:
  name: payments-api
  namespace: platform
spec:
  replicas: 2
  selector:
    matchLabels:
      app: payments-api
  template:
    metadata:
      labels:
        app: payments-api
    spec:
      containers:
        - name: api
          image: acme/payments:latest
          ports:
            - containerPort: 8080
          resources:
            requests:
              cpu: 100m
              memory: 128Mi
          readinessProbe:
            httpGet:
              path: /health/ready
              port: 8080
          securityContext:
            privileged: true`;

const PREFLIGHT_SAMPLE = `apiVersion: apps/v1
kind: Deployment
metadata:
  name: storefront
  namespace: shop
spec:
  replicas: 3
  selector:
    matchLabels:
      app: storefront
  template:
    metadata:
      labels:
        app: storefront
    spec:
      containers:
        - name: web
          image: example/storefront:1.2.0
          envFrom:
            - configMapRef:
                name: storefront-settings
      volumes:
        - name: uploads
          persistentVolumeClaim:
            claimName: storefront-uploads
---
apiVersion: v1
kind: Service
metadata:
  name: storefront
  namespace: shop
spec:
  selector:
    app: storefront-web
  ports:
    - port: 80
      targetPort: 8080
---
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: storefront
  namespace: shop
spec:
  rules:
    - host: shop.example.com
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: storefront-public
                port:
                  number: 80
---
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: storefront
  namespace: shop
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: storefront-api
  minReplicas: 2
  maxReplicas: 8`;

function syncEditor(textarea, lineBox, countBox) {
  const lines = Math.max(1, textarea.value.split('\n').length);
  lineBox.textContent = Array.from({ length: lines }, (_, i) => i + 1).join('\n');
  countBox.textContent = `${lines} lines`;
}
function setSamples() {
  sourceYaml.value = SAMPLE_SOURCE;
  targetYaml.value = SAMPLE_TARGET;
  syncEditor(sourceYaml, $('sourceLines'), $('sourceCount'));
  syncEditor(targetYaml, $('targetLines'), $('targetCount'));
}
function toast(message) {
  const box = $('toast'); box.textContent = message; box.classList.add('show');
  clearTimeout(toastTimer); toastTimer = setTimeout(() => box.classList.remove('show'), 3000);
}
function escapeHtml(value = '') {
  return String(value).replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]);
}
function renderResult(result) {
  $('emptyState').classList.add('hidden');
  const content = $('resultsContent'); content.classList.remove('hidden');
  const findings = Array.isArray(result.findings) ? result.findings : [];
  $('resultState').textContent = result.parityAchieved ? 'PARITY ACHIEVED' : `${findings.length} ${findings.length === 1 ? 'FINDING' : 'FINDINGS'} DETECTED`;
  if (result.parityAchieved) {
    content.innerHTML = `<div class="success-card"><div class="success-mark">✓</div><div><strong>Environments are in parity.</strong><p>${escapeHtml(result.resourcesCompared)} resources compared across ${escapeHtml(result.sourceEnvironment)} and ${escapeHtml(result.targetEnvironment)}.</p></div></div><p class="disclaimer">${escapeHtml(result.disclaimer || '')}</p>`;
    return;
  }
  const score = Math.max(0, Math.min(100, Number(result.riskScore) || 0));
  const summary = `<div class="summary-grid"><div class="summary-card primary"><div class="summary-label">PARITY RISK SCORE</div><div class="summary-value">${score}<small> / 100</small></div></div><div class="summary-card"><div class="summary-label">RISK LEVEL</div><div class="summary-value">${escapeHtml(result.riskLevel || '—')}</div></div><div class="summary-card"><div class="summary-label">RESOURCES CHECKED</div><div class="summary-value">${escapeHtml(result.resourcesCompared ?? 0)}</div></div><div class="summary-card"><div class="summary-label">DRIFT FOUND</div><div class="summary-value">${findings.length}</div></div></div>`;
  const rows = findings.map((finding, index) => {
    const severity = String(finding.severity || 'LOW').toLowerCase();
    return `<article class="finding-row" style="animation-delay:${Math.min(index * 55, 400)}ms"><span class="severity ${escapeHtml(severity)}">${escapeHtml(finding.severity || 'INFO')}</span><div class="finding-copy"><strong>${escapeHtml(finding.message || finding.ruleId || 'Configuration difference')}</strong><p>${escapeHtml(finding.recommendation || '')}</p></div><span class="finding-path">${escapeHtml(finding.resource || '')}<br>${escapeHtml(finding.path || '')}</span></article>`;
  }).join('');
  content.innerHTML = `${summary}<div class="findings-card"><div class="findings-head"><strong>Detected differences</strong><span>${findings.length} TOTAL</span></div>${rows || '<div class="finding-row"><div class="finding-copy"><strong>No detailed findings returned.</strong></div></div>'}</div><p class="disclaimer">${escapeHtml(result.disclaimer || 'Risk score is a deterministic heuristic, not a probability of deployment failure.')}</p>`;
}

function renderContainerResult(result) {
  const root = $('containerResults');
  root.classList.remove('hidden');
  const score = Math.max(0, Math.min(100, Number(result.overallRiskScore) || 0));
  const summary = result.containerSummary || {};
  const findings = Array.isArray(result.findings) ? result.findings : [];
  const checks = [
    ['Resource limits', summary.hasResourceLimits], ['Resource requests', summary.hasResourceRequests],
    ['Readiness probe', summary.hasReadinessProbe], ['Liveness probe', summary.hasLivenessProbe],
    ['Security context', summary.hasSecurityContext], ['Non-root user', summary.runAsNonRoot],
    ['Read-only filesystem', summary.readOnlyRootFilesystem], ['Privileged mode off', !summary.privileged]
  ];
  const checksHtml = checks.map(([label, passed]) => `<span class="check-chip ${passed ? 'pass' : 'miss'}"><i>${passed ? '✓' : '!'}</i>${label}</span>`).join('');
  const rows = findings.map((finding, index) => {
    const severity = String(finding.severity || 'LOW').toLowerCase();
    return `<article class="finding-row" style="animation-delay:${Math.min(index * 45, 350)}ms"><span class="severity ${escapeHtml(severity)}">${escapeHtml(finding.severity || 'INFO')}</span><div class="finding-copy"><span class="finding-category">${escapeHtml(finding.category || 'Container')}</span><strong>${escapeHtml(finding.message || finding.ruleId || 'Review this container setting.')}</strong><p>${escapeHtml(finding.recommendation || '')}</p></div><span class="finding-rule">${escapeHtml(finding.ruleId || '')}</span></article>`;
  }).join('');
  root.innerHTML = `<div class="container-summary-grid"><div class="container-score-card"><div class="container-score-ring" style="--score:${score * 3.6}deg"><div><strong>${score}</strong><small>/100</small></div></div><div><span class="summary-label">POSTURE RISK</span><strong class="risk-word">${escapeHtml(result.riskLevel || 'NONE')}</strong><small>${findings.length} finding${findings.length === 1 ? '' : 's'} · ${escapeHtml(result.applicationName || '')}</small></div></div><div class="container-identity"><span class="summary-label">IMAGE</span><code>${escapeHtml(summary.image || 'Not specified')}</code><span class="image-extra">${escapeHtml(summary.portCount ?? 0)} exposed container port${Number(summary.portCount) === 1 ? '' : 's'}</span></div><div class="container-checks-card"><span class="summary-label">POSTURE CHECKLIST</span><div class="check-list">${checksHtml}</div></div></div><div class="findings-card container-findings"><div class="findings-head"><strong>${findings.length ? 'Recommended actions' : 'Container posture looks good'}</strong><span>${findings.length} FINDING${findings.length === 1 ? '' : 'S'}</span></div>${rows || '<div class="container-clear"><span>✓</span> No issues detected by these static checks.</div>'}</div><p class="disclaimer">${escapeHtml(result.disclaimer || 'Static Kubernetes manifest checks only; this is not live runtime monitoring.')}</p>`;
  root.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

function renderReadinessReview(review) {
  const root = $('readinessResults');
  root.classList.remove('hidden');
  const findings = Array.isArray(review.findings) ? review.findings : [];
  const state = String(review.readiness || 'NEEDS_CHANGES').toLowerCase();
  const score = Math.max(0, Math.min(100, Number(review.riskScore) || 0));
  const findingsHtml = findings.length ? findings.map((finding, index) => {
    const severity = String(finding.severity || 'MEDIUM').toLowerCase();
    const corrected = finding.correctedCode || '';
    return `<article class="readiness-finding" style="animation-delay:${Math.min(index * 55, 450)}ms"><div class="readiness-finding-top"><span class="severity ${escapeHtml(severity)}">${escapeHtml(finding.severity || 'MEDIUM')}</span><span class="readiness-file">${escapeHtml(finding.filePath || 'Application configuration')}</span></div><h3>${escapeHtml(finding.issue || 'Review this configuration')}</h3><p class="failure-impact"><b>Could happen:</b> ${escapeHtml(finding.failureImpact || 'This may affect deployment behavior; validate against the target environment.')}</p><p class="readiness-recommendation"><b>Recommended:</b> ${escapeHtml(finding.recommendation || '')}</p>${corrected ? `<details class="corrected-code"><summary>View exact code <span>⌄</span></summary><pre><code>${escapeHtml(corrected)}</code></pre><button type="button" class="copy-correction" data-correction-index="${index}">Copy code</button></details>` : ''}</article>`;
  }).join('') : '<div class="readiness-clear"><span>✓</span><div><strong>No blocking issues were reported.</strong><p>Review the assumptions and run the listed validation steps before deploying.</p></div></div>';
  const steps = (review.deploymentSteps || []).map((step) => `<li>${escapeHtml(step)}</li>`).join('');
  const commands = (review.validationCommands || []).map((command) => `<li><code>${escapeHtml(command)}</code></li>`).join('');
  const reviewedFiles = Array.isArray(review.reviewedFiles) ? review.reviewedFiles : [];
  const reviewedFilesHtml = reviewedFiles.map((path) => `<li><code>${escapeHtml(path)}</code></li>`).join('');
  root.innerHTML = `<div class="readiness-topline"><div><span class="readiness-pill ${escapeHtml(state)}"><i></i>${escapeHtml((review.readiness || 'NEEDS_CHANGES').replaceAll('_', ' '))}</span><h2>${escapeHtml(review.applicationName || 'Deployment review')}</h2><p>${escapeHtml(review.summary || '')}</p></div><div class="readiness-score"><span>HEURISTIC RISK</span><strong>${score}<small>/100</small></strong></div></div><div class="readiness-context"><span>⌘</span><div><b>${escapeHtml(review.repositoryUrl || '')}</b><small>branch ${escapeHtml(review.branch || 'main')} · ${review.repositoryFilesFetched || 0} fetched · ${findings.length} finding${findings.length === 1 ? '' : 's'}</small></div></div>${reviewedFilesHtml ? `<details class="reviewed-files"><summary>Files included in this review (${reviewedFiles.length})</summary><ul>${reviewedFilesHtml}</ul></details>` : ''}<div class="readiness-findings">${findingsHtml}</div><div class="readiness-next-grid">${steps ? `<section class="next-card"><h3>Deployment steps</h3><ol>${steps}</ol></section>` : ''}${commands ? `<section class="next-card"><h3>Validate before deploy</h3><ul>${commands}</ul></section>` : ''}</div><p class="disclaimer">${escapeHtml(review.disclaimer || '')}</p>`;
  root.querySelectorAll('[data-correction-index]').forEach((button) => button.addEventListener('click', async () => {
    try { await navigator.clipboard.writeText(findings[Number(button.dataset.correctionIndex)]?.correctedCode || ''); toast('Corrected code copied.'); }
    catch { toast('Clipboard access is unavailable in this browser.'); }
  }));
  root.scrollIntoView({ behavior: 'smooth', block: 'start' });
}

function renderSelectedFiles() {
  const box = $('selectedReviewFiles');
  box.classList.toggle('hidden', selectedReviewFiles.length === 0);
  box.innerHTML = selectedReviewFiles.map((file, index) => `<span class="selected-file-chip"><i>▤</i>${escapeHtml(file.path)}<button type="button" aria-label="Remove ${escapeHtml(file.path)}" data-remove-file="${index}">×</button></span>`).join('');
  box.querySelectorAll('[data-remove-file]').forEach((button) => button.addEventListener('click', () => {
    selectedReviewFiles.splice(Number(button.dataset.removeFile), 1);
    renderSelectedFiles();
  }));
}

async function reviewDeployment() {
  const button = $('reviewSubmit');
  const label = button.querySelector('.button-label');
  const original = label.textContent;
  const applicationName = $('reviewApp').value.trim();
  const repositoryUrl = $('repoUrl').value.trim();
  const branch = $('repoBranch').value.trim();
  const githubToken = $('githubToken').value.trim();
  const files = [...selectedReviewFiles];
  if ($('reviewCode').value.trim()) files.unshift({ path: $('reviewFilePath').value.trim(), content: $('reviewCode').value });
  if (!applicationName || !repositoryUrl || !branch) {
    toast('Add the app name, public GitHub repository, and branch.'); return;
  }
  const duplicatePaths = files.map((file) => file.path.trim());
  if (duplicatePaths.some((path) => !path) || new Set(duplicatePaths).size !== duplicatePaths.length) {
    toast('Each supplied file needs a unique file path.'); return;
  }
  if (files.length > 4 || files.reduce((total, file) => total + file.content.length, 0) > 8000) {
    toast('Add up to 4 manual files and keep their combined contents under 8,000 characters.'); return;
  }
  button.disabled = true; label.textContent = 'Fetching GitHub & reviewing…'; button.querySelector('.button-icon').classList.add('spin');
  $('readinessResults').classList.remove('hidden');
  $('readinessResults').setAttribute('aria-busy', 'true');
  $('readinessResults').innerHTML = '<div class="review-loading"><span class="loading-orbit">✳</span><strong>Fetching the current public branch…</strong><p>Selecting deployment files, masking secrets, and preparing the AI review.</p></div>';
  try {
    const csrfResponse = await fetch('http://localhost:8080/api/auth/csrf', { credentials: 'include' });
    const { token } = await csrfResponse.json();
    const response = await fetch('http://localhost:8080/api/deployment/readiness', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': token, ...(githubToken ? { 'X-GitHub-Token': githubToken } : {}) },
      body: JSON.stringify({ applicationName, repositoryUrl, branch, files })
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(payload.error || payload.message || `Deployment review failed (${response.status}).`);
    renderReadinessReview(payload);
  } catch (error) {
    $('readinessResults').innerHTML = `<div class="review-error"><strong>Review could not be completed.</strong><p>${escapeHtml(error.message.includes('Failed to fetch') ? 'Check the backend and local AI service, then try again.' : error.message)}</p></div>`;
  } finally {
    $('githubToken').value = '';
    button.disabled = false; label.textContent = original; button.querySelector('.button-icon').classList.remove('spin'); button.querySelector('.button-icon').textContent = '✳';
    $('readinessResults').setAttribute('aria-busy', 'false');
  }
}

async function cloudCsrfToken() {
  const response = await fetch('http://localhost:8080/api/auth/csrf', { credentials: 'include' });
  const payload = await response.json();
  return payload.token;
}

async function loadCloudConnections() {
  const root = $('cloudConnectionsList');
  root.innerHTML = '<div class="cloud-empty">Loading your cloud connection details…</div>';
  try {
    const [connectionsResponse, setupResponse] = await Promise.all([
      fetch('http://localhost:8080/api/cloud/connections', { credentials: 'include' }),
      fetch('http://localhost:8080/api/cloud/connections/setup', { credentials: 'include' })
    ]);
    const [connections, setup] = await Promise.all([connectionsResponse.json(), setupResponse.json()]);
    if (!connectionsResponse.ok) throw new Error(connections.message || 'Sign in to view cloud connections.');
    const runtimeReady = setup.awsRuntimeIdentityConfigured && setup.awsTemplateConfigured;
    const runtimeNote = runtimeReady
      ? `<div class="cloud-runtime-state"><span class="online-dot"></span> AWS CloudFormation handoff is configured for <code>${escapeHtml(setup.awsRuntimeRoleArn)}</code></div>`
      : `<div class="cloud-runtime-state pending"><span></span> AWS setup link is unavailable until ${!setup.awsRuntimeIdentityConfigured ? '<code>APP_CLOUD_AWS_RUNTIME_ROLE_ARN</code>' : ''}${!setup.awsRuntimeIdentityConfigured && !setup.awsTemplateConfigured ? ' and ' : ''}${!setup.awsTemplateConfigured ? '<code>APP_CLOUD_AWS_MONITORING_TEMPLATE_URL</code>' : ''} are configured on the AWS-hosted backend.</div>`;
    const connectionCards = connections.map((item) => {
      const details = item.provider === 'AWS'
        ? `<div><small>Role ARN created by stack</small><code>${escapeHtml(item.awsRoleArn || '')}</code></div><div><small>Region</small><code>${escapeHtml(item.awsRegion || '')}</code></div><div><small>External ID</small><code>${escapeHtml(item.awsExternalId || '')}</code></div>${item.awsQuickCreateUrl ? `<a class="cloud-launch-link" href="${escapeHtml(item.awsQuickCreateUrl)}" target="_blank" rel="noopener noreferrer">${item.status === 'CONNECTED' ? 'Open AWS setup ↗' : 'Open AWS CloudFormation setup ↗'}</a><button class="cloud-verify-button" type="button" data-verify-cloud="${item.id}">${item.status === 'CONNECTED' ? 'Verify again' : 'I created the stack — verify access'}</button>` : '<span class="cloud-launch-pending">CloudFormation setup link appears after AWS host configuration.</span>'}`
        : `<div><small>Workload Identity Provider</small><code>${escapeHtml(item.gcpWifProvider || '')}</code></div><div><small>Service account</small><code>${escapeHtml(item.gcpServiceAccountEmail || '')}</code></div>`;
      return `<article class="cloud-connection-card"><div class="cloud-connection-head"><span class="cloud-provider-mark ${item.provider === 'AWS' ? 'aws-mark' : 'gcp-mark'}">${item.provider === 'AWS' ? 'A' : 'G'}</span><div><strong>${escapeHtml(item.displayName)}</strong><small>${item.provider === 'AWS' ? 'AWS' : 'Google Cloud'} · ${escapeHtml(item.accountId)}</small></div><span class="cloud-state ${item.status === 'CONNECTED' ? 'connected' : 'pending'}">${escapeHtml((item.status || 'SETUP_REQUIRED').replaceAll('_', ' '))}</span><button class="cloud-remove" type="button" data-remove-cloud="${item.id}" aria-label="Remove ${escapeHtml(item.displayName)}">×</button></div><details class="cloud-setup-details"><summary>Setup details</summary><div class="cloud-detail-grid">${details}</div></details></article>`;
    }).join('');
    root.innerHTML = `${runtimeNote}${connectionCards || '<div class="cloud-empty">No cloud accounts saved yet. Add AWS or Google Cloud account details to begin setup.</div>'}`;
    root.querySelectorAll('[data-remove-cloud]').forEach((button) => button.addEventListener('click', async () => {
      if (!confirm('Remove this cloud account from your Parity profile?')) return;
      try {
        const csrf = await cloudCsrfToken();
        const response = await fetch(`http://localhost:8080/api/cloud/connections/${button.dataset.removeCloud}`, {
          method: 'DELETE', credentials: 'include', headers: { 'X-XSRF-TOKEN': csrf }
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(result.error || 'Could not remove cloud account.');
        toast('Cloud account details removed.'); loadCloudConnections();
      } catch (error) { toast(error.message); }
    }));
    root.querySelectorAll('[data-verify-cloud]').forEach((button) => button.addEventListener('click', async () => {
      button.disabled = true;
      const original = button.textContent;
      button.textContent = 'Verifying AWS role…';
      try {
        const csrf = await cloudCsrfToken();
        const response = await fetch(`http://localhost:8080/api/cloud/connections/${button.dataset.verifyCloud}/verify`, {
          method: 'POST', credentials: 'include', headers: { 'X-XSRF-TOKEN': csrf }
        });
        const payload = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(payload.error || payload.message || 'AWS role verification failed.');
        toast('AWS monitoring role verified.');
        await loadCloudConnections();
      } catch (error) { toast(error.message); button.textContent = original; button.disabled = false; }
    }));
  } catch (error) {
    root.innerHTML = `<div class="cloud-empty cloud-error">${escapeHtml(error.message || 'Could not load cloud connection details.')}</div>`;
  }
}

function syncCloudProviderFields() {
  const isAws = $('cloudProvider').value === 'AWS';
  $('awsCloudFields').classList.toggle('hidden', !isAws);
  $('gcpCloudFields').classList.toggle('hidden', isAws);
  $('cloudAccountLabel').textContent = isAws ? 'AWS ACCOUNT ID' : 'GOOGLE CLOUD PROJECT ID';
  $('cloudAccountId').placeholder = isAws ? '123456789012' : 'my-project-123';
}

async function addCloudConnection(event) {
  event.preventDefault();
  const provider = $('cloudProvider').value;
  const body = {
    provider,
    displayName: $('cloudDisplayName').value.trim(),
    accountId: $('cloudAccountId').value.trim(),
    awsRegion: $('cloudRegion').value.trim(),
    gcpWifProvider: $('cloudWifProvider').value.trim(),
    gcpServiceAccountEmail: $('cloudServiceAccount').value.trim()
  };
  const button = $('cloudConnectForm').querySelector('button[type="submit"]');
  button.disabled = true;
  button.querySelector('.button-label').textContent = 'Saving…';
  try {
    const csrf = await cloudCsrfToken();
    const response = await fetch('http://localhost:8080/api/cloud/connections', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrf },
      body: JSON.stringify(body)
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(payload.error || payload.message || 'Could not save cloud account details.');
    $('cloudConnectForm').reset(); syncCloudProviderFields();
    toast('Cloud setup details saved.');
    await loadCloudConnections();
  } catch (error) { toast(error.message); }
  finally { button.disabled = false; button.querySelector('.button-label').textContent = 'Save connection details'; }
}

async function analyzeContainer() {
  const button = $('containerScanBtn');
  const label = button.querySelector('.button-label');
  const original = label.textContent;
  const applicationName = $('containerApp').value.trim();
  if (!applicationName || !$('containerYaml').value.trim()) { toast('Add an application name and Kubernetes manifest first.'); return; }
  button.disabled = true; label.textContent = 'Checking posture…'; button.querySelector('.button-icon').classList.add('spin');
  $('containerResults').setAttribute('aria-busy', 'true');
  try {
    const csrfResponse = await fetch('http://localhost:8080/api/auth/csrf', { credentials: 'include' });
    const { token } = await csrfResponse.json();
    const response = await fetch('http://localhost:8080/api/containers/monitor', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': token },
      body: JSON.stringify({ applicationName, containerYaml: $('containerYaml').value })
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(payload.error || payload.message || `Container check failed (${response.status}).`);
    renderContainerResult(payload);
  } catch (error) {
    toast(error.message.includes('Failed to fetch') ? 'Could not reach the parity service. Check that the backend is running.' : error.message);
  } finally {
    button.disabled = false; label.textContent = original; button.querySelector('.button-icon').classList.remove('spin');
    button.querySelector('.button-icon').textContent = '✳'; $('containerResults').setAttribute('aria-busy', 'false');
  }
}
function renderPreflightResult(result) {
  const root = $('preflightResults');
  root.classList.remove('hidden');
  const findings = Array.isArray(result.findings) ? result.findings : [];
  const readiness = String(result.readiness || 'REVIEW').toLowerCase();
  const rows = findings.map((finding, index) => {
    const severity = String(finding.severity || 'MEDIUM').toLowerCase();
    return `<article class="preflight-finding" style="animation-delay:${Math.min(index * 45, 360)}ms"><div class="preflight-finding-head"><span class="severity ${escapeHtml(severity)}">${escapeHtml(finding.severity || 'MEDIUM')}</span><code>${escapeHtml(finding.resource || '')}</code></div><h3>${escapeHtml(finding.message || 'Check this resource reference')}</h3><p><code>${escapeHtml(finding.path || '')}</code></p><div class="preflight-recommendation"><strong>Fix:</strong> ${escapeHtml(finding.recommendation || '')}</div></article>`;
  }).join('');
  const summary = findings.length
    ? `<div class="preflight-finding-list">${rows}</div>`
    : '<div class="preflight-clear"><span>✓</span><div><strong>No broken references found in this bundle.</strong><p>Review cluster-specific requirements before applying.</p></div></div>';
  root.innerHTML = `<div class="preflight-summary ${escapeHtml(readiness)}"><div><span class="preflight-status-dot"></span><span class="summary-label">PREFLIGHT STATUS</span><strong>${escapeHtml((result.readiness || 'REVIEW').replaceAll('_', ' '))}</strong><small>${escapeHtml(result.resourcesAnalyzed ?? 0)} resources checked · ${findings.length} reference finding${findings.length === 1 ? '' : 's'} · risk score ${escapeHtml(result.riskScore ?? 0)}/100</small></div><span class="preflight-score">${escapeHtml(result.riskScore ?? 0)}<small>/100</small></span></div>${summary}<p class="disclaimer">${escapeHtml(result.disclaimer || '')}</p>`;
  root.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}
async function analyzePreflight() {
  const button = $('preflightScanBtn');
  const label = button.querySelector('.button-label');
  const original = label.textContent;
  const applicationName = $('preflightApp').value.trim();
  const manifestYaml = $('preflightYaml').value;
  if (!applicationName || !manifestYaml.trim()) { toast('Add an application name and Kubernetes resource bundle first.'); return; }
  button.disabled = true; label.textContent = 'Checking resource links…'; button.querySelector('.button-icon').classList.add('spin');
  $('preflightResults').setAttribute('aria-busy', 'true');
  try {
    const csrfResponse = await fetch('http://localhost:8080/api/auth/csrf', { credentials: 'include' });
    const { token } = await csrfResponse.json();
    const response = await fetch('http://localhost:8080/api/kubernetes/preflight', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': token },
      body: JSON.stringify({ applicationName, environment: $('preflightEnv').value, manifestYaml })
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(payload.error || payload.message || `Preflight check failed (${response.status}).`);
    renderPreflightResult(payload);
  } catch (error) {
    toast(error.message.includes('Failed to fetch') ? 'Could not reach the parity service. Check that the backend is running.' : error.message);
  } finally {
    button.disabled = false; label.textContent = original; button.querySelector('.button-icon').classList.remove('spin');
    button.querySelector('.button-icon').textContent = '✳'; $('preflightResults').setAttribute('aria-busy', 'false');
  }
}
async function checkService() {
  const status = $('backendStatus');
  try {
    const response = await fetch('http://localhost:8080/api/health', { signal: AbortSignal.timeout(2500) });
    if (!response.ok) throw new Error('Service unavailable');
    status.className = 'backend-status online'; status.querySelector('span').textContent = 'Service connected';
  } catch {
    status.className = 'backend-status offline'; status.querySelector('span').textContent = 'Service offline';
  }
}
async function analyze() {
  const button = $('scanBtn'); const label = button.querySelector('.button-label'); const original = label.textContent;
  const appName = $('appName').value.trim(); const sourceEnvironment = $('sourceEnv').value; const targetEnvironment = $('targetEnv').value;
  if (!appName) { toast('Add an application name to continue.'); $('appName').focus(); return; }
  if (sourceEnvironment === targetEnvironment) { toast('Choose two different environments.'); return; }
  if (!sourceYaml.value.trim() || !targetYaml.value.trim()) { toast('Add a YAML manifest for each environment.'); return; }
  button.disabled = true;
  label.textContent = 'Analyzing…';
  $('resultState').textContent = 'COMPARING MANIFESTS';
  button.querySelector('.button-icon').classList.add('spin');
  document.querySelector('.config-card').classList.add('is-scanning');
  $('results').setAttribute('aria-busy', 'true');
  try {
    const csrfResponse = await fetch('http://localhost:8080/api/auth/csrf', { credentials: 'include' });
    const { token } = await csrfResponse.json();
    const response = await fetch('http://localhost:8080/api/kubernetes/parity', { method: 'POST', credentials: 'include', headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': token }, body: JSON.stringify({ applicationName: appName, sourceEnvironment, targetEnvironment, sourceYaml: sourceYaml.value, targetYaml: targetYaml.value }) });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(payload.error || `Analysis failed (${response.status}).`);
    renderResult(payload);
    $('results').scrollIntoView({ behavior: 'smooth', block: 'start' });
  } catch (error) {
    $('resultState').textContent = 'ANALYSIS NOT COMPLETED';
    toast(error.message.includes('Failed to fetch') ? 'Could not reach the parity service. Start the backend at localhost:8080 and try again.' : error.message);
  } finally {
    button.disabled = false;
    label.textContent = original;
    button.querySelector('.button-icon').classList.remove('spin');
    button.querySelector('.button-icon').textContent = '✳';
    document.querySelector('.config-card').classList.remove('is-scanning');
    $('results').setAttribute('aria-busy', 'false');
    checkService();
  }
}
setSamples();
sourceYaml.addEventListener('input', () => syncEditor(sourceYaml, $('sourceLines'), $('sourceCount')));
targetYaml.addEventListener('input', () => syncEditor(targetYaml, $('targetLines'), $('targetCount')));
$('sourceEnv').addEventListener('change', (event) => $('sourceTitle').textContent = event.target.value);
$('targetEnv').addEventListener('change', (event) => $('targetTitle').textContent = event.target.value);
$('scanBtn').addEventListener('click', analyze);
$('resetBtn').addEventListener('click', () => { setSamples(); toast('Sample manifests restored.'); });
document.querySelectorAll('[data-copy]').forEach((button) => button.addEventListener('click', async () => {
  try { await navigator.clipboard.writeText($(button.dataset.copy).value); toast('Manifest copied to clipboard.'); }
  catch { toast('Clipboard access is unavailable in this browser.'); }
}));
checkService();
const containerEditor = $('containerYaml');
containerEditor.value = CONTAINER_SAMPLE;
function syncContainerLines() {
  const count = Math.max(1, containerEditor.value.split('\n').length);
  $('containerLines').textContent = Array.from({ length: count }, (_, i) => i + 1).join('\n');
}
syncContainerLines();
containerEditor.addEventListener('input', syncContainerLines);
$('containerSampleBtn').addEventListener('click', () => { containerEditor.value = CONTAINER_SAMPLE; syncContainerLines(); toast('Container sample restored.'); });
$('containerScanBtn').addEventListener('click', analyzeContainer);
const preflightEditor = $('preflightYaml');
preflightEditor.value = PREFLIGHT_SAMPLE;
function syncPreflightLines() {
  const count = Math.max(1, preflightEditor.value.split('\n').length);
  $('preflightLines').textContent = Array.from({ length: count }, (_, i) => i + 1).join('\n');
}
syncPreflightLines();
preflightEditor.addEventListener('input', syncPreflightLines);
$('preflightSampleBtn').addEventListener('click', () => { preflightEditor.value = PREFLIGHT_SAMPLE; syncPreflightLines(); toast('Preflight sample restored.'); });
$('preflightScanBtn').addEventListener('click', analyzePreflight);
$('reviewCode').addEventListener('input', () => $('reviewCharCount').textContent = `${$('reviewCode').value.length.toLocaleString()} characters`);
$('reviewFilePicker').addEventListener('change', async (event) => {
  const incoming = Array.from(event.target.files || []);
  if (selectedReviewFiles.length + incoming.length > 4) { toast('Add no more than 4 manual files; GitHub deployment files are fetched automatically.'); event.target.value = ''; return; }
  try {
    const parsed = await Promise.all(incoming.map(async (file) => ({ path: file.webkitRelativePath || file.name, content: await file.text() })));
    selectedReviewFiles = [...selectedReviewFiles, ...parsed];
    renderSelectedFiles();
  } catch { toast('One or more selected files could not be read.'); }
  event.target.value = '';
});
$('reviewSubmit').addEventListener('click', reviewDeployment);
$('cloudProvider').addEventListener('change', syncCloudProviderFields);
$('cloudConnectForm').addEventListener('submit', addCloudConnection);
$('refreshCloudConnections').addEventListener('click', loadCloudConnections);
syncCloudProviderFields();
loadCloudConnections();
document.querySelectorAll('.main-nav .nav-item').forEach((item) => item.addEventListener('click', () => {
  document.querySelectorAll('.main-nav .nav-item').forEach((navItem) => {
    navItem.classList.remove('active');
    navItem.removeAttribute('aria-current');
  });
  item.classList.add('active');
  item.setAttribute('aria-current', 'page');
}));
