import api from './client';

export async function register(payload) {
  const response = await api.post('/auth/register/', payload);
  return response.data;
}

export async function login(email, password) {
  const response = await api.post('/auth/token/', { email, password });
  localStorage.setItem('lifecoach_access', response.data.access);
  localStorage.setItem('lifecoach_refresh', response.data.refresh);
  return response.data;
}

export async function getMe() {
  const response = await api.get('/auth/me/');
  return response.data;
}

export function logout() {
  localStorage.removeItem('lifecoach_access');
  localStorage.removeItem('lifecoach_refresh');
}
