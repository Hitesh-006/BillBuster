// BillBuster website (Member 1). Every number on screen comes from the Spring Boot API,
// mostly from GET /api/dashboard, so the cards, charts, table and alerts always agree.

import { api, esc, fmt, session } from './api.js';
import { mascot } from './mascots.js';

if (!session.token) location.replace('/index.html');

const view = document.getElementById('view');
const dialog = document.getElementById('dialog');
const COLORS = { ELECTRICITY: '#F2A900', WATER: '#1E88E5', SPIKE: '#FF6B6B' };
const TYPE_NAME = { ELECTRICITY: 'Electricity', WATER: 'Water' };
const TYPE_ICON = { ELECTRICITY: '⚡', WATER: '💧' };
let charts = [];
const dismissed = new Set(JSON.parse(sessionStorage.getItem('billbuster.dismissed') ?? '[]'));

// ---------------- Shell: brand, menu, router ----------------

document.getElementById('brand').innerHTML = `${mascot('engineer', { size: 48 })}
  <span><span class="brand-name">Bill<span>Buster</span></span><br><span class="brand-sub">SMART BILL ANALYZER</span></span>`;

const avatar = document.getElementById('avatar');
const panel = document.getElementById('menu-panel');
avatar.textContent = initials(session.name);
avatar.setAttribute('aria-label', `Account menu for ${session.name}`);
document.getElementById('menu-name').textContent = `Logged in as ${session.name}`;
avatar.onclick = () => {
  panel.hidden = !panel.hidden;
  avatar.setAttribute('aria-expanded', String(!panel.hidden));
};
document.addEventListener('click', (e) => {
  if (!e.target.closest('.menu')) { panel.hidden = true; avatar.setAttribute('aria-expanded', 'false'); }
});
document.getElementById('logout').onclick = () => { session.clear(); location.href = '/index.html'; };

function initials(name) {
  return (name || '?').split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join('');
}

const pages = { dashboard: showDashboard, scan: showScan, history: showHistory, alerts: showAlerts, meters: showMeters };

async function route() {
  const name = location.hash.slice(1) || 'dashboard';
  const page = pages[name] ?? showDashboard;
  document.querySelectorAll('.nav a').forEach((a) => {
    if (a.getAttribute('href') === `#${name}`) a.setAttribute('aria-current', 'page');
    else a.removeAttribute('aria-current');
  });
  charts.forEach((c) => c.destroy());
  charts = [];
  view.innerHTML = `<p class="notice info" role="status">Loading…</p>`;
  try {
    await page();
  } catch (e) {
    view.innerHTML = `<p class="notice error" role="alert">${esc(e.message)}</p>`;
  }
  view.focus({ preventScroll: true });
  refreshAlertCount();
}
window.addEventListener('hashchange', route);
route();

async function refreshAlertCount() {
  try {
    const alerts = await api('/alerts');
    const unread = alerts.filter((a) => !a.read).length;
    const el = document.getElementById('alert-count');
    el.textContent = unread;
    el.hidden = unread === 0;
  } catch { /* the page already shows any error */ }
}

// ---------------- Dashboard ----------------

