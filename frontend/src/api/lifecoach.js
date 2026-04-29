import api from './client';

export async function getOnboardingQuestions() {
  const response = await api.get('/onboarding/questions/');
  return response.data;
}

export async function getOnboardingProfile() {
  const response = await api.get('/onboarding/profile/');
  return response.data;
}

export async function saveOnboardingProfile(payload) {
  const response = await api.put('/onboarding/profile/', payload);
  return response.data;
}

export async function getTodaySchedules() {
  const response = await api.get('/schedules/today/');
  return response.data;
}

export async function getMonthSchedules(year, month) {
  const response = await api.get('/schedules/month/', { params: { year, month } });
  return response.data;
}

export async function getSchedule(id) {
  const response = await api.get(`/schedules/${id}/`);
  return response.data;
}

export async function createSchedule(payload) {
  const response = await api.post('/schedules/', payload);
  return response.data;
}

export async function updateSchedule(id, payload) {
  const response = await api.patch(`/schedules/${id}/`, payload);
  return response.data;
}

export async function deleteSchedule(id) {
  await api.delete(`/schedules/${id}/`);
}

export async function updateTodoStatus(id, todoStatus) {
  const response = await api.patch(`/schedules/${id}/todo-status/`, { todo_status: todoStatus });
  return response.data;
}

export async function getHealthInsights() {
  const response = await api.get('/health/insights/');
  return response.data;
}

export async function getHealthMetrics() {
  const response = await api.get('/health/metrics/');
  return response.data;
}

export async function sendChatMessage(payload) {
  const response = await api.post('/chat/messages/', payload);
  return response.data;
}

export async function confirmChatAction(id, confirmed) {
  const response = await api.post(`/chat/actions/${id}/confirm/`, { confirmed });
  return response.data;
}
