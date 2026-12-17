// Talks to the Spring Boot backend. The website is served by the same server, so URLs start with /api.
// The login token is kept in localStorage and sent as "Authorization: Bearer <token>".

const TOKEN = 'billbuster.token';
const NAME = 'billbuster.name';

export const session = {
  get token() { return localStorage.getItem(TOKEN); },
  get name() { return localStorage.getItem(NAME) ?? ''; },
  save(auth) {
    localStorage.setItem(TOKEN, auth.token);
    localStorage.setItem(NAME, auth.name);
  },
  clear() {
    localStorage.removeItem(TOKEN);
    localStorage.removeItem(NAME);
  },
};

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

/** Calls the API and returns the JSON. Throws ApiError with the server's message on failure. */
export async function api(path, { method = 'GET', body, form } = {}) {
  const headers = {};
  if (session.token) headers.Authorization = `Bearer ${session.token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  let res;
  try {
    res = await fetch(`/api${path}`, {
      method,
      headers,
      body: form ?? (body !== undefined ? JSON.stringify(body) : undefined),
    });
  } catch {
    throw new ApiError(0, 'Cannot reach the BillBuster server. Is it running?');
  }

  if (res.status === 401 && !path.startsWith('/auth/')) {
    session.clear();
    location.href = '/index.html?expired=1';
    throw new ApiError(401, 'Please log in again.');
  }
  if (res.status === 204) return null;

  const data = await res.json().catch(() => null);
  if (!res.ok) throw new ApiError(res.status, data?.message ?? `Something went wrong (${res.status})`);
  return data;
}

// ---- Formatting helpers shared by the pages ----

const rupee = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 });
const plain = new Intl.NumberFormat('en-IN', { maximumFractionDigits: 1 });

export const fmt = {
  money: (v) => (v == null ? '—' : rupee.format(v)),
  num: (v) => (v == null ? '—' : plain.format(v)),
  /** Water is stored in kilolitres (kL); people understand litres better. */
  litres: (kl) => (kl == null ? '—' : `${plain.format(kl * 1000)} L`),
  units: (type, v) => (type === 'WATER' ? fmt.litres(v) : v == null ? '—' : `${plain.format(v)} kWh`),
  percent: (v) => (v == null ? '' : `${v > 0 ? '+' : ''}${plain.format(v)}%`),
  month: (iso) => (iso ? new Date(`${iso}T00:00:00`).toLocaleDateString('en-IN', { month: 'short', year: 'numeric' }) : '—'),
  shortMonth: (iso) => new Date(`${iso}T00:00:00`).toLocaleDateString('en-IN', { month: 'short' }),
  date: (iso) => (iso ? new Date(iso).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' }) : '—'),
};

/** Escapes text before putting it into HTML. */
export function esc(value) {
  return String(value ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
}