async function showDashboard() {
  const [dash, alerts] = await Promise.all([api('/dashboard'), api('/alerts')]);
  const withBills = dash.connections.filter((c) => c.latestBill);
  const first = (session.name || '').split(' ')[0];

  if (withBills.length === 0) {
    view.innerHTML = `
      <div class="page-head"><div><h1>Hi ${esc(first)}!</h1><p>Your dashboard fills up once you add bills.</p></div></div>
      <section class="card empty">
        ${mascot('sleepy', { size: 130 })}
        <h2>No bills yet</h2>
        <p>Scan your first electricity or water bill, or load 12 months of sample bills to see how BillBuster works.</p>
        <div class="actions">
          <a class="btn" href="#scan">📷 Scan a bill</a>
          <button class="btn ghost" id="seed">Load sample bills</button>
        </div>
      </section>`;
    document.getElementById('seed').onclick = seedDemo;
    return;
  }

  const elec = withBills.find((c) => c.connection.type === 'ELECTRICITY');
  const water = withBills.find((c) => c.connection.type === 'WATER');
  const currentTotal = withBills.reduce((s, c) => s + (c.latestBill.amount ?? 0), 0);
  const predicted = withBills.filter((c) => c.prediction);
  const predictedTotal = predicted.reduce((s, c) => s + c.prediction.predictedAmount, 0);
  const predictedChange = currentTotal > 0 ? ((predictedTotal - currentTotal) / currentTotal) * 100 : null;
  const latestMonth = withBills.map((c) => c.latestBill.billMonth).sort().at(-1);
  const rulePercent = Math.round((dash.spikeFactor - 1) * 100);

  const spikes = withBills.filter((c) => c.status === 'SPIKE' && !dismissed.has(spikeKey(c)));

  view.innerHTML = `
    <div class="page-head">
      <div><h1>Hi ${esc(first)}!</h1><p>Your bills up to ${fmt.month(latestMonth)}.</p></div>
      <a class="btn" href="#scan">📷 Scan a bill</a>
    </div>
    ${spikes.map(spikeBanner).join('')}
    <section class="grid kpis" aria-label="Summary">
      ${kpi('calc', 'Latest bills (total)', fmt.money(currentTotal),
        withBills.map((c) => `${esc(c.connection.provider ?? TYPE_NAME[c.connection.type])} ${fmt.money(c.latestBill.amount)}`).join(' · '), 'engineer')}
      ${kpi('calc', 'Predicted next month', predicted.length ? fmt.money(predictedTotal) : '—',
        predictedChange == null ? 'Needs more bills' : `${fmt.percent(round1(predictedChange))} compared with the latest bills`, 'calc')}
      ${elec ? usageCard(elec) : addCard('ELECTRICITY')}
      ${water ? usageCard(water) : addCard('WATER')}
    </section>

    <section class="grid two" style="margin-top:18px">
      <div class="card">
        <h2>Monthly cost</h2>
        <p class="sub">What you paid each month, and the forecast for next month (dashed).</p>
        <div class="legend">
          ${withBills.map((c) => `<span><i style="background:${COLORS[c.connection.type]}"></i>${TYPE_NAME[c.connection.type]}</span>`).join('')}
          <span><i class="dash"></i>Forecast</span>
        </div>
        <div class="chart-box"><canvas id="cost-chart" role="img" aria-label="Monthly cost of electricity and water"></canvas></div>
      </div>
      <div class="card">
        <h2>Alerts</h2>
        <p class="sub">A bill is a spike when it is ${rulePercent}% or more above the average of the 3 bills before it.</p>
        ${alertList(alerts.slice(0, 4))}
        ${alerts.length > 4 ? `<p><a href="#alerts">See all ${alerts.length} alerts</a></p>` : ''}
      </div>
    </section>

    <section class="grid halves" style="margin-top:18px">
      ${withBills.map((c) => `
        <div class="card">
          <h2>${TYPE_ICON[c.connection.type]} ${TYPE_NAME[c.connection.type]} used</h2>
          <p class="sub">${c.connection.type === 'WATER' ? 'Litres' : 'Units (kWh)'} each month. Red bars are spikes.</p>
          <div class="chart-box small"><canvas id="units-${c.connection.id}" role="img"
            aria-label="${TYPE_NAME[c.connection.type]} used each month"></canvas></div>
        </div>`).join('')}
    </section>`;

  view.querySelectorAll('[data-dismiss]').forEach((b) => {
    b.onclick = () => {
      dismissed.add(b.dataset.dismiss);
      sessionStorage.setItem('billbuster.dismissed', JSON.stringify([...dismissed]));
      b.closest('.banner').remove();
    };
  });
  bindAlertButtons();
  drawCostChart(withBills);
  withBills.forEach(drawUnitsChart);
}

const spikeKey = (c) => `${c.connection.id}:${c.latestBill.id}`;

