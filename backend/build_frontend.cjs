const fs = require('fs');
const path = require('path');
const { execSync } = require('child_process');

const targetDir = path.resolve(__dirname, '..', 'frontend');

console.log('Target directory:', targetDir);

// Ensure directories
const dirs = [
    targetDir,
    path.join(targetDir, 'src'),
    path.join(targetDir, 'src', 'components'),
    path.join(targetDir, 'src', 'pages'),
    path.join(targetDir, 'public'),
];

dirs.forEach(d => {
    if (!fs.existsSync(d)) {
        fs.mkdirSync(d, { recursive: true });
    }
});

// 1. package.json
const packageJson = {
  "name": "envparity-frontend",
  "private": true,
  "version": "0.0.0",
  "type": "module",
  "scripts": {
    "dev": "vite",
    "build": "vite build",
    "preview": "vite preview"
  },
  "devDependencies": {
    "vite": "^6.0.0"
  }
};
fs.writeFileSync(path.join(targetDir, 'package.json'), JSON.stringify(packageJson, null, 2), 'utf8');
console.log('Created package.json');

// 2. index.html
const indexHtml = `<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta name="description" content="Environment Parity Kubernetes Delivery System - Declarative Profiles & Release-Risk Prediction">
    <title>EnvParity | Kubernetes Delivery System</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@300;400;500;600;700;800&family=JetBrains+Mono:wght@400;500;600&display=swap" rel="stylesheet">
    <link rel="icon" type="image/svg+xml" href="data:image/svg+xml,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 100 100'><text y='.9em' font-size='90'>⎈</text></svg>">
</head>
<body>
    <div id="particles-canvas"></div>
    <nav id="main-nav"></nav>
    <main id="app"></main>
    <div id="toast-container"></div>
    <script type="module" src="/src/main.js"></script>
</body>
</html>`;
fs.writeFileSync(path.join(targetDir, 'index.html'), indexHtml, 'utf8');
console.log('Created index.html');

