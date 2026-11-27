const AUTH_API_URL = 'http://localhost:8080/api/auth';
fetch(`${AUTH_API_URL}/me`, { credentials: 'include' })
  .then(async (response) => {
    if (!response.ok) {
      window.location.replace('./auth.html');
      return;
    }
    const user = await response.json();
    const name = user.displayName || user.email;
    const initials = name.split(/\s+/).slice(0, 2).map((part) => part[0]).join('').toUpperCase();
    document.querySelectorAll('[data-user-name]').forEach((element) => element.textContent = name);
    document.querySelectorAll('[data-user-initials]').forEach((element) => element.textContent = initials);
    document.documentElement.classList.remove('auth-pending');
  })
  .catch(() => window.location.replace('./auth.html'));

document.getElementById('logoutBtn')?.addEventListener('click', async () => {
  const button = document.getElementById('logoutBtn');
  button.disabled = true;
  try {
    const csrfResponse = await fetch(`${AUTH_API_URL}/csrf`, { credentials: 'include' });
    const { token } = await csrfResponse.json();
    await fetch(`${AUTH_API_URL}/logout`, {
      method: 'POST', credentials: 'include',
      headers: { 'X-XSRF-TOKEN': token }
    });
  } finally {
    window.location.replace('./auth.html');
  }
});