function spikeBanner(c) {
  const type = c.connection.type;
  const avg = c.recentAverageUnits;
  const advice = type === 'WATER' ? 'Check taps, tanks and pipes for a leak.' : 'Check for a faulty appliance or one left on.';
  return `
    <div class="banner" role="alert">
      ${mascot('worried', { size: 56 })}
      <div>
        <strong>⚠️ Spike alert: ${TYPE_NAME[type]} ${fmt.percent(c.changePercent)}</strong>
        <p>${fmt.month(c.latestBill.billMonth)}: ${fmt.units(type, c.latestBill.units)} against a recent average of
          ${fmt.units(type, avg)}. ${advice}</p>
      </div>
      <button class="icon-btn close" data-dismiss="${spikeKey(c)}" aria-label="Hide this alert">✕</button>
    </div>`;
}

function kpi(kind, label, value, note, pic) {
  return `
    <article class="card kpi ${kind}">
      <div class="pic">${mascot(pic, { size: 64 })}</div>
      <div><div class="kpi-label">${label}</div><div class="kpi-value">${value}</div><div class="kpi-note">${note}</div></div>
    </article>`;
}

function usageCard(c) {
  const type = c.connection.type;
  const spike = c.status === 'SPIKE';
  const badge = spike
    ? `<span class="badge spike">⚠️ Spike ${fmt.percent(c.changePercent)}</span>`
    : `<span class="badge ok">${TYPE_ICON[type]} Normal${c.changePercent != null ? ` ${fmt.percent(c.changePercent)}` : ''}</span>`;
  let meter = '';
  if (type === 'ELECTRICITY' && c.freeUnitsLimit) {
    const used = c.freeUnitsUsedPercent ?? 0;
    meter = `<div class="kpi-note">Free units: ${fmt.num(c.latestBill.units)} of ${fmt.num(c.freeUnitsLimit)} used</div>
      <div class="meter ${used > 100 ? 'over' : ''}" role="progressbar" aria-label="Free units used"
        aria-valuenow="${Math.round(used)}" aria-valuemin="0" aria-valuemax="100"><span style="width:${Math.min(used, 100)}%"></span></div>`;
  }
  return `
    <article class="card kpi ${spike ? 'spike' : type === 'WATER' ? 'water' : 'elec'}">
      <div class="pic">${mascot(spike ? 'worried' : type === 'WATER' ? 'droplet' : 'spark', { size: 64 })}</div>
      <div style="min-width:0">
        <div class="kpi-label">${TYPE_NAME[type]} usage</div>
        <div class="kpi-value">${fmt.units(type, c.latestBill.units)}</div>
        <div class="kpi-note">${badge}</div>
        ${meter}
      </div>
    </article>`;
}

function addCard(type) {
  return `
    <article class="card kpi">
      <div class="pic">${mascot(type === 'WATER' ? 'droplet' : 'spark', { size: 64 })}</div>
      <div><div class="kpi-label">${TYPE_NAME[type]} usage</div><div class="kpi-note">No ${TYPE_NAME[type].toLowerCase()} bills yet.</div>
      <a href="#scan">Add one</a></div>
    </article>`;
}

function round1(v) { return Math.round(v * 10) / 10; }

function drawCostChart(connections) {
  // One x-axis of months shared by every meter, plus the forecast month.
  const months = [...new Set(connections.flatMap((c) => c.history.map((p) => p.month)))].sort();
  const nextMonths = connections.filter((c) => c.prediction).map((c) => c.prediction.month);
  const forecastMonth = nextMonths.sort().at(-1);
  const labels = [...months, ...(forecastMonth && !months.includes(forecastMonth) ? [forecastMonth] : [])];

  const datasets = [];
  for (const c of connections) {
    const color = COLORS[c.connection.type];
    const byMonth = new Map(c.history.map((p) => [p.month, p.amount]));
    datasets.push({
      label: TYPE_NAME[c.connection.type],
      data: labels.map((m) => byMonth.get(m) ?? null),
      borderColor: color, backgroundColor: color + '22', fill: true, tension: 0.35,
      pointRadius: 4, pointBackgroundColor: '#fff', pointBorderWidth: 2, borderWidth: 3, spanGaps: true,
    });
    if (c.prediction) {
      const last = c.history.at(-1);
      datasets.push({
        label: `${TYPE_NAME[c.connection.type]} forecast`,
        data: labels.map((m) => (m === last.month ? last.amount : m === c.prediction.month ? c.prediction.predictedAmount : null)),
        borderColor: color, borderDash: [6, 5], borderWidth: 2.5, pointRadius: (ctx) => (ctx.dataIndex === labels.length - 1 ? 6 : 0),
        pointBackgroundColor: color, spanGaps: true, fill: false,
      });
    }
  }
  charts.push(new Chart(document.getElementById('cost-chart'), {
    type: 'line',
    data: { labels: monthLabels(labels), datasets },
    options: chartOptions({ money: true, fullLabels: labels }),
  }));
}

