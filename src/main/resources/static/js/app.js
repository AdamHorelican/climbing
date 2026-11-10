// Shared helpers for every logged-in page.

// Spring Security puts the CSRF token in the XSRF-TOKEN cookie; every POST must send it back as a header.
function csrfToken() {
  var match = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/);
  return match ? decodeURIComponent(match[1]) : '';
}

// fetch wrapper for the JSON API. Resolves with the Response for every HTTP status (the caller decides what a
// 4xx means); rejects only when the network fails. A 401 means the session is gone (e.g. the user was
// deactivated), so the browser goes to the login page.
async function api(method, url, body, extraHeaders) {
  var headers = Object.assign({ 'Accept': 'application/json' }, extraHeaders || {});
  if (method !== 'GET') {
    headers['X-XSRF-TOKEN'] = csrfToken();
  }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  var response = await fetch(url, {
    method: method,
    headers: headers,
    body: body === undefined ? undefined : JSON.stringify(body)
  });
  if (response.status === 401) {
    location.href = '/login';
  }
  return response;
}

// Problem Details bodies carry a short human-readable "detail"; fall back to the status code.
async function problemMessage(response) {
  try {
    var problem = await response.json();
    return problem.detail || ('Error ' + response.status);
  } catch (e) {
    return 'Error ' + response.status;
  }
}

// Show the admin-only nav link. Hiding it is only convenience: the server checks the role on every request.
(async function showAdminLink() {
  var link = document.getElementById('nav-admin');
  if (!link) {
    return;
  }
  try {
    var response = await api('GET', '/api/v1/me');
    if (response.ok && (await response.json()).role === 'ADMIN') {
      link.hidden = false;
    }
  } catch (e) {
    // Offline: leave the link hidden.
  }
})();
