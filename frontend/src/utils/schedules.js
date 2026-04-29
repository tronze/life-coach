export function dateKey(date) {
  const year = date.getFullYear();
  const month = `${date.getMonth() + 1}`.padStart(2, '0');
  const day = `${date.getDate()}`.padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function parseDateKey(value) {
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day);
}

export function isScheduleOnDate(schedule, key) {
  return schedule.start_date <= key && schedule.end_date >= key;
}

export function timeValue(schedule) {
  if (schedule.is_all_day) return '00:00:00';
  return schedule.start_time || '23:59:59';
}

export function sortTodos(todos) {
  const statusRank = { pending: 0, done: 1, canceled: 1 };
  return [...todos].sort((a, b) => {
    const statusDiff = (statusRank[a.todo_status] ?? 2) - (statusRank[b.todo_status] ?? 2);
    if (statusDiff) return statusDiff;
    return timeValue(a).localeCompare(timeValue(b));
  });
}

export function sortEvents(events) {
  return [...events].sort((a, b) => {
    if (a.is_all_day !== b.is_all_day) return a.is_all_day ? -1 : 1;
    return timeValue(a).localeCompare(timeValue(b));
  });
}

export function formatScheduleTime(schedule) {
  if (schedule.is_all_day) return '하루 종일';
  return `${schedule.start_time?.slice(0, 5)} - ${schedule.end_time?.slice(0, 5)}`;
}

export function formatTodoStatus(status) {
  const labels = {
    pending: '미완',
    done: '완료',
    canceled: '취소',
  };
  return labels[status] || status;
}