// 3. src/style.css
const styleCss = `/* ===== CSS RESET & BASE ===== */
*, *::before, *::after { box-sizing: border-box; margin: 0; padding: 0; }

:root {
    /* Colors */
    --bg-primary: #0a0e27;
    --bg-secondary: #0f1740;
    --bg-tertiary: #151d4a;
    --surface: rgba(15, 23, 60, 0.8);
    --surface-hover: rgba(20, 30, 75, 0.9);
    --glass: rgba(15, 23, 60, 0.6);
    --glass-border: rgba(255, 255, 255, 0.08);
    --glass-border-hover: rgba(255, 255, 255, 0.15);
    
    --primary: #00d4ff;
    --primary-glow: rgba(0, 212, 255, 0.3);
    --primary-dim: rgba(0, 212, 255, 0.1);
    --secondary: #7c3aed;
    --secondary-glow: rgba(124, 58, 237, 0.3);
    --accent: #06b6d4;
    
    --success: #10b981;
    --success-glow: rgba(16, 185, 129, 0.3);
    --warning: #f59e0b;
    --warning-glow: rgba(245, 158, 11, 0.3);
    --danger: #ef4444;
    --danger-glow: rgba(239, 68, 68, 0.3);
    --info: #3b82f6;
    
    --text: #e2e8f0;
    --text-secondary: #94a3b8;
    --text-muted: #64748b;
    --text-bright: #ffffff;
    
    /* Typography */
    --font-main: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
    --font-mono: 'JetBrains Mono', 'Fira Code', monospace;
    
    /* Spacing */
    --space-xs: 4px;
    --space-sm: 8px;
    --space-md: 16px;
    --space-lg: 24px;
    --space-xl: 32px;
    --space-2xl: 48px;
    --space-3xl: 64px;
    
    /* Borders */
    --radius-sm: 8px;
    --radius-md: 12px;
    --radius-lg: 16px;
    --radius-xl: 24px;
    --radius-full: 9999px;
    
    /* Shadows */
    --shadow-sm: 0 2px 8px rgba(0, 0, 0, 0.3);
    --shadow-md: 0 4px 16px rgba(0, 0, 0, 0.4);
    --shadow-lg: 0 8px 32px rgba(0, 0, 0, 0.5);
    --shadow-glow: 0 0 20px var(--primary-glow);
    --shadow-glow-secondary: 0 0 20px var(--secondary-glow);
    
    /* Transitions */
    --transition-fast: 150ms cubic-bezier(0.4, 0, 0.2, 1);
    --transition-base: 250ms cubic-bezier(0.4, 0, 0.2, 1);
    --transition-slow: 400ms cubic-bezier(0.4, 0, 0.2, 1);
    --transition-spring: 500ms cubic-bezier(0.34, 1.56, 0.64, 1);
}

html { font-size: 16px; scroll-behavior: smooth; }

body {
    font-family: var(--font-main);
    background: var(--bg-primary);
    color: var(--text);
    line-height: 1.6;
    min-height: 100vh;
    overflow-x: hidden;
    -webkit-font-smoothing: antialiased;
    -moz-osx-font-smoothing: grayscale;
}

/* ===== PARTICLES BACKGROUND ===== */
#particles-canvas {
    position: fixed;
    top: 0; left: 0;
    width: 100%; height: 100%;
    z-index: 0;
    pointer-events: none;
}

/* ===== ANIMATED GRID BACKGROUND ===== */
body::before {
    content: '';
    position: fixed;
    top: 0; left: 0;
    width: 100%; height: 100%;
    background: 
        linear-gradient(rgba(0, 212, 255, 0.03) 1px, transparent 1px),
        linear-gradient(90deg, rgba(0, 212, 255, 0.03) 1px, transparent 1px);
    background-size: 60px 60px;
    z-index: 0;
    animation: gridPulse 8s ease-in-out infinite;
}

@keyframes gridPulse {
    0%, 100% { opacity: 0.5; }
    50% { opacity: 1; }
}

/* ===== NAVIGATION ===== */
#main-nav {
    position: fixed;
    top: 0; left: 0; right: 0;
    z-index: 1000;
    background: rgba(10, 14, 39, 0.85);
    backdrop-filter: blur(20px);
    -webkit-backdrop-filter: blur(20px);
    border-bottom: 1px solid var(--glass-border);
    padding: 0 var(--space-xl);
    transition: var(--transition-base);
}

.nav-container {
    max-width: 1400px;
    margin: 0 auto;
    display: flex;
    align-items: center;
    justify-content: space-between;
    height: 64px;
}

.nav-logo {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    font-size: 1.25rem;
    font-weight: 700;
    color: var(--text-bright);
    text-decoration: none;
    letter-spacing: -0.02em;
}

.nav-logo-icon {
    width: 32px; height: 32px;
    background: linear-gradient(135deg, var(--primary), var(--secondary));
    border-radius: var(--radius-sm);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 1.1rem;
    animation: logoSpin 20s linear infinite;
}

@keyframes logoSpin {
    from { transform: rotate(0deg); }
    to { transform: rotate(360deg); }
}

.nav-links {
    display: flex;
    align-items: center;
    gap: var(--space-xs);
    list-style: none;
}

.nav-link {
    display: flex;
    align-items: center;
    gap: var(--space-xs);
    padding: var(--space-sm) var(--space-md);
    color: var(--text-secondary);
    text-decoration: none;
    font-size: 0.875rem;
    font-weight: 500;
    border-radius: var(--radius-sm);
    transition: var(--transition-base);
    position: relative;
    white-space: nowrap;
}

.nav-link:hover {
    color: var(--primary);
    background: var(--primary-dim);
}

.nav-link.active {
    color: var(--primary);
    background: var(--primary-dim);
}

.nav-link.active::after {
    content: '';
    position: absolute;
    bottom: -1px;
    left: 50%;
    transform: translateX(-50%);
    width: 20px;
    height: 2px;
    background: var(--primary);
    border-radius: var(--radius-full);
    box-shadow: 0 0 8px var(--primary-glow);
}

.nav-mobile-toggle {
    display: none;
    background: none;
    border: none;
    color: var(--text);
    font-size: 1.5rem;
    cursor: pointer;
    padding: var(--space-sm);
}

/* ===== MAIN CONTENT ===== */
#app {
    position: relative;
    z-index: 1;
    max-width: 1400px;
    margin: 0 auto;
    padding: 88px var(--space-xl) var(--space-2xl);
    min-height: 100vh;
}

/* ===== PAGE TRANSITIONS ===== */
.page-enter {
    animation: pageEnter 0.4s cubic-bezier(0.4, 0, 0.2, 1) forwards;
}

@keyframes pageEnter {
    from { opacity: 0; transform: translateY(20px); }
    to { opacity: 1; transform: translateY(0); }
}

.page-exit {
    animation: pageExit 0.2s cubic-bezier(0.4, 0, 0.2, 1) forwards;
}

@keyframes pageExit {
    from { opacity: 1; transform: translateY(0); }
    to { opacity: 0; transform: translateY(-10px); }
}

/* ===== GLASS CARD ===== */
.card {
    background: var(--glass);
    backdrop-filter: blur(20px);
    -webkit-backdrop-filter: blur(20px);
    border: 1px solid var(--glass-border);
    border-radius: var(--radius-lg);
    padding: var(--space-lg);
    transition: var(--transition-base);
}

.card:hover {
    border-color: var(--glass-border-hover);
    transform: translateY(-2px);
    box-shadow: var(--shadow-md);
}

.card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: var(--space-lg);
}

.card-title {
    font-size: 1.125rem;
    font-weight: 600;
    color: var(--text-bright);
    display: flex;
    align-items: center;
    gap: var(--space-sm);
}

/* ===== STAT CARDS ===== */
.stat-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
    gap: var(--space-lg);
    margin-bottom: var(--space-xl);
}

.stat-card {
    background: var(--glass);
    backdrop-filter: blur(20px);
    border: 1px solid var(--glass-border);
    border-radius: var(--radius-lg);
    padding: var(--space-lg);
    position: relative;
    overflow: hidden;
    transition: var(--transition-base);
}

.stat-card:hover {
    border-color: var(--glass-border-hover);
    transform: translateY(-4px);
    box-shadow: var(--shadow-lg);
}

.stat-card::before {
    content: '';
    position: absolute;
    top: 0; left: 0; right: 0;
    height: 3px;
    background: linear-gradient(90deg, var(--primary), var(--secondary));
    opacity: 0;
    transition: var(--transition-base);
}

.stat-card:hover::before {
    opacity: 1;
}

.stat-icon {
    width: 48px; height: 48px;
    border-radius: var(--radius-md);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 1.5rem;
    margin-bottom: var(--space-md);
}

.stat-icon.blue { background: var(--primary-dim); color: var(--primary); }
.stat-icon.violet { background: rgba(124, 58, 237, 0.1); color: var(--secondary); }
.stat-icon.green { background: rgba(16, 185, 129, 0.1); color: var(--success); }
.stat-icon.red { background: rgba(239, 68, 68, 0.1); color: var(--danger); }
.stat-icon.amber { background: rgba(245, 158, 11, 0.1); color: var(--warning); }

.stat-value {
    font-size: 2rem;
    font-weight: 800;
    color: var(--text-bright);
    letter-spacing: -0.02em;
    font-variant-numeric: tabular-nums;
}

.stat-label {
    font-size: 0.875rem;
    color: var(--text-secondary);
    margin-top: var(--space-xs);
}

/* ===== ANIMATED COUNTER ===== */
@keyframes countUp {
    from { opacity: 0; transform: translateY(10px); }
    to { opacity: 1; transform: translateY(0); }
}

.count-up {
    animation: countUp 0.6s cubic-bezier(0.4, 0, 0.2, 1) forwards;
}

/* ===== BUTTONS ===== */
.btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: var(--space-sm);
    padding: 10px 20px;
    font-family: var(--font-main);
    font-size: 0.875rem;
    font-weight: 600;
    border: none;
    border-radius: var(--radius-sm);
    cursor: pointer;
    transition: var(--transition-base);
    text-decoration: none;
    white-space: nowrap;
    position: relative;
    overflow: hidden;
}

.btn::after {
    content: '';
    position: absolute;
    inset: 0;
    background: linear-gradient(135deg, rgba(255,255,255,0.1), transparent);
    opacity: 0;
    transition: var(--transition-fast);
}

.btn:hover::after { opacity: 1; }

.btn-primary {
    background: linear-gradient(135deg, var(--primary), #0099cc);
    color: var(--bg-primary);
    box-shadow: 0 4px 16px var(--primary-glow);
}

.btn-primary:hover {
    transform: translateY(-2px);
    box-shadow: 0 6px 24px var(--primary-glow);
}

.btn-secondary {
    background: var(--glass);
    color: var(--text);
    border: 1px solid var(--glass-border);
}

.btn-secondary:hover {
    border-color: var(--primary);
    color: var(--primary);
}

.btn-danger {
    background: linear-gradient(135deg, var(--danger), #dc2626);
    color: white;
    box-shadow: 0 4px 16px var(--danger-glow);
}

.btn-sm { padding: 6px 14px; font-size: 0.8rem; }
.btn-lg { padding: 14px 28px; font-size: 1rem; }

.btn-icon {
    width: 40px; height: 40px;
    padding: 0;
    border-radius: var(--radius-sm);
}

/* ===== BADGES ===== */
.badge {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    padding: 4px 10px;
    font-size: 0.75rem;
    font-weight: 600;
    border-radius: var(--radius-full);
    text-transform: uppercase;
    letter-spacing: 0.05em;
}

.badge-high, .badge-danger, .badge-unstable {
    background: rgba(239, 68, 68, 0.15);
    color: var(--danger);
    border: 1px solid rgba(239, 68, 68, 0.3);
}

.badge-medium, .badge-warning, .badge-at-risk {
    background: rgba(245, 158, 11, 0.15);
    color: var(--warning);
    border: 1px solid rgba(245, 158, 11, 0.3);
}

.badge-low, .badge-success, .badge-stable {
    background: rgba(16, 185, 129, 0.15);
    color: var(--success);
    border: 1px solid rgba(16, 185, 129, 0.3);
}

.badge-none, .badge-info {
    background: rgba(59, 130, 246, 0.15);
    color: var(--info);
    border: 1px solid rgba(59, 130, 246, 0.3);
}

.badge-moderate {
    background: rgba(0, 212, 255, 0.15);
    color: var(--primary);
    border: 1px solid rgba(0, 212, 255, 0.3);
}

/* ===== PULSE DOT ===== */
.pulse-dot {
    width: 8px; height: 8px;
    border-radius: 50%;
    display: inline-block;
    position: relative;
}

.pulse-dot::after {
    content: '';
    position: absolute;
    inset: -3px;
    border-radius: 50%;
    animation: pulse 2s ease-in-out infinite;
}

.pulse-dot.green { background: var(--success); }
.pulse-dot.green::after { border: 2px solid var(--success); }
.pulse-dot.red { background: var(--danger); }
.pulse-dot.red::after { border: 2px solid var(--danger); }
.pulse-dot.amber { background: var(--warning); }
.pulse-dot.amber::after { border: 2px solid var(--warning); }

@keyframes pulse {
    0%, 100% { opacity: 0; transform: scale(1); }
    50% { opacity: 0.5; transform: scale(1.5); }
}

/* ===== FORMS ===== */
.form-group {
    margin-bottom: var(--space-lg);
}

.form-label {
    display: block;
    font-size: 0.875rem;
    font-weight: 500;
    color: var(--text-secondary);
    margin-bottom: var(--space-sm);
}

.form-input, .form-select, .form-textarea {
    width: 100%;
    padding: 10px 14px;
    font-family: var(--font-main);
    font-size: 0.875rem;
    color: var(--text);
    background: rgba(10, 14, 39, 0.6);
    border: 1px solid var(--glass-border);
    border-radius: var(--radius-sm);
    transition: var(--transition-base);
    outline: none;
}

.form-input:focus, .form-select:focus, .form-textarea:focus {
    border-color: var(--primary);
    box-shadow: 0 0 0 3px var(--primary-dim);
}

.form-textarea {
    font-family: var(--font-mono);
    font-size: 0.8rem;
    line-height: 1.5;
    resize: vertical;
    min-height: 200px;
}

.form-row {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--space-lg);
}

/* ===== TABLES ===== */
.table-container {
    overflow-x: auto;
    border-radius: var(--radius-lg);
    border: 1px solid var(--glass-border);
}

.data-table {
    width: 100%;
    border-collapse: collapse;
    font-size: 0.875rem;
}

.data-table th {
    padding: 12px 16px;
    text-align: left;
    font-weight: 600;
    color: var(--text-secondary);
    background: rgba(15, 23, 60, 0.5);
    border-bottom: 1px solid var(--glass-border);
    white-space: nowrap;
    font-size: 0.8rem;
    text-transform: uppercase;
    letter-spacing: 0.05em;
}

.data-table td {
    padding: 12px 16px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.04);
    transition: var(--transition-fast);
}

.data-table tr:hover td {
    background: rgba(0, 212, 255, 0.03);
}

.data-table tr:last-child td {
    border-bottom: none;
}

/* ===== SECTION HEADERS ===== */
.section-header {
    margin-bottom: var(--space-xl);
}

.section-title {
    font-size: 1.75rem;
    font-weight: 800;
    color: var(--text-bright);
    letter-spacing: -0.03em;
    margin-bottom: var(--space-sm);
    display: flex;
    align-items: center;
    gap: var(--space-md);
}

.section-title .icon {
    font-size: 1.5rem;
}

.section-subtitle {
    font-size: 0.95rem;
    color: var(--text-secondary);
    max-width: 600px;
}

/* ===== LOADING STATES ===== */
.skeleton {
    background: linear-gradient(90deg, var(--bg-secondary) 25%, var(--bg-tertiary) 50%, var(--bg-secondary) 75%);
    background-size: 200% 100%;
    animation: shimmer 1.5s infinite;
    border-radius: var(--radius-sm);
}

@keyframes shimmer {
    0% { background-position: 200% 0; }
    100% { background-position: -200% 0; }
}

.spinner {
    width: 24px; height: 24px;
    border: 3px solid var(--glass-border);
    border-top-color: var(--primary);
    border-radius: 50%;
    animation: spin 0.8s linear infinite;
}

@keyframes spin {
    to { transform: rotate(360deg); }
}

.loading-overlay {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: var(--space-md);
    padding: var(--space-3xl);
    color: var(--text-secondary);
}

/* ===== RISK GAUGE ===== */
.gauge-container {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--space-md);
}

.gauge-svg {
    width: 200px;
    height: 120px;
    overflow: visible;
}

.gauge-bg {
    fill: none;
    stroke: var(--bg-tertiary);
    stroke-width: 12;
    stroke-linecap: round;
}

.gauge-fill {
    fill: none;
    stroke-width: 12;
    stroke-linecap: round;
    transition: stroke-dashoffset 1.5s cubic-bezier(0.4, 0, 0.2, 1),
                stroke 0.5s ease;
    filter: drop-shadow(0 0 6px currentColor);
}

.gauge-value {
    font-size: 2rem;
    font-weight: 800;
    fill: var(--text-bright);
    text-anchor: middle;
    font-family: var(--font-main);
}

.gauge-label {
    font-size: 0.75rem;
    fill: var(--text-secondary);
    text-anchor: middle;
    text-transform: uppercase;
    letter-spacing: 0.1em;
    font-family: var(--font-main);
}

/* ===== FINDINGS LIST ===== */
.finding-item {
    display: flex;
    align-items: flex-start;
    gap: var(--space-md);
    padding: var(--space-md);
    border-radius: var(--radius-md);
    border: 1px solid var(--glass-border);
    margin-bottom: var(--space-sm);
    transition: var(--transition-base);
    animation: slideIn 0.3s ease forwards;
    opacity: 0;
}

.finding-item:hover {
    border-color: var(--glass-border-hover);
    background: rgba(255, 255, 255, 0.02);
}

@keyframes slideIn {
    from { opacity: 0; transform: translateX(-10px); }
    to { opacity: 1; transform: translateX(0); }
}

.finding-severity {
    width: 4px;
    border-radius: var(--radius-full);
    align-self: stretch;
    min-height: 40px;
    flex-shrink: 0;
}

.finding-severity.high { background: var(--danger); box-shadow: 0 0 8px var(--danger-glow); }
.finding-severity.medium { background: var(--warning); box-shadow: 0 0 8px var(--warning-glow); }
.finding-severity.low { background: var(--success); box-shadow: 0 0 8px var(--success-glow); }

.finding-content {
    flex: 1;
}

.finding-title {
    font-weight: 600;
    font-size: 0.875rem;
    color: var(--text-bright);
    margin-bottom: 4px;
}

.finding-message {
    font-size: 0.8rem;
    color: var(--text-secondary);
    margin-bottom: 4px;
}

.finding-recommendation {
    font-size: 0.8rem;
    color: var(--primary);
    font-style: italic;
}

/* ===== TOAST NOTIFICATIONS ===== */
#toast-container {
    position: fixed;
    top: 80px;
    right: 20px;
    z-index: 2000;
    display: flex;
    flex-direction: column;
    gap: var(--space-sm);
}

.toast {
    display: flex;
    align-items: center;
    gap: var(--space-md);
    padding: var(--space-md) var(--space-lg);
    background: var(--glass);
    backdrop-filter: blur(20px);
    border: 1px solid var(--glass-border);
    border-radius: var(--radius-md);
    min-width: 320px;
    max-width: 480px;
    box-shadow: var(--shadow-lg);
    animation: toastIn 0.4s var(--transition-spring) forwards;
    font-size: 0.875rem;
}

.toast.removing {
    animation: toastOut 0.3s ease forwards;
}

.toast-success { border-left: 3px solid var(--success); }
.toast-error { border-left: 3px solid var(--danger); }
.toast-warning { border-left: 3px solid var(--warning); }
.toast-info { border-left: 3px solid var(--primary); }

@keyframes toastIn {
    from { opacity: 0; transform: translateX(100px) scale(0.9); }
    to { opacity: 1; transform: translateX(0) scale(1); }
}

@keyframes toastOut {
    to { opacity: 0; transform: translateX(100px) scale(0.9); }
}

/* ===== PROGRESS BAR ===== */
.progress-bar {
    height: 6px;
    background: var(--bg-tertiary);
    border-radius: var(--radius-full);
    overflow: hidden;
    position: relative;
}

.progress-fill {
    height: 100%;
    border-radius: var(--radius-full);
    transition: width 1s cubic-bezier(0.4, 0, 0.2, 1);
    position: relative;
}

.progress-fill::after {
    content: '';
    position: absolute;
    inset: 0;
    background: linear-gradient(90deg, transparent, rgba(255,255,255,0.3), transparent);
    animation: progressShine 2s infinite;
}

@keyframes progressShine {
    from { transform: translateX(-100%); }
    to { transform: translateX(100%); }
}

/* ===== YAML EDITOR ===== */
.yaml-editor {
    position: relative;
    border-radius: var(--radius-md);
    overflow: hidden;
    border: 1px solid var(--glass-border);
}

.yaml-editor-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: var(--space-sm) var(--space-md);
    background: rgba(15, 23, 60, 0.8);
    border-bottom: 1px solid var(--glass-border);
    font-size: 0.8rem;
    color: var(--text-secondary);
}

.yaml-editor textarea {
    width: 100%;
    min-height: 300px;
    padding: var(--space-md);
    font-family: var(--font-mono);
    font-size: 0.8rem;
    line-height: 1.6;
    color: var(--text);
    background: rgba(10, 14, 39, 0.9);
    border: none;
    resize: vertical;
    outline: none;
}

.yaml-editors-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: var(--space-lg);
}

/* ===== EMPTY STATE ===== */
.empty-state {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: var(--space-3xl);
    text-align: center;
    color: var(--text-secondary);
}

.empty-state-icon {
    font-size: 3rem;
    margin-bottom: var(--space-lg);
    opacity: 0.5;
}

.empty-state-title {
    font-size: 1.25rem;
    font-weight: 600;
    color: var(--text);
    margin-bottom: var(--space-sm);
}

/* ===== QUICK ACTIONS GRID ===== */
.actions-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
    gap: var(--space-lg);
}

.action-card {
    background: var(--glass);
    backdrop-filter: blur(20px);
    border: 1px solid var(--glass-border);
    border-radius: var(--radius-lg);
    padding: var(--space-xl);
    cursor: pointer;
    transition: var(--transition-base);
    position: relative;
    overflow: hidden;
    text-decoration: none;
    color: inherit;
}

.action-card::before {
    content: '';
    position: absolute;
    top: 0; left: 0;
    width: 100%; height: 100%;
    background: linear-gradient(135deg, transparent 60%, var(--primary-dim));
    opacity: 0;
    transition: var(--transition-base);
}

.action-card:hover {
    transform: translateY(-4px);
    border-color: var(--primary);
    box-shadow: 0 8px 32px var(--primary-glow);
}

.action-card:hover::before {
    opacity: 1;
}

.action-card-icon {
    width: 56px; height: 56px;
    border-radius: var(--radius-md);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 1.75rem;
    margin-bottom: var(--space-md);
    transition: var(--transition-base);
}

.action-card:hover .action-card-icon {
    transform: scale(1.1);
}

.action-card-title {
    font-size: 1.1rem;
    font-weight: 700;
    color: var(--text-bright);
    margin-bottom: var(--space-xs);
}

.action-card-desc {
    font-size: 0.85rem;
    color: var(--text-secondary);
    line-height: 1.5;
}

/* ===== FILTER CHIPS ===== */
.filter-chips {
    display: flex;
    gap: var(--space-sm);
    flex-wrap: wrap;
    margin-bottom: var(--space-lg);
}

.filter-chip {
    padding: 6px 14px;
    font-size: 0.8rem;
    font-weight: 500;
    border-radius: var(--radius-full);
    border: 1px solid var(--glass-border);
    background: transparent;
    color: var(--text-secondary);
    cursor: pointer;
    transition: var(--transition-base);
    font-family: var(--font-main);
}

.filter-chip:hover { border-color: var(--primary); color: var(--primary); }
.filter-chip.active { background: var(--primary-dim); border-color: var(--primary); color: var(--primary); }

/* ===== WARNING BANNER ===== */
.warning-banner {
    display: flex;
    align-items: flex-start;
    gap: var(--space-md);
    padding: var(--space-md) var(--space-lg);
    background: rgba(245, 158, 11, 0.08);
    border: 1px solid rgba(245, 158, 11, 0.2);
    border-radius: var(--radius-md);
    margin-bottom: var(--space-lg);
    font-size: 0.85rem;
    color: var(--warning);
}

.warning-banner-icon {
    font-size: 1.25rem;
    flex-shrink: 0;
}

/* ===== PROPOSAL TEXT ===== */
.proposal-text {
    font-family: var(--font-main);
    font-size: 0.9rem;
    line-height: 1.8;
    color: var(--text);
    white-space: pre-wrap;
    padding: var(--space-lg);
    background: rgba(10, 14, 39, 0.5);
    border-radius: var(--radius-md);
    border: 1px solid var(--glass-border);
}

.proposal-text h1, .proposal-text h2, .proposal-text h3, .proposal-text h4 {
    color: var(--primary);
    margin-top: var(--space-lg);
    margin-bottom: var(--space-sm);
}

/* ===== KEY-VALUE EDITOR ===== */
.kv-editor {
    display: flex;
    flex-direction: column;
    gap: var(--space-sm);
}

.kv-row {
    display: flex;
    gap: var(--space-sm);
    align-items: center;
    animation: slideIn 0.2s ease forwards;
}

.kv-row input {
    flex: 1;
    padding: 8px 12px;
    font-family: var(--font-mono);
    font-size: 0.8rem;
    color: var(--text);
    background: rgba(10, 14, 39, 0.6);
    border: 1px solid var(--glass-border);
    border-radius: var(--radius-sm);
    outline: none;
    transition: var(--transition-base);
}

.kv-row input:focus {
    border-color: var(--primary);
    box-shadow: 0 0 0 2px var(--primary-dim);
}

.kv-remove {
    width: 32px; height: 32px;
    display: flex;
    align-items: center;
    justify-content: center;
    background: rgba(239, 68, 68, 0.1);
    color: var(--danger);
    border: 1px solid rgba(239, 68, 68, 0.2);
    border-radius: var(--radius-sm);
    cursor: pointer;
    transition: var(--transition-base);
    font-size: 1rem;
}

.kv-remove:hover {
    background: rgba(239, 68, 68, 0.2);
}

/* ===== CONTAINER SUMMARY ===== */
.summary-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
    gap: var(--space-md);
}

.summary-item {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    padding: var(--space-md);
    background: rgba(10, 14, 39, 0.4);
    border-radius: var(--radius-sm);
    border: 1px solid var(--glass-border);
}

.summary-check {
    width: 24px; height: 24px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 0.75rem;
    flex-shrink: 0;
}

.summary-check.pass {
    background: rgba(16, 185, 129, 0.15);
    color: var(--success);
    border: 1px solid rgba(16, 185, 129, 0.3);
}

.summary-check.fail {
    background: rgba(239, 68, 68, 0.15);
    color: var(--danger);
    border: 1px solid rgba(239, 68, 68, 0.3);
}

.summary-label {
    font-size: 0.8rem;
    color: var(--text-secondary);
}

/* ===== TRAFFIC STABILITY METER ===== */
.stability-meter {
    height: 12px;
    background: var(--bg-tertiary);
    border-radius: var(--radius-full);
    overflow: hidden;
    position: relative;
}

.stability-fill {
    height: 100%;
    border-radius: var(--radius-full);
    transition: width 1.5s cubic-bezier(0.4, 0, 0.2, 1);
    background: linear-gradient(90deg, var(--danger), var(--warning), var(--success));
}

/* ===== RESPONSIVE ===== */
@media (max-width: 768px) {
    .nav-links { display: none; }
    .nav-mobile-toggle { display: block; }
    .nav-links.open {
        display: flex;
        flex-direction: column;
        position: absolute;
        top: 64px;
        left: 0; right: 0;
        background: rgba(10, 14, 39, 0.95);
        backdrop-filter: blur(20px);
        padding: var(--space-md);
        border-bottom: 1px solid var(--glass-border);
    }
    .form-row { grid-template-columns: 1fr; }
    .yaml-editors-grid { grid-template-columns: 1fr; }
    .stat-grid { grid-template-columns: 1fr 1fr; }
    #app { padding: 80px var(--space-md) var(--space-xl); }
    .section-title { font-size: 1.5rem; }
}

@media (max-width: 480px) {
    .stat-grid { grid-template-columns: 1fr; }
    .actions-grid { grid-template-columns: 1fr; }
}

/* ===== STAGGER ANIMATION DELAYS ===== */
.stagger-1 { animation-delay: 0.05s; }
.stagger-2 { animation-delay: 0.1s; }
.stagger-3 { animation-delay: 0.15s; }
.stagger-4 { animation-delay: 0.2s; }
.stagger-5 { animation-delay: 0.25s; }
.stagger-6 { animation-delay: 0.3s; }
.stagger-7 { animation-delay: 0.35s; }
.stagger-8 { animation-delay: 0.4s; }

/* ===== TYPING ANIMATION ===== */
.typing-indicator {
    display: inline-flex;
    gap: 4px;
    padding: var(--space-md);
}

.typing-dot {
    width: 8px; height: 8px;
    border-radius: 50%;
    background: var(--primary);
    animation: typingBounce 1.4s ease-in-out infinite;
}

.typing-dot:nth-child(2) { animation-delay: 0.2s; }
.typing-dot:nth-child(3) { animation-delay: 0.4s; }

@keyframes typingBounce {
    0%, 60%, 100% { transform: translateY(0); opacity: 0.4; }
    30% { transform: translateY(-8px); opacity: 1; }
}

/* ===== GLOW TEXT ===== */
.glow-text {
    background: linear-gradient(135deg, var(--primary), var(--secondary));
    -webkit-background-clip: text;
    -webkit-text-fill-color: transparent;
    background-clip: text;
}

/* ===== HERO SECTION ===== */
.hero {
    text-align: center;
    padding: var(--space-2xl) 0;
    margin-bottom: var(--space-xl);
}

.hero-title {
    font-size: 2.5rem;
    font-weight: 800;
    letter-spacing: -0.04em;
    margin-bottom: var(--space-md);
    line-height: 1.2;
}

.hero-subtitle {
    font-size: 1.1rem;
    color: var(--text-secondary);
    max-width: 600px;
    margin: 0 auto;
}

/* ===== RIPPLE EFFECT ===== */
.ripple {
    position: relative;
    overflow: hidden;
}

.ripple-wave {
    position: absolute;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.15);
    transform: scale(0);
    animation: rippleEffect 0.6s ease-out;
    pointer-events: none;
}

@keyframes rippleEffect {
    to { transform: scale(4); opacity: 0; }
}

/* ===== SCROLLBAR ===== */
::-webkit-scrollbar { width: 6px; height: 6px; }
::-webkit-scrollbar-track { background: transparent; }
::-webkit-scrollbar-thumb { background: var(--glass-border); border-radius: var(--radius-full); }
::-webkit-scrollbar-thumb:hover { background: var(--text-muted); }
`;
fs.writeFileSync(path.join(targetDir, 'src', 'style.css'), styleCss, 'utf8');
console.log('Created src/style.css');

