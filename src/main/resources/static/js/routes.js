// Routes screen: active routes newest first, with filters. The admin can also add, edit and archive routes.
// Uses api(), problemMessage(), idempotencyKeyFor() and currentUser from app.js.

var COLOURS = ['RED', 'YELLOW', 'BLACK', 'WHITE', 'PINK', 'GRAY', 'BLUE', 'GREEN', 'PURPLE', 'MINT', 'ORANGE', 'TEAL'];
var DISCIPLINE_NAMES = { LEAD: 'Lead', BOULDER: 'Boulder' };
var STATUS_TEXT = { NOT_TRIED: 'Not tried', TRIED: 'Tried', FINISHED: 'Finished' };

var filters = document.getElementById('filters');
var routeList = document.getElementById('route-list');
var listMessage = document.getElementById('list-message');
var isAdmin = false;

function showMessage(element, text, isError) {
  element.textContent = text;
  element.classList.toggle('error', Boolean(isError));
  element.hidden = !text;
}

function colourName(colour) {
  return colour.charAt(0) + colour.slice(1).toLowerCase();
}

function fillColourOptions(select) {
  COLOURS.forEach(function (colour) {
    select.add(new Option(colourName(colour), colour));
  });
}

// Grades never change at runtime, so each discipline's list is fetched once per page.
var gradeCache = {};

function gradesFor(discipline) {
  if (!gradeCache[discipline]) {
    gradeCache[discipline] = api('GET', '/api/v1/grades?discipline=' + discipline).then(function (response) {
      if (!response.ok) {
        delete gradeCache[discipline];
        throw new Error('Could not load grades');
      }
      return response.json();
    }, function (error) {
      delete gradeCache[discipline];
      throw error;
    });
  }
  return gradeCache[discipline];
}

// Replaces the options of a grade <select> with the grades of one discipline (easiest first).
async function fillGradeOptions(select, discipline, firstOption, selectedId) {
  select.replaceChildren();
  if (firstOption) {
    select.add(new Option(firstOption, ''));
  }
  var grades = await gradesFor(discipline);
  grades.forEach(function (grade) {
    select.add(new Option(grade.label, grade.id));
  });
  if (selectedId) {
    select.value = String(selectedId);
  }
}

// ---------- list and filters ----------

async function loadRoutes() {
  var params = new URLSearchParams();
  ['discipline', 'gradeId', 'holdColour', 'myStatus'].forEach(function (name) {
    if (filters[name].value) {
      params.set(name, filters[name].value);
    }
  });
  try {
    var response = await api('GET', '/api/v1/routes' + (params.size ? '?' + params : ''));
    if (!response.ok) {
      showMessage(listMessage, await problemMessage(response), true);
      return;
    }
    var routes = await response.json();
    routeList.replaceChildren.apply(routeList, routes.map(renderRoute));
    showMessage(listMessage, routes.length ? '' : 'No routes match these filters.');
  } catch (e) {
    showMessage(listMessage, 'No connection. Try again.', true);
  }
}

// The grade filter only makes sense within one discipline, so it is disabled for "All".
filters.discipline.addEventListener('change', async function () {
  var discipline = filters.discipline.value;
  filters.gradeId.disabled = !discipline;
  if (discipline) {
    try {
      await fillGradeOptions(filters.gradeId, discipline, 'All');
    } catch (e) {
      showMessage(listMessage, 'No connection. Try again.', true);
    }
  } else {
    filters.gradeId.replaceChildren(new Option('All', ''));
  }
  loadRoutes();
});
filters.gradeId.addEventListener('change', loadRoutes);
filters.holdColour.addEventListener('change', loadRoutes);
filters.myStatus.addEventListener('change', loadRoutes);

function renderRoute(route) {
  var row = document.getElementById('route-row').content.firstElementChild.cloneNode(true);
  row.querySelector('.route-main').href = '/routes/' + route.id;
  var swatch = row.querySelector('.swatch');
  swatch.classList.add('swatch-' + route.holdColour.toLowerCase());
  row.querySelector('.route-grade').textContent = route.grade.label;
  row.querySelector('.route-meta').textContent = colourName(route.holdColour) + ' · '
      + DISCIPLINE_NAMES[route.discipline] + ' · added ' + new Date(route.createdAt).toLocaleDateString();
  // My status on this route (computed by the server from my own attempts).
  var status = row.querySelector('.status');
  status.textContent = STATUS_TEXT[route.myStatus];
  status.classList.add('status-' + route.myStatus.toLowerCase());
  if (isAdmin) {
    setUpAdminActions(row, route);
  }
  return row;
}

