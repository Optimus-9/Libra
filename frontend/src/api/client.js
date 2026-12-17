import axios from 'axios';

let csrfState = {
  headerName: 'X-CSRF-TOKEN',
  token: null,
};

let unauthorizedHandler = null;

const apiClient = axios.create({
  baseURL: '/api',
  withCredentials: true,
  headers: {
    Accept: 'application/json',
  },
});

const MUTATING_METHODS = new Set(['post', 'put', 'patch', 'delete']);

apiClient.interceptors.request.use((config) => {
  const method = (config.method || 'get').toLowerCase();
  if (MUTATING_METHODS.has(method) && csrfState.token) {
    config.headers = config.headers || {};
    config.headers[csrfState.headerName || 'X-CSRF-TOKEN'] = csrfState.token;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const url = error?.config?.url || '';
    if (
      status === 401 &&
      !url.includes('/auth/me') &&
      !url.includes('/auth/login') &&
      typeof unauthorizedHandler === 'function'
    ) {
      unauthorizedHandler();
    }
    return Promise.reject(error);
  }
);

export function setUnauthorizedHandler(fn) {
  unauthorizedHandler = fn;
}

export function clearCsrfToken() {
  csrfState = { headerName: 'X-CSRF-TOKEN', token: null };
}

export async function refreshCsrfToken(signal) {
  const response = await apiClient.get('/auth/csrf', { signal });
  csrfState = {
    headerName: response.data?.headerName || 'X-CSRF-TOKEN',
    token: response.data?.token || null,
  };
  return csrfState;
}

export function normalizeApiError(error, fallback = 'Something went wrong. Please try again.') {
  if (axios.isCancel(error)) {
    return { cancelled: true, status: 0, code: 'CANCELLED', message: '', fieldErrors: {} };
  }
  const response = error?.response;
  if (!response) {
    return {
      cancelled: false,
      status: 0,
      code: 'NETWORK_ERROR',
      message: 'Unable to reach the Libra backend server. Verify it is running and retry.',
      fieldErrors: {},
    };
  }
  const payload = response.data || {};
  return {
    cancelled: false,
    status: response.status,
    code: payload.code || 'API_ERROR',
    message: payload.message || fallback,
    fieldErrors: payload.fieldErrors || {},
  };
}

// Health
export async function fetchApplicationHealth(signal) {
  const response = await apiClient.get('/health', { signal });
  return { httpStatus: response.status, data: response.data };
}

export async function fetchDatabaseHealth(signal) {
  const response = await apiClient.get('/health/db', {
    signal,
    validateStatus: (status) => status === 200 || status === 503,
  });
  return { httpStatus: response.status, data: response.data };
}

// Auth
export async function fetchCurrentUser(signal) {
  const response = await apiClient.get('/auth/me', { signal });
  return response.data;
}

export async function loginWithCredentials(email, password) {
  if (!csrfState.token) {
    await refreshCsrfToken();
  }
  const body = new URLSearchParams();
  body.set('email', email);
  body.set('password', password);
  await apiClient.post('/auth/login', body, {
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
    },
  });
  await refreshCsrfToken();
  return fetchCurrentUser();
}

export async function logoutSession() {
  if (!csrfState.token) {
    await refreshCsrfToken();
  }
  await apiClient.post('/auth/logout');
  clearCsrfToken();
  await refreshCsrfToken();
}

// Catalogue & Book Management
export async function fetchBooks(params = {}, signal) {
  const cleanParams = {};
  if (params.q && params.q.trim()) cleanParams.q = params.q.trim();
  if (params.category) cleanParams.category = params.category;
  if (params.availableOnly) cleanParams.availableOnly = true;
  if (params.includeArchived) cleanParams.includeArchived = true;
  cleanParams.page = params.page ?? 0;
  cleanParams.size = params.size ?? 20;
  if (params.sort) cleanParams.sort = params.sort;
  const response = await apiClient.get('/books', { params: cleanParams, signal });
  return response.data;
}

export async function fetchBookCategories(signal) {
  const response = await apiClient.get('/books/categories', { signal });
  return response.data;
}

export async function fetchCatalogueSummary(signal) {
  const response = await apiClient.get('/books/summary', { signal });
  return response.data;
}

export async function fetchBookById(id, signal) {
  const response = await apiClient.get(`/books/${encodeURIComponent(id)}`, { signal });
  return response.data;
}

export async function createBook(payload) {
  const response = await apiClient.post('/books', payload);
  return response.data;
}