// 4. src/main.js
const mainJs = `import './style.css';
import { initParticles } from './components/particles.js';
import { renderNavbar, setActiveLink } from './components/navbar.js';
import { renderDashboard } from './pages/dashboard.js';
import { renderScanner } from './pages/scanner.js';
import { renderKubernetes } from './pages/kubernetes.js';
import { renderRisk } from './pages/risk.js';
import { renderRepair } from './pages/repair.js';
import { renderHistory } from './pages/history.js';
import { renderContainerRisk } from './pages/containerRisk.js';
import { renderTraffic } from './pages/traffic.js';

const routes = {
    '/': renderDashboard,
    '/scanner': renderScanner,
    '/kubernetes': renderKubernetes,
    '/risk': renderRisk,
    '/repair': renderRepair,
    '/history': renderHistory,
    '/container-risk': renderContainerRisk,
    '/traffic': renderTraffic,
};

function getPath() {
    return window.location.hash.slice(1) || '/';
}

async function navigate() {
    const app = document.getElementById('app');
    const path = getPath();
    const render = routes[path] || routes['/'];
    
    // Page exit animation
    app.classList.add('page-exit');
    await new Promise(r => setTimeout(r, 200));
    
    app.classList.remove('page-exit');
    app.innerHTML = '';
    
    // Render new page
    await render(app);
    
    // Page enter animation
    app.classList.add('page-enter');
    setTimeout(() => app.classList.remove('page-enter'), 400);
    
    setActiveLink(path);
}

// Initialize
renderNavbar();
initParticles();
window.addEventListener('hashchange', navigate);
navigate();

// Export navigate for programmatic use
window.navigateTo = (path) => {
    window.location.hash = path;
};
`;
fs.writeFileSync(path.join(targetDir, 'src', 'main.js'), mainJs, 'utf8');
console.log('Created src/main.js');