// ---------- admin: add, edit, archive ----------

// Fills a form from the shared template and keeps its grade list in sync with its discipline.
function buildRouteForm(form, buttonText, route) {
  form.replaceChildren(document.getElementById('route-fields').content.cloneNode(true));
  fillColourOptions(form.holdColour);
  form.querySelector('button').textContent = buttonText;
  if (route) {
    form.discipline.value = route.discipline;
    form.holdColour.value = route.holdColour;
  }
  var ready = fillGradeOptions(form.gradeId, form.discipline.value, null, route && route.grade.id);
  form.discipline.addEventListener('change', function () {
    fillGradeOptions(form.gradeId, form.discipline.value, null);
  });
  return ready;
}

function routeBody(form) {
  return {
    discipline: form.discipline.value,
    holdColour: form.holdColour.value,
    gradeId: Number(form.gradeId.value)
  };
}

function setUpAddForm() {
  var details = document.getElementById('add-route');
  var form = document.getElementById('add-form');
  details.hidden = false;
  buildRouteForm(form, 'Add route');
  // Retrying the same submission reuses its Idempotency-Key, so a route is never added twice (see app.js).
  var addKey = idempotencyKeyFor(form);

  form.addEventListener('submit', async function (event) {
    event.preventDefault();
    var message = form.querySelector('.form-message');
    var button = form.querySelector('button');
    button.disabled = true;
    try {
      var response = await api('POST', '/api/v1/routes', routeBody(form), { 'Idempotency-Key': addKey.current() });
      if (response.status === 201) {
        addKey.done();
        showMessage(message, 'Route added.');
        await loadRoutes();
      } else if (response.status >= 500) {
        showMessage(message, 'Server error. Tap "Add route" again to retry safely.', true);
      } else {
        showMessage(message, await problemMessage(response), true);
      }
    } catch (e) {
      showMessage(message, 'No connection. Tap "Add route" again to retry safely.', true);
    } finally {
      button.disabled = false;
    }
  });
}

function setUpAdminActions(row, route) {
  var rowMessage = row.querySelector('.row-message');
  var editForm = row.querySelector('.edit-form');
  row.querySelector('.route-admin').hidden = false;

  row.querySelector('.edit').addEventListener('click', async function () {
    if (!editForm.hidden) {
      editForm.hidden = true;
      return;
    }
    try {
      await buildRouteForm(editForm, 'Save', route);
      editForm.hidden = false;
    } catch (e) {
      showMessage(rowMessage, 'No connection. Try again.', true);
    }
  });

  editForm.addEventListener('submit', async function (event) {
    event.preventDefault();
    var message = editForm.querySelector('.form-message');
    try {
      // PUT sends the full new state, so repeating it after a network error is safe.
      var response = await api('PUT', '/api/v1/routes/' + route.id, routeBody(editForm));
      if (response.ok) {
        await loadRoutes();
      } else {
        showMessage(message, await problemMessage(response), true);
      }
    } catch (e) {
      showMessage(message, 'No connection. Tap "Save" again to retry.', true);
    }
  });

  row.querySelector('.archive').addEventListener('click', async function () {
    if (!confirm('Archive this route? This cannot be undone.')) {
      return;
    }
    try {
      // Archiving twice is fine (the server answers 204 again), so retrying after a network error is safe.
      var response = await api('POST', '/api/v1/routes/' + route.id + '/archive');
      if (response.status === 204) {
        await loadRoutes();
      } else {
        showMessage(rowMessage, await problemMessage(response), true);
      }
    } catch (e) {
      showMessage(rowMessage, 'No connection. Tap "Archive" again to retry.', true);
    }
  });
}

// ---------- start ----------

fillColourOptions(filters.holdColour);
currentUser.then(function (user) {
  isAdmin = Boolean(user && user.role === 'ADMIN');
  if (isAdmin) {
    setUpAddForm();
  }
  loadRoutes();
});
