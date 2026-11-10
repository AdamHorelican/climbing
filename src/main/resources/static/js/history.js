// History screen: all my attempts on all routes (archived too), newest first, grouped by session (one day in
// Copenhagen time, decided by the server as "sessionDate"). Pages are loaded with "Load more".
// Uses api() and problemMessage() from app.js.

var OUTCOME_TEXT = { CLEAN: 'Clean', TOPPED_WITH_BREAKS: 'Topped with breaks', NOT_TOPPED: "Didn't reach the top" };
var DISCIPLINE_NAMES = { LEAD: 'Lead', BOULDER: 'Boulder' };

var sessionsElement = document.getElementById('sessions');
var historyMessage = document.getElementById('history-message');
var loadMoreButton = document.getElementById('load-more');
var nextCursor = null;
// sessionDate -> { list, heading, count }. A day can continue on the next page; it then stays in the same group.
var groups = {};

function showMessage(element, text, isError) {
  element.textContent = text;
  element.classList.toggle('error', Boolean(isError));
  element.hidden = !text;
}

function capitalised(word) {
  return word.charAt(0) + word.slice(1).toLowerCase();
}

// "2026-11-10" -> "Tuesday 10 November". Built from the parts, so the browser's time zone can't shift the day.
function sessionTitle(sessionDate) {
  var parts = sessionDate.split('-').map(Number);
  return new Date(parts[0], parts[1] - 1, parts[2])
      .toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' });
}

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

function groupFor(sessionDate) {
  if (!groups[sessionDate]) {
    var section = document.getElementById('session-group').content.firstElementChild.cloneNode(true);
    groups[sessionDate] = { list: section.querySelector('ul'), heading: section.querySelector('h2'), count: 0 };
    sessionsElement.appendChild(section);
  }
  return groups[sessionDate];
}

function renderItem(attempt) {
  var item = document.getElementById('session-item').content.firstElementChild.cloneNode(true);
  item.querySelector('a').href = '/routes/' + attempt.route.id;
  item.querySelector('.swatch').classList.add('swatch-' + attempt.route.holdColour.toLowerCase());
  // The grade the route had when the attempt was logged.
  item.querySelector('.route-grade').textContent = attempt.grade.label;
  item.querySelector('.item-summary').textContent = summary(attempt);
  item.querySelector('.route-meta').textContent = capitalised(attempt.route.holdColour) + ' · '
      + DISCIPLINE_NAMES[attempt.discipline] + (attempt.route.archived ? ' · (archived)' : '');
  item.querySelector('.item-time').textContent = new Date(attempt.attemptedAt)
      .toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  return item;
}

function addItems(items) {
  items.forEach(function (attempt) {
    var group = groupFor(attempt.sessionDate);
    group.list.appendChild(renderItem(attempt));
    group.count += 1;
    group.heading.textContent = sessionTitle(attempt.sessionDate) + ' · ' + group.count
        + (group.count === 1 ? ' attempt' : ' attempts');
  });
}

async function loadPage() {
  loadMoreButton.disabled = true;
  try {
    var url = '/api/v1/attempts' + (nextCursor ? '?cursor=' + encodeURIComponent(nextCursor) : '');
    var response = await api('GET', url);
    if (!response.ok) {
      showMessage(historyMessage, await problemMessage(response), true);
      return;
    }
    var page = await response.json();
    addItems(page.items);
    nextCursor = page.nextCursor;
    loadMoreButton.hidden = !nextCursor;
    var empty = !sessionsElement.children.length;
    showMessage(historyMessage, empty ? 'No attempts yet. Log one from a route page.' : '');
  } catch (e) {
    // The cursor is unchanged, so "Load more" (or reloading) retries the same page.
    showMessage(historyMessage, 'No connection. Try again.', true);
  } finally {
    loadMoreButton.disabled = false;
  }
}

loadMoreButton.addEventListener('click', loadPage);
loadPage();