// 5. src/api.js
const apiJs = `const API_BASE = 'http://localhost:8080/api';

async function request(method, path, body = null) {
    const options = {
        method,
        headers: { 'Content-Type': 'application/json' },
    };
    if (body) options.body = JSON.stringify(body);
    
    const response = await fetch(\`\${API_BASE}\${path}\`, options);
    
    if (!response.ok) {
        const error = await response.json().catch(() => ({ error: 'Request failed' }));
        throw new Error(error.error || \`HTTP \${response.status}\`);
    }
    
    return response.json();
}

export const api = {
    // Health
    health: () => request('GET', '/health'),
    
    // Scans
    submitScan: (data) => request('POST', '/scans', data),
    listScans: () => request('GET', '/scans'),
    getScan: (id) => request('GET', \`/scans/\${id}\`),
    getRepairProposal: (scanId) => request('POST', \`/scans/\${scanId}/repair-proposal\`),
    
    // Kubernetes
    compareParity: (data) => request('POST', '/kubernetes/parity', data),
    kubernetesRepair: (data) => request('POST', '/kubernetes/repair-proposal', data),
    
    // Container Risk
    analyzeContainerRisk: (data) => request('POST', '/container-risk/analyze', data),
    
    // Traffic Stability
    analyzeTraffic: (data) => request('POST', '/traffic/analyze', data),
};
`;
fs.writeFileSync(path.join(targetDir, 'src', 'api.js'), apiJs, 'utf8');
console.log('Created src/api.js');