function drawUnitsChart(c) {
  const type = c.connection.type;
  const scale = type === 'WATER' ? 1000 : 1;                 // water: kilolitres → litres
  charts.push(new Chart(document.getElementById(`units-${c.connection.id}`), {
    type: 'bar',
    data: {
      labels: monthLabels(c.history.map((p) => p.month)),
      datasets: [{
        label: type === 'WATER' ? 'Litres' : 'kWh',
        data: c.history.map((p) => (p.units == null ? null : p.units * scale)),
        backgroundColor: c.history.map((p) => (p.spike ? COLORS.SPIKE : COLORS[type])),
        borderRadius: 8, maxBarThickness: 34,
      }],
    },
    options: chartOptions({ unit: type === 'WATER' ? 'L' : 'kWh', fullLabels: c.history.map((p) => p.month), legend: false }),
  }));
}

/** "Dec '25", "Jan '26", "Feb"…: the year is shown on the first month and on every January. */
function monthLabels(isoMonths) {
  return isoMonths.map((m, i) => {
    const d = new Date(`${m}T00:00:00`);
    const year = i === 0 || d.getMonth() === 0 ? ` '${String(d.getFullYear()).slice(2)}` : '';
    return fmt.shortMonth(m) + year;
  });
}

function chartOptions({ money = false, unit = '', fullLabels = [], legend = false }) {
  const value = (v) => (money ? fmt.money(v) : `${fmt.num(v)} ${unit}`);
  return {
    responsive: true, maintainAspectRatio: false,
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { display: legend },
      tooltip: {
        callbacks: {
          title: (items) => fmt.month(fullLabels[items[0].dataIndex]),
          label: (item) => (item.raw == null ? null : `${item.dataset.label}: ${value(item.raw)}`),
        },
        filter: (item) => item.raw != null,
      },
    },
    scales: {
      x: { grid: { display: false }, ticks: { color: '#56657F', autoSkip: true, maxRotation: 0, font: { size: 11 } } },
      y: {
        beginAtZero: true, grid: { color: '#E6EEF8' },
        ticks: { color: '#56657F', callback: (v) => (money ? `₹${fmt.num(v)}` : fmt.num(v)) },
      },
    },
  };
}

async function seedDemo(event) {
  event.target.disabled = true;
  event.target.textContent = 'Loading…';
  await api('/demo/seed', { method: 'POST' });
  route();
}

// ---------------- Alerts ----------------

const ALERT_ICON = { SPIKE: '⚠️', DUE: '📅', LIMIT: '⚡', INFO: 'ℹ️' };

function alertList(alerts) {
  if (alerts.length === 0) {
    return `<div class="empty">${mascot('droplet', { size: 80 })}<p>No alerts. Everything looks normal.</p></div>`;
  }
  return `<ul class="list">${alerts.map((a) => `
    <li class="${a.read ? '' : 'unread'}">
      <span aria-hidden="true" style="font-size:1.4rem">${ALERT_ICON[a.type] ?? 'ℹ️'}</span>
      <div class="grow">
        <div>${esc(a.message)}</div>
        <div class="meta">${fmt.date(a.createdAt)} · ${a.type === 'SPIKE' ? 'Spike' : a.type === 'LIMIT' ? 'Free-unit limit' : a.type === 'DUE' ? 'Due date' : 'Info'}</div>
      </div>
      ${a.read ? '' : `<button class="btn ghost small" data-read="${a.id}">Mark read</button>`}
    </li>`).join('')}</ul>`;
}

