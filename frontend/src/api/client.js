import axios from 'axios';

const apiClient = axios.create({
  baseURL: '/api',
  withCredentials: true,
  headers: {
    Accept: 'application/json',
  },
});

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

export async function fetchCsrfToken(signal) {
  const response = await apiClient.get('/auth/csrf', { signal });
  return { httpStatus: response.status, data: response.data };
}

export default apiClient;