// 6. src/components/particles.js
const particlesJs = `export function initParticles() {
    const canvas = document.getElementById('particles-canvas');
    if (!canvas) return;
    
    const cvs = document.createElement('canvas');
    cvs.style.cssText = 'width:100%;height:100%;';
    canvas.appendChild(cvs);
    
    const ctx = cvs.getContext('2d');
    let particles = [];
    let w, h;
    
    function resize() {
        w = cvs.width = window.innerWidth;
        h = cvs.height = window.innerHeight;
    }
    
    function createParticle() {
        return {
            x: Math.random() * w,
            y: Math.random() * h,
            vx: (Math.random() - 0.5) * 0.3,
            vy: (Math.random() - 0.5) * 0.3,
            size: Math.random() * 2 + 0.5,
            opacity: Math.random() * 0.5 + 0.1,
            color: Math.random() > 0.7 ? '#7c3aed' : '#00d4ff',
        };
    }
    
    function init() {
        resize();
        particles = Array.from({ length: 60 }, createParticle);
    }
    
    function draw() {
        ctx.clearRect(0, 0, w, h);
        
        particles.forEach((p, i) => {
            p.x += p.vx;
            p.y += p.vy;
            
            if (p.x < 0) p.x = w;
            if (p.x > w) p.x = 0;
            if (p.y < 0) p.y = h;
            if (p.y > h) p.y = 0;
            
            ctx.beginPath();
            ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2);
            ctx.fillStyle = p.color;
            ctx.globalAlpha = p.opacity;
            ctx.fill();
            
            // Draw connections
            particles.slice(i + 1).forEach(p2 => {
                const dx = p.x - p2.x;
                const dy = p.y - p2.y;
                const dist = Math.sqrt(dx * dx + dy * dy);
                
                if (dist < 150) {
                    ctx.beginPath();
                    ctx.moveTo(p.x, p.y);
                    ctx.lineTo(p2.x, p2.y);
                    ctx.strokeStyle = p.color;
                    ctx.globalAlpha = (1 - dist / 150) * 0.15;
                    ctx.lineWidth = 0.5;
                    ctx.stroke();
                }
            });
        });
        
        ctx.globalAlpha = 1;
        requestAnimationFrame(draw);
    }
    
    window.addEventListener('resize', resize);
    init();
    draw();
}
`;
fs.writeFileSync(path.join(targetDir, 'src', 'components', 'particles.js'), particlesJs, 'utf8');
console.log('Created src/components/particles.js');

