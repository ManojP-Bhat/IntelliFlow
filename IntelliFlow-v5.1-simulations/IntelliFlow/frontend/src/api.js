// All calls to the Spring Boot backend live in this one file.
const BASE = import.meta.env.VITE_API_URL || '';
const STORAGE_KEY = 'intelliflow_user';

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

export function getStoredUser() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY));
  } catch {
    return null;
  }
}
export function storeUser(user) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(user));
}
export function clearUser() {
  localStorage.removeItem(STORAGE_KEY);
}

async function request(path, options = {}) {
  const user = getStoredUser();
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  if (user?.token) headers.Authorization = `Bearer ${user.token}`;

  let res;
  try {
    res = await fetch(BASE + path, { ...options, headers });
  } catch {
    throw new ApiError(
      BASE
        ? 'Cannot reach the server. Check your internet connection and try again.'
        : 'Cannot reach the IntelliFlow backend. Make sure it is running on http://localhost:8080.',
      0
    );
  }
  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }
  if (!res.ok) {
    if (res.status === 401 && user) {
      clearUser(); // token expired or invalid
      window.dispatchEvent(new Event('intelliflow-logout'));
    }
    throw new ApiError(data?.message || `Request failed (${res.status}).`, res.status);
  }
  return data;
}

const post = (path, body) => request(path, { method: 'POST', body: JSON.stringify(body) });

export const api = {
  languages: () => request('/api/languages'),
  analyze: (language, code, problemTitle, useAi = true) => post('/api/reviews/analyze', { language, code, problemTitle, useAi }),
  reviews: () => request('/api/reviews'),
  review: (id) => request(`/api/reviews/${id}`),
  reviewCode: (id) => request(`/api/reviews/${id}/code`),
  dashboard: () => request('/api/dashboard'),
  login: (email, password) => post('/api/auth/login', { email, password }),
  register: (name, email, password) => post('/api/auth/register', { name, email, password }),
  learningList: () => request('/api/learning'),
  learning: (concept) => request(`/api/learning/${encodeURIComponent(concept)}`),
  growth: () => request('/api/charts/growth'),
  ask: (question, context, history) => post('/api/assistant/ask', { question, context, history }),
  assistantStatus: () => request('/api/assistant/status'),
  aiStatus: () => request('/api/ai/status'),
  aiTest: () => post('/api/ai/test', {}),
  algorithms: (n) => request(`/api/charts/algorithms?n=${n}`),
  compare: (names) => request(`/api/charts/compare?algorithms=${encodeURIComponent(names.join(','))}`),
};
