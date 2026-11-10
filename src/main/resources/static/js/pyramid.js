// Pyramid screen: my successful attempts per grade (hardest first), for Lead or Boulder.
// Uses api() and problemMessage() from app.js.

var EMPTY_TEXT = 'No finished climbs yet. Your pyramid grows with every send.';

var pyramidList = document.getElementById('pyramid');
var pyramidMessage = document.getElementById('pyramid-message');
var toggleButtons = document.querySelectorAll('.toggle button');
// Ignores a slow answer for the discipline the user already switched away from.
var currentDiscipline = null;

function showMessage(element, text, isError) {
  element.textContent = text;
  element.classList.toggle('error', Boolean(isError));
  element.hidden = !text;
}

function renderRow(row, discipline, maxCount) {
  var item = document.getElementById('pyramid-row').content.firstElementChild.cloneNode(true);
  item.querySelector('.pyramid-label').textContent = row.grade.label;
  item.querySelector('.pyramid-count').textContent = row.count;
  var fill = item.querySelector('.bar-fill');
  // Width relative to the largest count; a 0 row keeps an empty track.
  fill.style.width = (row.count / maxCount * 100) + '%';
  // Boulder grades are the colour circuit (green ... black): reuse the colour dots' backgrounds.
  fill.classList.add(discipline === 'BOULDER' ? 'swatch-' + row.grade.label.toLowerCase() : 'bar-lead');
  return item;
}

async function loadPyramid(discipline) {
  currentDiscipline = discipline;
  toggleButtons.forEach(function (button) {
    button.setAttribute('aria-pressed', String(button.dataset.discipline === discipline));
  });
  try {
    var response = await api('GET', '/api/v1/stats/pyramid?discipline=' + discipline);
    if (discipline !== currentDiscipline) {
      return;
    }
    if (!response.ok) {
      showMessage(pyramidMessage, await problemMessage(response), true);
      return;
    }
    var rows = await response.json();
    var maxCount = Math.max.apply(null, rows.map(function (row) { return row.count; }).concat(1));
    pyramidList.replaceChildren.apply(pyramidList, rows.map(function (row) {
      return renderRow(row, discipline, maxCount);
    }));
    showMessage(pyramidMessage, rows.length ? '' : EMPTY_TEXT);
  } catch (e) {
    if (discipline === currentDiscipline) {
      showMessage(pyramidMessage, 'No connection. Try again.', true);
    }
  }
}

toggleButtons.forEach(function (button) {
  button.addEventListener('click', function () {
    loadPyramid(button.dataset.discipline);
  });
});
loadPyramid('LEAD');