// 7. src/components/navbar.js
const navbarJs = `const navItems = [
    { path: '/', label: 'Dashboard', icon: '📊' },
    { path: '/scanner', label: 'Config Scanner', icon: '🔍' },
    { path: '/kubernetes', label: 'K8s Comparator', icon: '⎈' },
    { path: '/container-risk', label: 'Container Risk', icon: '🐳' },
    { path: '/traffic', label: 'Traffic Stability', icon: '📡' },
    { path: '/risk', label: 'Risk Predictor', icon: '⚡' },
    { path: '/repair', label: 'AI Repair', icon: '🤖' },
    { path: '/history', label: 'History', icon: '📋' },
];

export function renderNavbar() {
    const nav = document.getElementById('main-nav');
    nav.innerHTML = \`
        <div class="nav-container">
            <a href="#/" class="nav-logo">
                <span class="nav-logo-icon">⎈</span>
                <span>Env<span class="glow-text">Parity</span></span>
            </a>
            <ul class="nav-links" id="nav-links">
                \${navItems.map(item => \`
                    <li>
                        <a href="#\${item.path}" class="nav-link" data-path="\${item.path}">
                            <span>\${item.icon}</span>
                            <span>\${item.label}</span>
                        </a>
                    </li>
                \`).join('')}
            </ul>
            <button class="nav-mobile-toggle" id="nav-toggle" aria-label="Toggle navigation">☰</button>
        </div>
    \`;
    
    document.getElementById('nav-toggle')?.addEventListener('click', () => {
        document.getElementById('nav-links')?.classList.toggle('open');
    });
}

export function setActiveLink(path) {
    document.querySelectorAll('.nav-link').forEach(link => {
        link.classList.toggle('active', link.dataset.path === path);
    });
    // Close mobile nav
    document.getElementById('nav-links')?.classList.remove('open');
}
`;
fs.writeFileSync(path.join(targetDir, 'src', 'components', 'navbar.js'), navbarJs, 'utf8');
console.log('Created src/components/navbar.js');

