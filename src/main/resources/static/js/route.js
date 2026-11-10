// Route page: route info, the log form for its discipline, and my history on this route (edit, delete).
// Uses api(), problemMessage() and idempotencyKeyFor() from app.js.

var routeId = location.pathname.split('/').pop();
var route = null;
var historyList = document.getElementById('history');
var historyMessage = document.getElementById('history-message');

var OUTCOME_TEXT = { CLEAN: 'Clean', TOPPED_WITH_BREAKS: 'Topped with breaks', NOT_TOPPED: "Didn't reach the top" };
var FELT_TEXT = { EASY: 'Easy', MODERATE: 'Moderate', MAX_EFFORT: '100%' };
var LIMITER_TEXT = { STRENGTH: 'strength', TECHNIQUE: 'technique' };

function showMessage(element, text, isError) {
  element.textContent = text;
  element.classList.toggle('error', Boolean(isError));
  element.hidden = !text;
}

function capitalised(word) {
  return word.charAt(0) + word.slice(1).toLowerCase();
}

// ---------- the answer form (used for logging and for editing) ----------

// Fills a form with the questions for a discipline. With an attempt, the answers are preselected (editing);
// without one nothing is preselected, so every answer is a deliberate tap.
function buildAttemptForm(form, discipline, buttonText, attempt) {
  var template = document.getElementById(discipline === 'LEAD' ? 'lead-fields' : 'boulder-fields');
  form.replaceChildren(template.content.cloneNode(true));
  form.querySelector('.save').textContent = buttonText;

  form.querySelectorAll('.stepper button').forEach(function (button) {
    button.addEventListener('click', function () {
      var input = button.parentElement.querySelector('input');
      var min = Number(input.min);
      var next = (input.value === '' ? min - 1 : Number(input.value)) + Number(button.dataset.step);
      input.value = Math.max(min, next);
      form.dispatchEvent(new Event('input'));
    });
  });

  if (discipline === 'LEAD') {
    form.querySelectorAll('input[name="leadOutcome"]').forEach(function (radio) {
      radio.addEventListener('change', function () { syncBreaks(form); });
    });
  }

  if (attempt) {
    fillAnswers(form, attempt);
  }
  if (discipline === 'LEAD') {
    syncBreaks(form);
  }
}

// Clean means 0 breaks, so the field is hidden. "Topped with breaks" needs at least 1; "didn't reach the top" 0+.
function syncBreaks(form) {
  var outcome = form.querySelector('input[name="leadOutcome"]:checked');
  var stepper = form.querySelector('[data-breaks]');
  var breaks = form.breaks;
  if (!outcome || outcome.value === 'CLEAN') {
    stepper.hidden = true;
    breaks.required = false;
    breaks.value = '';
    return;
  }
  stepper.hidden = false;
  breaks.required = true;
  breaks.min = outcome.value === 'TOPPED_WITH_BREAKS' ? '1' : '0';
  if (breaks.value === '' || Number(breaks.value) < Number(breaks.min)) {
    breaks.value = breaks.min;
  }
}

function checkRadio(form, name, value) {
  var radio = form.querySelector('input[name="' + name + '"][value="' + value + '"]');
  if (radio) {
    radio.checked = true;
  }
}

function fillAnswers(form, attempt) {
  if (attempt.discipline === 'LEAD') {
    checkRadio(form, 'leadOutcome', attempt.leadOutcome);
    form.breaks.value = attempt.breaks;
    if (attempt.limiter) {
      checkRadio(form, 'limiter', attempt.limiter);
    }
  } else {
    checkRadio(form, 'boulderFinished', String(attempt.boulderFinished));
    form.tries.value = attempt.tries === null ? '' : attempt.tries;
  }
  checkRadio(form, 'feltDifficulty', attempt.feltDifficulty);
  form.note.value = attempt.note || '';
}

function checkedValue(form, name) {
  var radio = form.querySelector('input[name="' + name + '"]:checked');
  return radio ? radio.value : null;
}

// Only the questions of this discipline are sent; the server rejects the other discipline's fields.
function answersFrom(form, discipline) {
  var answers = { feltDifficulty: checkedValue(form, 'feltDifficulty'), note: form.note.value };
  if (discipline === 'LEAD') {
    answers.leadOutcome = checkedValue(form, 'leadOutcome');
    answers.breaks = answers.leadOutcome === 'CLEAN' ? 0 : Number(form.breaks.value);
    answers.limiter = checkedValue(form, 'limiter');
  } else {
    answers.boulderFinished = checkedValue(form, 'boulderFinished') === 'true';
    answers.tries = form.tries.value === '' ? null : Number(form.tries.value);
  }
  return answers;
}

// ---------- log a new attempt ----------

function setUpLogForm() {
  var form = document.getElementById('log-form');
  document.getElementById('log-section').hidden = false;
  buildAttemptForm(form, route.discipline, 'Save attempt');
  // A retry after a failed save reuses the same Idempotency-Key, so the attempt is never logged twice (see app.js).
  var logKey = idempotencyKeyFor(form);

  form.addEventListener('submit', async function (event) {
    event.preventDefault();
    var message = form.querySelector('.form-message');
    var button = form.querySelector('.save');
    button.disabled = true;
    try {
      var response = await api('POST', '/api/v1/routes/' + routeId + '/attempts',
          answersFrom(form, route.discipline), { 'Idempotency-Key': logKey.current() });
      if (response.status === 201) {
        var attempt = await response.json();
        logKey.done();
        buildAttemptForm(form, route.discipline, 'Save attempt');
        showMessage(form.querySelector('.form-message'), 'Saved.');
        historyList.prepend(renderAttempt(attempt));
        showMessage(historyMessage, '');
      } else if (response.status >= 500) {
        showMessage(message, 'Server error. Tap "Save attempt" again to retry safely.', true);
      } else {
        showMessage(message, await problemMessage(response), true);
      }
    } catch (e) {
      showMessage(message, 'No connection. Tap "Save attempt" again to retry safely.', true);
    } finally {
      button.disabled = false;
    }
  });
}