function bindAlertButtons() {
  view.querySelectorAll('[data-read]').forEach((b) => {
    b.onclick = async () => {
      b.disabled = true;
      await api(`/alerts/${b.dataset.read}/read`, { method: 'PUT' });
      b.closest('li').classList.remove('unread');
      b.remove();
      refreshAlertCount();
    };
  });
}

async function showAlerts() {
  const alerts = await api('/alerts');
  view.innerHTML = `
    <div class="page-head">
      <div><h1>Alerts</h1><p>Spikes, free-unit limits and due dates.</p></div>
      ${alerts.some((a) => !a.read) ? '<button class="btn ghost" id="read-all">Mark all as read</button>' : ''}
    </div>
    <section class="card">${alertList(alerts)}</section>`;
  bindAlertButtons();
  const all = document.getElementById('read-all');
  if (all) all.onclick = async () => { await api('/alerts/read-all', { method: 'PUT' }); route(); };
}

// ---------------- Scan / add a bill ----------------

async function showScan() {
  const meters = await api('/connections');
  if (meters.length === 0) {
    view.innerHTML = `
      <div class="page-head"><div><h1>Scan a bill</h1></div></div>
      <section class="card empty">${mascot('scanner', { size: 120 })}
        <h2>First, add your meter</h2>
        <p>Tell BillBuster about your electricity or water connection, then scan its bills.</p>
        <div class="actions"><a class="btn" href="#meters">Add a meter</a></div>
      </section>`;
    return;
  }
  const options = meters.map((m) => `<option value="${m.id}">${TYPE_ICON[m.type]} ${esc(meterName(m))}</option>`).join('');

  view.innerHTML = `
    <div class="page-head"><div><h1>Scan a bill</h1><p>Upload a photo or PDF. BillBuster reads it; you check the details.</p></div></div>
    <section class="grid two">
      <div class="card stack">
        <label>Which meter is this bill for?
          <select id="meter">${options}</select>
        </label>
        <div class="tabs" role="tablist" aria-label="How to add the bill">
          <button role="tab" id="tab-upload" aria-selected="true">Upload</button>
          <button role="tab" id="tab-manual" aria-selected="false">Type it in</button>
        </div>
        <div id="upload-pane">
          <label class="drop" id="drop" for="file">
            ${mascot('scanner', { size: 110 })}
            <strong>Drop your bill here, or click to choose</strong>
            <small>JPG, PNG or PDF, up to 10 MB</small>
          </label>
          <input id="file" type="file" accept="image/jpeg,image/png,application/pdf" class="sr-only">
        </div>
        <p id="scan-status" role="status" hidden></p>
        <form id="bill-form" class="form" hidden></form>
      </div>
      <aside class="card">
        <h2>How it works</h2>
        <ol>
          <li>Text is read from the bill (digital PDFs directly, photos with Tesseract OCR).</li>
          <li>Units, amount, dates and meter readings are found automatically.</li>
          <li>Anything it could not read is highlighted for you to fill in.</li>
          <li>When you save, BillBuster checks for spikes and updates the prediction.</li>
        </ol>
        <p class="sub">Tip: a straight, well-lit photo reads best.</p>
      </aside>
    </section>`;

  const status = document.getElementById('scan-status');
  const form = document.getElementById('bill-form');
  const meter = document.getElementById('meter');
  const fileInput = document.getElementById('file');
  const drop = document.getElementById('drop');
  const setStatus = (text, kind) => { status.textContent = text; status.className = `notice ${kind}`; status.hidden = !text; };

  const tabUpload = document.getElementById('tab-upload');
  const tabManual = document.getElementById('tab-manual');
  tabUpload.onclick = () => { selectTab(true); form.hidden = true; setStatus(''); };
  tabManual.onclick = () => {
    selectTab(false);
    setStatus('');
    renderBillForm(form, { connectionId: Number(meter.value) }, [], meters, 'create');
  };
  function selectTab(upload) {
    tabUpload.setAttribute('aria-selected', String(upload));
    tabManual.setAttribute('aria-selected', String(!upload));
    document.getElementById('upload-pane').hidden = !upload;
  }

  async function upload(file) {
    if (!file) return;
    const data = new FormData();
    data.append('connectionId', meter.value);
    data.append('file', file);
    form.hidden = true;
    setStatus(`Reading ${file.name}…`, 'info');
    try {
      const result = await api('/bills/upload', { method: 'POST', form: data });
      setStatus(result.needsReview
        ? 'Bill saved. Please fill in the highlighted details it could not read.'
        : 'Bill read successfully. Check the details and save.', result.needsReview ? 'info' : 'success');
      renderBillForm(form, result.bill, result.missingFields, meters, 'update');
    } catch (e) {
      setStatus(e.message, 'error');
    }
    fileInput.value = '';
  }
  fileInput.onchange = () => upload(fileInput.files[0]);
  drop.addEventListener('dragover', (e) => { e.preventDefault(); drop.classList.add('over'); });
  drop.addEventListener('dragleave', () => drop.classList.remove('over'));
  drop.addEventListener('drop', (e) => { e.preventDefault(); drop.classList.remove('over'); upload(e.dataTransfer.files[0]); });
}