// 8. src/components/gauge.js
const gaugeJs = `export function createGauge(value, max = 100, size = 200) {
    const percentage = Math.min(value / max, 1);
    const radius = 80;
    const circumference = Math.PI * radius;
    const offset = circumference * (1 - percentage);
    
    let color;
    if (value >= 60) color = '#ef4444';
    else if (value >= 30) color = '#f59e0b';
    else if (value > 0) color = '#10b981';
    else color = '#3b82f6';
    
    return \`
        <div class="gauge-container">
            <svg class="gauge-svg" viewBox="0 0 200 120">
                <path class="gauge-bg" d="M 20 100 A 80 80 0 0 1 180 100" />
                <path class="gauge-fill" 
                    d="M 20 100 A 80 80 0 0 1 180 100" 
                    stroke="\${color}"
                    stroke-dasharray="\${circumference}" 
                    stroke-dashoffset="\${offset}"
                    style="transition: stroke-dashoffset 1.5s cubic-bezier(0.4, 0, 0.2, 1);" />
                <text class="gauge-value" x="100" y="90">\${value}</text>
                <text class="gauge-label" x="100" y="115">RISK SCORE</text>
            </svg>
        </div>
    \`;
}

export function createStabilityGauge(value, max = 100, size = 200) {
    const percentage = Math.min(value / max, 1);
    const radius = 80;
    const circumference = Math.PI * radius;
    const offset = circumference * (1 - percentage);
    
    let color;
    if (value >= 80) color = '#10b981';
    else if (value >= 60) color = '#00d4ff';
    else if (value >= 40) color = '#f59e0b';
    else color = '#ef4444';
    
    return \`
        <div class="gauge-container">
            <svg class="gauge-svg" viewBox="0 0 200 120">
                <path class="gauge-bg" d="M 20 100 A 80 80 0 0 1 180 100" />
                <path class="gauge-fill" 
                    d="M 20 100 A 80 80 0 0 1 180 100" 
                    stroke="\${color}"
                    stroke-dasharray="\${circumference}" 
                    stroke-dashoffset="\${offset}"
                    style="transition: stroke-dashoffset 1.5s cubic-bezier(0.4, 0, 0.2, 1);" />
                <text class="gauge-value" x="100" y="90">\${value}</text>
                <text class="gauge-label" x="100" y="115">STABILITY</text>
            </svg>
        </div>
    \`;
}
`;
fs.writeFileSync(path.join(targetDir, 'src', 'components', 'gauge.js'), gaugeJs, 'utf8');
console.log('Created src/components/gauge.js');

