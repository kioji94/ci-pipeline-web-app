'use strict';

const form = document.getElementById('task-form');
const input = document.getElementById('task-input');
const list = document.getElementById('task-list');
const count = document.getElementById('count');
const errorBox = document.getElementById('error');
const buildInfo = document.getElementById('build-info');

async function api(path, options = {}) {
  const response = await fetch(path, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  if (!response.ok) {
    let message = 'Request failed (' + response.status + ')';
    try {
      message = (await response.json()).error || message;
    } catch (ignored) {
      // body was not JSON, keep the generic message
    }
    throw new Error(message);
  }
  return response.status === 204 ? null : response.json();
}

function showError(message) {
  errorBox.textContent = message;
  errorBox.hidden = !message;
}

function renderTask(task) {
  const item = document.createElement('li');
  item.dataset.id = task.id;
  item.classList.toggle('done', task.done);

  const toggle = document.createElement('input');
  toggle.type = 'checkbox';
  toggle.className = 'toggle';
  toggle.checked = task.done;
  toggle.setAttribute('aria-label', 'Mark "' + task.title + '" as done');
  toggle.addEventListener('change', () => run(() => api('/api/tasks/' + task.id + '/toggle', { method: 'PATCH' })));

  const title = document.createElement('span');
  title.className = 'title';
  title.textContent = task.title;

  const remove = document.createElement('button');
  remove.className = 'delete';
  remove.type = 'button';
  remove.textContent = 'Delete';
  remove.addEventListener('click', () => run(() => api('/api/tasks/' + task.id, { method: 'DELETE' })));

  item.append(toggle, title, remove);
  return item;
}

function render(tasks) {
  list.replaceChildren(...tasks.map(renderTask));
  const done = tasks.filter((task) => task.done).length;
  count.textContent = tasks.length + (tasks.length === 1 ? ' task' : ' tasks') + ' · ' + done + ' done';
}

async function refresh() {
  render(await api('/api/tasks'));
}

async function run(action) {
  try {
    showError('');
    await action();
    await refresh();
  } catch (error) {
    showError(error.message);
  }
}

form.addEventListener('submit', (event) => {
  event.preventDefault();
  run(async () => {
    await api('/api/tasks', { method: 'POST', body: JSON.stringify({ title: input.value }) });
    input.value = '';
  });
});

async function loadBuildInfo() {
  try {
    const info = await api('/api/info');
    buildInfo.textContent = info.name + ' v' + info.version + ' · commit ' + info.commit;
  } catch (ignored) {
    buildInfo.textContent = 'build info unavailable';
  }
}

refresh().catch((error) => showError(error.message));
loadBuildInfo();