const meterName = (m) => [m.nickname, m.provider, TYPE_NAME[m.type]].filter(Boolean).join(' · ');

/** The bill form, used after an upload (update), for typing a bill (create) and for editing (update). */
function renderBillForm(form, bill, missing, meters, mode, { onSaved } = {}) {
  const meter = meters.find((m) => m.id === bill.connectionId) ?? meters[0];
  const isWater = meter?.type === 'WATER';
  const field = (name, label, type, value, hint = '') => {
    const miss = missing.includes(name);
    return `<label class="${miss ? 'missing' : ''}">${label}
      ${miss ? '<span class="hint">Could not read this. Please fill it in.</span>' : hint ? `<span class="hint">${hint}</span>` : ''}
      <input name="${name}" type="${type}" ${type === 'number' ? 'step="0.01" min="0"' : ''} value="${esc(value ?? '')}"
        ${['billMonth', 'units', 'amount'].includes(name) ? 'required' : ''}></label>`;
  };
  form.hidden = false;
  form.innerHTML = `
    <h2>${mode === 'create' ? 'Bill details' : 'Check the details'}</h2>
    <div class="row">
      ${field('billMonth', 'Bill month', 'month', bill.billMonth ? bill.billMonth.slice(0, 7) : '')}
      ${field('amount', 'Amount (₹)', 'number', bill.amount)}
    </div>
    <div class="row">
      ${field('units', isWater ? 'Water used (kilolitres)' : 'Units used (kWh)', 'number', bill.units, isWater ? '1 kL = 1,000 litres' : '')}
      ${field('dueDate', 'Due date', 'date', bill.dueDate, 'Optional')}
    </div>
    <div class="row">
      ${field('prevReading', 'Previous meter reading', 'number', bill.prevReading, 'Optional')}
      ${field('currReading', 'Current meter reading', 'number', bill.currReading, 'Optional')}
    </div>
    <p class="notice error" role="alert" hidden></p>
    <div><button class="btn" type="submit">Save bill</button></div>`;

  form.onsubmit = async (e) => {
    e.preventDefault();
    const v = Object.fromEntries(new FormData(form));
    const num = (x) => (x === '' || x == null ? null : Number(x));
    const body = {
      connectionId: bill.connectionId ?? meter.id,
      billMonth: `${v.billMonth}-01`,
      units: num(v.units),
      amount: num(v.amount),
      prevReading: num(v.prevReading),
      currReading: num(v.currReading),
      dueDate: v.dueDate || null,
    };
    const error = form.querySelector('.notice.error');
    const button = form.querySelector('button[type=submit]');
    button.disabled = true;
    try {
      if (mode === 'create') await api('/bills', { method: 'POST', body });
      else await api(`/bills/${bill.id}`, { method: 'PUT', body });
      if (onSaved) onSaved();
      else {
        form.innerHTML = `<div class="empty">${mascot('engineer', { size: 100 })}<h2>Saved!</h2>
          <p>Your dashboard and prediction are updated.</p>
          <div class="actions"><a class="btn" href="#dashboard">See dashboard</a><a class="btn ghost" href="#history">See history</a></div></div>`;
      }
    } catch (err) {
      error.textContent = err.message;
      error.hidden = false;
      button.disabled = false;
    }
  };
  form.querySelector('input')?.focus();
}

