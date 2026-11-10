// Admin page: list users, create members, set passwords, deactivate. Uses api() and problemMessage() from app.js.

var userList = document.getElementById('user-list');
var rowTemplate = document.getElementById('user-row');
var createForm = document.getElementById('create-form');

function showMessage(element, text, isError) {
  element.textContent = text;
  element.classList.toggle('error', Boolean(isError));
  element.hidden = !text;
}

async function loadUsers() {
  var message = document.getElementById('list-message');
  try {
    var response = await api('GET', '/api/v1/users');
    if (!response.ok) {
      showMessage(message, await problemMessage(response), true);
      return;
    }
    var users = await response.json();
    userList.replaceChildren.apply(userList, users.map(renderUser));
    showMessage(message, '');
  } catch (e) {
    showMessage(message, 'No connection. Pull to refresh or try again.', true);
  }
}

function renderUser(user) {
  var row = rowTemplate.content.firstElementChild.cloneNode(true);
  var rowMessage = row.querySelector('.row-message');
  row.querySelector('.user-name').textContent = user.username;
  row.querySelector('.user-meta').textContent = user.role + ' · ' + (user.active ? 'Active' : 'Deactivated')
      + ' · since ' + new Date(user.createdAt).toLocaleDateString();
  if (!user.active) {
    row.classList.add('inactive');
  }

  row.querySelector('.password-form').addEventListener('submit', async function (event) {
    event.preventDefault();
    var form = event.target;
    try {
      var response = await api('POST', '/api/v1/users/' + user.id + '/password', { password: form.password.value });
      if (response.status === 204) {
        form.reset();
        showMessage(rowMessage, 'Password changed.');
      } else {
        showMessage(rowMessage, await problemMessage(response), true);
      }
    } catch (e) {
      // Setting the same password again is harmless, so a plain retry is safe here.
      showMessage(rowMessage, 'No connection. Try again.', true);
    }
  });

  // Two taps instead of a confirm() dialog: the first tap arms the button, the second one deactivates.
  var deactivateButton = row.querySelector('.deactivate');
  if (!user.active) {
    deactivateButton.remove();
  } else {
    deactivateButton.addEventListener('click', async function () {
      if (!deactivateButton.dataset.armed) {
        deactivateButton.dataset.armed = 'true';
        deactivateButton.textContent = 'Tap again to confirm';
        return;
      }
      try {
        // Deactivating twice is fine (the server answers 204 again), so retrying after a network error is safe.
        var response = await api('POST', '/api/v1/users/' + user.id + '/deactivate');
        if (response.status === 204) {
          await loadUsers();
        } else {
          showMessage(rowMessage, await problemMessage(response), true);
        }
      } catch (e) {
        showMessage(rowMessage, 'No connection. Tap again to retry.', true);
      }
    });
  }
  return row;
}

// One Idempotency-Key per submission: kept for retries of the same input (network error or server error), so the
// server can recognise a repeat and nothing is created twice. A new key starts after success, or as soon as the
// admin edits the form, because then it is a different submission (e.g. a corrected username after a 409).
var pendingKey = null;

createForm.addEventListener('input', function () {
  pendingKey = null;
});

createForm.addEventListener('submit', async function (event) {
  event.preventDefault();
  var message = document.getElementById('create-message');
  var button = createForm.querySelector('button');
  if (!pendingKey) {
    pendingKey = crypto.randomUUID();
  }
  button.disabled = true;
  try {
    var response = await api('POST', '/api/v1/users',
        { username: createForm.username.value, password: createForm.password.value },
        { 'Idempotency-Key': pendingKey });
    if (response.status === 201) {
      var created = await response.json();
      pendingKey = null;
      createForm.reset();
      showMessage(message, 'Created ' + created.username + '.');
      await loadUsers();
    } else if (response.status >= 500) {
      showMessage(message, 'Server error. Tap "Create member" again to retry safely.', true);
    } else {
      showMessage(message, await problemMessage(response), true);
    }
  } catch (e) {
    showMessage(message, 'No connection. Tap "Create member" again to retry safely.', true);
  } finally {
    button.disabled = false;
  }
});

loadUsers();