// 9. src/components/toast.js
const toastJs = `export function showToast(message, type = 'info', duration = 4000) {
    const container = document.getElementById('toast-container');
    const toast = document.createElement('div');
    toast.className = \`toast toast-\${type}\`;
    
    const icons = { success: '✓', error: '✕', warning: '⚠', info: 'ℹ' };
    toast.innerHTML = \`
        <span style="font-size:1.1rem;">\${icons[type] || icons.info}</span>
        <span>\${message}</span>
    \`;
    
    container.appendChild(toast);
    
    setTimeout(() => {
        toast.classList.add('removing');
        setTimeout(() => toast.remove(), 300);
    }, duration);
}
`;
fs.writeFileSync(path.join(targetDir, 'src', 'components', 'toast.js'), toastJs, 'utf8');
console.log('Created src/components/toast.js');

// Page stubs so main.js imports don't fail before page implementations arrive
const pages = [
    { file: 'dashboard.js', name: 'renderDashboard' },
    { file: 'scanner.js', name: 'renderScanner' },
    { file: 'kubernetes.js', name: 'renderKubernetes' },
    { file: 'risk.js', name: 'renderRisk' },
    { file: 'repair.js', name: 'renderRepair' },
    { file: 'history.js', name: 'renderHistory' },
    { file: 'containerRisk.js', name: 'renderContainerRisk' },
    { file: 'traffic.js', name: 'renderTraffic' },
];

pages.forEach(p => {
    const pagePath = path.join(targetDir, 'src', 'pages', p.file);
    if (!fs.existsSync(pagePath)) {
        const stubContent = `export async function \${p.name}(app) {
    app.innerHTML = \`
        <div class="hero">
            <h1 class="hero-title glow-text">\${p.name.replace('render', '')}</h1>
            <p class="hero-subtitle">Loading module...</p>
        </div>
    \`;
}
`;
        fs.writeFileSync(pagePath, stubContent, 'utf8');
        console.log(\`Created page stub: \${p.file}\`);
    }
});

// Run npm install
console.log('Running npm install in frontend directory...');
try {
    execSync('npm install', { cwd: targetDir, stdio: 'inherit' });
    console.log('npm install completed successfully.');
} catch (e) {
    console.warn('npm install encountered an error, will check status:', e.message);
}

console.log('ALL FOUNDATIONAL FRONTEND FILES CREATED SUCCESSFULLY!');