// ---------------- History ----------------

async function showHistory(filter = 'ALL') {
  const [bills, meters, dash] = await Promise.all([api('/bills'), api('/connections'), api('/dashboard')]);
  // Spike status per bill comes from the dashboard (same rule as everywhere else)
  const points = new Map(dash.connections.flatMap((c) => c.history).map((p) => [p.billId, p]));
  const shown = bills.filter((b) => filter === 'ALL' || b.type === filter);

  view.innerHTML = `
    <div class="page-head">
      <div><h1>Bill history</h1><p>${bills.length} bills. Change shows usage against the 3 bills before it.</p></div>
      <div class="tabs" role="tablist" aria-label="Filter bills">
        ${['ALL', 'ELECTRICITY', 'WATER'].map((f) => `<button role="tab" data-filter="${f}" aria-selected="${f === filter}">
          ${f === 'ALL' ? 'All' : `${TYPE_ICON[f]} ${TYPE_NAME[f]}`}</button>`).join('')}
      </div>
    </div>
    <section class="card">
      ${shown.length === 0 ? `<div class="empty">${mascot('sleepy', { size: 100 })}<p>No bills here yet.</p>
        <div class="actions"><a class="btn" href="#scan">Add a bill</a></div></div>` : `
      <div class="table-wrap"><table>
        <thead><tr><th>Month</th><th>Type</th><th class="num">Used</th><th class="num">Amount</th><th class="num">Change</th>
          <th>Status</th><th>Added by</th><th><span class="sr-only">Actions</span></th></tr></thead>
        <tbody>${shown.map((b) => {
          const p = points.get(b.id);
          const status = !p ? '<span class="badge muted" title="Only the last 12 months are checked">—</span>'
            : p.spike ? '<span class="badge spike">⚠️ Spike</span>'
            : p.changePercent == null ? '<span class="badge muted">First bill</span>' : '<span class="badge ok">Normal</span>';
          return `<tr>
            <td>${fmt.month(b.billMonth)}</td>
            <td><span class="badge ${b.type === 'WATER' ? 'water' : 'elec'}">${TYPE_ICON[b.type]} ${TYPE_NAME[b.type]}</span></td>
            <td class="num">${fmt.units(b.type, b.units)}</td>
            <td class="num">${fmt.money(b.amount)}</td>
            <td class="num">${p ? fmt.percent(p.changePercent) || '—' : '—'}</td>
            <td>${status}</td>
            <td>${b.source === 'OCR' ? '📷 Scan' : '✍️ Typed'}</td>
            <td><button class="btn ghost small" data-edit="${b.id}">Edit</button>
                <button class="btn danger small" data-delete="${b.id}">Delete</button></td>
          </tr>`;
        }).join('')}</tbody>
      </table></div>`}
    </section>`;

  view.querySelectorAll('[data-filter]').forEach((b) => { b.onclick = () => showHistory(b.dataset.filter).catch(showError); });
  view.querySelectorAll('[data-edit]').forEach((b) => {
    b.onclick = () => {
      const bill = bills.find((x) => x.id === Number(b.dataset.edit));
      dialog.innerHTML = '<form class="form" method="dialog"></form><div class="dialog-actions"><button class="btn ghost" id="cancel">Cancel</button></div>';
      const form = dialog.querySelector('form');
      renderBillForm(form, bill, [], meters, 'update', { onSaved: () => { dialog.close(); showHistory(filter).catch(showError); } });
      dialog.querySelector('#cancel').onclick = () => dialog.close();
      dialog.showModal();
    };
  });
  view.querySelectorAll('[data-delete]').forEach((b) => {
    b.onclick = () => confirmDialog('Delete this bill?', 'Its alerts stay, but it is removed from the charts and predictions.', async () => {
      await api(`/bills/${b.dataset.delete}`, { method: 'DELETE' });
      showHistory(filter).catch(showError);
    });
  });
}

