const AUTH_API = 'http://localhost:8080/api/auth';
const $ = (id) => document.getElementById(id);
let signupMode = false;

function setMode(isSignup) {
  signupMode = isSignup;
  $('signupTab').classList.toggle('selected', isSignup);
  $('loginTab').classList.toggle('selected', !isSignup);
  $('signupTab').setAttribute('aria-selected', String(isSignup));
  $('loginTab').setAttribute('aria-selected', String(!isSignup));
  $('nameField').classList.toggle('hidden', !isSignup);
  $('confirmField').classList.toggle('hidden', !isSignup);
  $('passwordHint').classList.toggle('hidden', !isSignup);
  $('formEyebrow').textContent = isSignup ? 'GET STARTED' : 'WELCOME BACK';
  $('formTitle').textContent = isSignup ? 'Create your account' : 'Sign in to Parity';
  $('formIntro').textContent = isSignup ? 'Start comparing environments with more confidence.' : 'Pick up where your environment checks left off.';
  $('submitLabel').textContent = isSignup ? 'Create account' : 'Sign in';
  $('password').autocomplete = isSignup ? 'new-password' : 'current-password';
  $('formError').classList.add('hidden');
}

function showError(message) {
  const error = $('formError');
  error.textContent = message;
  error.classList.remove('hidden');
}

async function getCsrfToken() {
  const response = await fetch(`${AUTH_API}/csrf`, { credentials: 'include' });
  if (!response.ok) throw new Error('Could not reach the account service. Make sure the backend is running.');
  const payload = await response.json();
  return payload.token;
}

async function postAuth(path, body) {
  const token = await getCsrfToken();
  const response = await fetch(`${AUTH_API}/${path}`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': token },
    body: JSON.stringify(body)
  });
  const payload = await response.json().catch(() => ({}));
  if (!response.ok) {
    const message = payload.detail || payload.message || payload.error || 'Something went wrong. Please try again.';
    throw new Error(message);
  }
  return payload;
}

async function submit(event) {
  event.preventDefault();
  $('formError').classList.add('hidden');
  const email = $('email').value.trim();
  const password = $('password').value;
  const name = $('displayName').value.trim();
  if (signupMode && name.length < 2) return showError('Enter your name (at least 2 characters).');
  if (!email) return showError('Enter your email address.');
  if (!password) return showError('Enter your password.');
  if (signupMode && password.length < 8) return showError('Choose a password with at least 8 characters.');
  if (signupMode && password !== $('confirmPassword').value) return showError('Those passwords do not match.');

  const button = $('authForm').querySelector('.submit-button');
  button.disabled = true;
  $('submitLabel').textContent = signupMode ? 'Creating account…' : 'Signing in…';
  try {
    if (signupMode) {
      await postAuth('signup', { displayName: name, email, password });
      await postAuth('login', { email, password });
    } else {
      await postAuth('login', { email, password });
    }
    document.documentElement.classList.remove('auth-pending');
    window.location.replace('./index.html');
  } catch (error) {
    showError(error.message);
    button.disabled = false;
    $('submitLabel').textContent = signupMode ? 'Create account' : 'Sign in';
  }
}

$('loginTab').addEventListener('click', () => setMode(false));
$('signupTab').addEventListener('click', () => setMode(true));
$('authForm').addEventListener('submit', submit);
$('togglePassword').addEventListener('click', () => {
  const input = $('password');
  const visible = input.type === 'password';
  input.type = visible ? 'text' : 'password';
  $('togglePassword').textContent = visible ? 'Hide' : 'Show';
  $('togglePassword').setAttribute('aria-label', `${visible ? 'Hide' : 'Show'} password`);
});

fetch(`${AUTH_API}/me`, { credentials: 'include' }).then((response) => {
  if (response.ok) window.location.replace('./index.html');
  else document.documentElement.classList.add('auth-ready');
}).catch(() => document.documentElement.classList.add('auth-ready'));