// ---------- history ----------

function summary(attempt) {
  if (attempt.discipline === 'LEAD') {
    var text = OUTCOME_TEXT[attempt.leadOutcome];
    if (attempt.leadOutcome !== 'CLEAN' && attempt.breaks > 0) {
      text += ' · ' + attempt.breaks + (attempt.breaks === 1 ? ' break' : ' breaks');
    }
    return text;
  }
  var finished = attempt.boulderFinished ? 'Finished' : 'Not finished';
  return attempt.tries ? finished + ' · ' + attempt.tries + (attempt.tries === 1 ? ' try' : ' tries') : finished;
}

function details(attempt) {
  var parts = ['Felt: ' + FELT_TEXT[attempt.feltDifficulty]];
  if (attempt.limiter) {
    parts.push('Limiter: ' + LIMITER_TEXT[attempt.limiter]);
  }
  // The grade is the one the route had when the attempt was logged.
  var grade = 'Grade ' + attempt.grade.label;
  if (attempt.grade.id !== route.grade.id) {
    grade += ' (now ' + route.grade.label + ')';
  }
  parts.push(grade);
  return parts.join(' · ');
}

function renderAttempt(attempt) {
  var row = document.getElementById('history-row').content.firstElementChild.cloneNode(true);
  var rowMessage = row.querySelector('.row-message');
  var editForm = row.querySelector('.edit-form');
  row.querySelector('.attempt-summary').textContent = summary(attempt);
  row.querySelector('.attempt-time').textContent = new Date(attempt.attemptedAt).toLocaleString([],
      { dateStyle: 'medium', timeStyle: 'short' });
  row.querySelector('.attempt-details').textContent = details(attempt);
  var note = row.querySelector('.attempt-note');
  note.textContent = attempt.note || '';
  note.hidden = !attempt.note;

  row.querySelector('.edit').addEventListener('click', function () {
    if (editForm.hidden) {
      buildAttemptForm(editForm, attempt.discipline, 'Save changes', attempt);
    }
    editForm.hidden = !editForm.hidden;
  });

  editForm.addEventListener('submit', async function (event) {
    event.preventDefault();
    var message = editForm.querySelector('.form-message');
    try {
      // PUT sends the full new answers, so repeating it after a network error is safe.
      var response = await api('PUT', '/api/v1/attempts/' + attempt.id, answersFrom(editForm, attempt.discipline));
      if (response.ok) {
        row.replaceWith(renderAttempt(await response.json()));
      } else {
        showMessage(message, await problemMessage(response), true);
      }
    } catch (e) {
      showMessage(message, 'No connection. Tap "Save changes" again to retry.', true);
    }
  });

  row.querySelector('.delete').addEventListener('click', async function () {
    if (!confirm('Delete this attempt?')) {
      return;
    }
    try {
      var response = await api('DELETE', '/api/v1/attempts/' + attempt.id);
      // 404 after a retry means the first delete already went through.
      if (response.status === 204 || response.status === 404) {
        row.remove();
        if (!historyList.children.length) {
          showMessage(historyMessage, 'No attempts on this route yet.');
        }
      } else {
        showMessage(rowMessage, await problemMessage(response), true);
      }
    } catch (e) {
      showMessage(rowMessage, 'No connection. Tap "Delete" again to retry.', true);
    }
  });
  return row;
}

async function loadHistory() {
  try {
    var response = await api('GET', '/api/v1/routes/' + routeId + '/attempts');
    if (!response.ok) {
      showMessage(historyMessage, await problemMessage(response), true);
      return;
    }
    var attempts = await response.json();
    historyList.replaceChildren.apply(historyList, attempts.map(renderAttempt));
    showMessage(historyMessage, attempts.length ? '' : 'No attempts on this route yet.');
  } catch (e) {
    showMessage(historyMessage, 'No connection. Try again.', true);
  }
}

// ---------- start ----------

function showRoute() {
  var info = document.getElementById('route-info');
  info.querySelector('.swatch').classList.add('swatch-' + route.holdColour.toLowerCase());
  info.querySelector('.route-grade').textContent = route.grade.label;
  info.querySelector('.route-meta').textContent = capitalised(route.holdColour) + ' · ' + capitalised(route.discipline);
  document.getElementById('archived-badge').hidden = !route.archived;
  document.title = route.grade.label + ' ' + capitalised(route.holdColour) + ' – Climbing Logbook';
}

(async function start() {
  var pageMessage = document.getElementById('page-message');
  try {
    var response = await api('GET', '/api/v1/routes/' + routeId);
    if (!response.ok) {
      showMessage(pageMessage, await problemMessage(response), true);
      return;
    }
    route = await response.json();
    showRoute();
    // Archived routes keep their history, but no new attempts can be logged.
    if (route.archived) {
      showMessage(pageMessage, 'This route has been taken down. You can still see and edit your history.');
    } else {
      setUpLogForm();
    }
    loadHistory();
  } catch (e) {
    showMessage(pageMessage, 'No connection. Try again.', true);
  }
})();
