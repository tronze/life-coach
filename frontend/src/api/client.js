import axios from 'axios';

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8000/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: { 'Content-Type': 'application/json' },
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('lifecoach_access');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    if (error.response?.status !== 401) {
      throw error;
    }
    const refresh = localStorage.getItem('lifecoach_refresh');
    if (!refresh || error.config._retry) {
      throw error;
    }
    error.config._retry = true;
    const response = await axios.post(`${API_BASE_URL}/auth/token/refresh/`, { refresh });
    localStorage.setItem('lifecoach_access', response.data.access);
    error.config.headers.Authorization = `Bearer ${response.data.access}`;
    return api(error.config);
  },
);

export default api;
