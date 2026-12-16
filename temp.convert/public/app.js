const form = document.getElementById('converter-form');
const tempInput = document.getElementById('temp-input');
const activeSymbol = document.getElementById('active-unit-symbol');
const conditionBadge = document.getElementById('condition-badge');
const errorMsg = document.getElementById('error-msg');
const fromLabel = document.getElementById('from-label');
const resultGrid = document.getElementById('result-grid');
const scaleDot = document.getElementById('scale-dot');
const historySection = document.getElementById('history-section');
const historyChips = document.getElementById('history-chips');
const clearBtn = document.getElementById('clear-btn');

const SYMBOLS = { C: '°C', F: '°F', K: 'K' };

function selectedUnit() {
  const checked = form.querySelector('input[name="unit"]:checked');
  return checked ? checked.value : 'C';
}

function selectUnit(unit) {
  const radio = form.querySelector(`input[name="unit"][value="${unit}"]`);
  if (radio) radio.checked = true;
  activeSymbol.textContent = SYMBOLS[unit] || '°C';
}

function showError(message) {
  errorMsg.textContent = message;
  errorMsg.hidden = false;
}

function hideError() {
  errorMsg.hidden = true;
  errorMsg.textContent = '';
}

function updateScaleDot(celsius) {
  const min = -273.15;
  const max = 200;
  const pct = Math.max(0, Math.min(100, ((celsius - min) / (max - min)) * 100));
  scaleDot.style.left = `${pct.toFixed(1)}%`;
}

function renderResult(data) {
  document.body.dataset.tone = data.tone || 'mild';
  conditionBadge.textContent = data.condition;
  fromLabel.textContent = `From ${data.input.formatted}`;
  updateScaleDot(data.all.celsius);

  resultGrid.innerHTML = '';
  for (const item of data.conversions) {
    const card = document.createElement('div');
    card.className = 'result-card';

    const unitEl = document.createElement('div');
    unitEl.className = 'result-unit';
    unitEl.textContent = item.label;

    const valEl = document.createElement('div');
    valEl.className = 'result-val';
    valEl.textContent = item.formatted;

    const formulaEl = document.createElement('div');
    formulaEl.className = 'result-formula';
    formulaEl.textContent = item.formula;

    card.append(unitEl, valEl, formulaEl);
    resultGrid.appendChild(card);
  }
}

function renderHistory(history) {
  historyChips.innerHTML = '';
  if (!history || history.length === 0) {
    historySection.hidden = true;
    return;
  }

  historySection.hidden = false;
  for (const item of history) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'history-chip';
    const outputs = item.conversions.map((c) => c.formatted).join(' / ');
    btn.textContent = `${item.input.formatted} → ${outputs}`;
    btn.addEventListener('click', () => {
      tempInput.value = item.input.value;
      selectUnit(item.input.unit);
      convert({ save: false });
    });
    historyChips.appendChild(btn);
  }
}

async function fetchHistory() {
  try {
    const res = await fetch('/api/history');
    if (!res.ok) return;
    const data = await res.json();
    renderHistory(data.history);
  } catch {
    // Ignore transient errors on initial load
  }
}

async function convert({ save = true } = {}) {
  hideError();
  const raw = tempInput.value.trim();
  const unit = selectedUnit();

  if (raw === '') {
    showError('Please enter a temperature value.');
    return;
  }

  try {
    const res = await fetch('/api/convert', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ value: raw, unit, save }),
    });
    const data = await res.json();
    if (!res.ok) {
      showError(data.error || 'Conversion failed.');
      return;
    }
    renderResult(data);
    if (save) {
      await fetchHistory();
    }
  } catch {
    showError('Unable to reach the Java backend server.');
  }
}

form.addEventListener('change', (e) => {
  if (e.target.name === 'unit') {
    activeSymbol.textContent = SYMBOLS[e.target.value] || '°C';
  }
});

form.addEventListener('submit', (e) => {
  e.preventDefault();
  convert({ save: true });
});

document.querySelectorAll('.quick-btn').forEach((btn) => {
  btn.addEventListener('click', () => {
    tempInput.value = btn.dataset.val;
    selectUnit(btn.dataset.unit);
    convert({ save: true });
  });
});

clearBtn.addEventListener('click', async () => {
  await fetch('/api/history', { method: 'DELETE' });
  renderHistory([]);
});

convert({ save: false });
fetchHistory();
