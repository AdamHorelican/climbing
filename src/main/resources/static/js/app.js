// Shared helpers for every logged-in page.

// Spring Security puts the CSRF token in the XSRF-TOKEN cookie; every POST/PUT must send it back as a header.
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

// One Idempotency-Key per submission of a "create" form. The same key is reused for retries of the same input
// (network error or server error), so the server recognises a repeat and nothing is created twice. A new key starts
// after success (call done()), or as soon as the form is edited, because then it is a different submission
// (e.g. a corrected username after a 409 would otherwise get a 422).
function idempotencyKeyFor(form) {
  var key = null;
  form.addEventListener('input', function () {
    key = null;
  });
  form.addEventListener('change', function () {
    key = null;
  });
  return {
    current: function () {
      if (!key) {
        key = crypto.randomUUID();
      }
      return key;
    },
    done: function () {
      key = null;
    }
  };
}

// The logged-in user ({username, role}), fetched once per page; null if it could not be loaded.
// Hiding admin controls is only convenience: the server checks the role on every request.
var currentUser = api('GET', '/api/v1/me')
    .then(function (response) { return response.ok ? response.json() : null; })
    .catch(function () { return null; });

currentUser.then(function (user) {
  var link = document.getElementById('nav-admin');
  if (link && user && user.role === 'ADMIN') {
    link.hidden = false;
  }
});