export async function updateBookMetadata(id, payload) {
  const response = await apiClient.put(`/books/${encodeURIComponent(id)}`, payload);
  return response.data;
}

export async function adjustBookStock(id, totalCopies) {
  const response = await apiClient.patch(`/books/${encodeURIComponent(id)}/stock`, {
    totalCopies,
  });
  return response.data;
}

export async function archiveBook(id) {
  await apiClient.delete(`/books/${encodeURIComponent(id)}`);
}

// Student Management (Librarian)
export async function fetchStudents(params = {}, signal) {
  const cleanParams = {
    page: params.page ?? 0,
    size: params.size ?? 20,
  };
  if (params.q && params.q.trim()) {
    cleanParams.q = params.q.trim();
  }
  const response = await apiClient.get('/students', { params: cleanParams, signal });
  return response.data;
}

export async function createStudent(payload) {
  const response = await apiClient.post('/students', payload);
  return response.data;
}

export async function updateStudentProfile(id, payload) {
  const response = await apiClient.put(`/students/${encodeURIComponent(id)}`, payload);
  return response.data;
}

// Circulation & Fines
export async function fetchMyLoans(params = {}, signal) {
  const cleanParams = {};
  if (params.status) cleanParams.status = params.status;
  const response = await apiClient.get('/loans/me', { params: cleanParams, signal });
  return response.data;
}

export async function fetchStudentDashboard(signal) {
  const response = await apiClient.get('/student/dashboard', { signal });
  return response.data;
}

export async function fetchLoans(params = {}, signal) {
  const cleanParams = {
    page: params.page ?? 0,
    size: params.size ?? 20,
  };
  if (params.status) cleanParams.status = params.status;
  if (params.overdueOnly) cleanParams.overdueOnly = true;
  if (params.unsettledFineOnly) cleanParams.unsettledFineOnly = true;
  if (params.studentId) cleanParams.studentId = params.studentId;
  if (params.bookId) cleanParams.bookId = params.bookId;
  if (params.q && params.q.trim()) cleanParams.q = params.q.trim();
  const response = await apiClient.get('/loans', { params: cleanParams, signal });
  return response.data;
}

export async function fetchCirculationSummary(signal) {
  const response = await apiClient.get('/loans/summary', { signal });
  return response.data;
}

export async function issueLoan(payload) {
  const response = await apiClient.post('/loans/issue', payload);
  return response.data;
}

export async function returnLoan(loanId) {
  const response = await apiClient.post(`/loans/${encodeURIComponent(loanId)}/return`);
  return response.data;
}

export async function renewLoan(loanId) {
  const response = await apiClient.post(`/loans/${encodeURIComponent(loanId)}/renew`);
  return response.data;
}

export async function settleLoanFine(loanId) {
  const response = await apiClient.post(`/loans/${encodeURIComponent(loanId)}/settle-fine`);
  return response.data;
}

// Recommendations & Analytics (Phase 3)
export async function fetchRecommendations(signal) {
  const response = await apiClient.get('/recommendations', { signal });
  return response.data;
}

export async function fetchAnalytics(signal) {
  const response = await apiClient.get('/analytics', { signal });
  return response.data;
}

// Reservations (Phase 4)
export async function fetchMyReservations(signal) {
  const response = await apiClient.get('/reservations/me', { signal });
  return response.data;
}

export async function createReservation(bookId) {
  const response = await apiClient.post('/reservations', { bookId });
  return response.data;
}

export async function cancelReservation(reservationId) {
  await apiClient.delete(`/reservations/${encodeURIComponent(reservationId)}`);
}

export async function fetchReservations(params = {}, signal) {
  const cleanParams = {
    page: params.page ?? 0,
    size: params.size ?? 20,
  };
  if (params.bookId) cleanParams.bookId = params.bookId;
  if (params.status) cleanParams.status = params.status;
  if (params.q && params.q.trim()) cleanParams.q = params.q.trim();
  const response = await apiClient.get('/reservations', { params: cleanParams, signal });
  return response.data;
}

// Notifications (Phase 4)
export async function fetchMyNotifications(signal) {
  const response = await apiClient.get('/notifications/me', { signal });
  return response.data;
}

// Reading Insights & Preferences (Phase 4)
export async function fetchReadingInsights(signal) {
  const response = await apiClient.get('/reading-insights/me', { signal });
  return response.data;
}

export async function updateMyPreferences(payload) {
  const response = await apiClient.patch('/students/me/preferences', payload);
  return response.data;
}

export default apiClient;