function showError(e) { view.innerHTML = `<p class="notice error" role="alert">${esc(e.message)}</p>`; }

function confirmDialog(title, text, onYes) {
  dialog.innerHTML = `<h2>${esc(title)}</h2><p>${esc(text)}</p><p class="notice error" role="alert" hidden></p>
    <div class="dialog-actions"><button class="btn ghost" id="no">Cancel</button><button class="btn danger" id="yes">Delete</button></div>`;
  dialog.querySelector('#no').onclick = () => dialog.close();
  dialog.querySelector('#yes').onclick = async (e) => {
    e.target.disabled = true;
    try { await onYes(); dialog.close(); } catch (err) {
      const box = dialog.querySelector('.notice');
      box.textContent = err.message; box.hidden = false; e.target.disabled = false;
    }
  };
  dialog.showModal();
}

// ---------------- Meters (connections) ----------------

async function showMeters() {
  const meters = await api('/connections');
  view.innerHTML = `
    <div class="page-head"><div><h1>Your meters</h1><p>Each electricity or water connection you get bills for.</p></div></div>
    <section class="grid two">
      <div class="card">
        <h2>Meters</h2>
        ${meters.length === 0 ? `<div class="empty">${mascot('sleepy', { size: 90 })}<p>No meters yet. Add one, or load sample bills from the dashboard.</p></div>` : `
        <ul class="list" style="margin-top:12px">${meters.map((m) => `
          <li>
            ${mascot(m.type === 'WATER' ? 'droplet' : 'spark', { size: 44 })}
            <div class="grow"><strong>${esc(m.nickname || TYPE_NAME[m.type])}</strong>
              <div class="meta">${TYPE_NAME[m.type]}${m.provider ? ` · ${esc(m.provider)}` : ''}${m.consumerNumber ? ` · No. ${esc(m.consumerNumber)}` : ''}</div></div>
            <button class="btn danger small" data-delete="${m.id}">Delete</button>
          </li>`).join('')}</ul>`}
      </div>
      <form class="card form" id="meter-form">
        <h2>Add a meter</h2>
        <label>Type <select name="type"><option value="ELECTRICITY">⚡ Electricity</option><option value="WATER">💧 Water</option></select></label>
        <label>Provider <span class="hint">For example BESCOM or BWSSB</span><input name="provider" list="providers"></label>
        <datalist id="providers"><option value="BESCOM"><option value="BWSSB"><option value="MESCOM"><option value="HESCOM"></datalist>
        <label>Consumer / account number <span class="hint">Optional, printed on the bill</span><input name="consumerNumber"></label>
        <label>Nickname <span class="hint">Optional, for example Home</span><input name="nickname"></label>
        <p class="notice error" role="alert" hidden></p>
        <div><button class="btn" type="submit">Add meter</button></div>
      </form>
    </section>`;

  const form = document.getElementById('meter-form');
  form.onsubmit = async (e) => {
    e.preventDefault();
    const body = Object.fromEntries(new FormData(form));
    try {
      await api('/connections', { method: 'POST', body });
      showMeters().catch(showError);
    } catch (err) {
      const box = form.querySelector('.notice');
      box.textContent = err.message; box.hidden = false;
    }
  };
  view.querySelectorAll('[data-delete]').forEach((b) => {
    b.onclick = () => confirmDialog('Delete this meter?', 'All of its bills are deleted too. This cannot be undone.', async () => {
      await api(`/connections/${b.dataset.delete}`, { method: 'DELETE' });
      showMeters().catch(showError);
    });
  });
}
