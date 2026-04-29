import { useMemo, useState } from 'react';
import DatePicker from 'react-datepicker';
import { ko } from 'date-fns/locale/ko';
import { Calendar, CheckCircle2, Clock, Save } from 'lucide-react';

function parseDate(value) {
  if (!value) return new Date();
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day);
}

function parseTime(value) {
  const date = new Date();
  const [hour = 9, minute = 0] = (value || '09:00').split(':').map(Number);
  date.setHours(hour, minute, 0, 0);
  return date;
}

function formatDate(date) {
  const year = date.getFullYear();
  const month = `${date.getMonth() + 1}`.padStart(2, '0');
  const day = `${date.getDate()}`.padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function formatTime(date) {
  const hour = `${date.getHours()}`.padStart(2, '0');
  const minute = `${date.getMinutes()}`.padStart(2, '0');
  return `${hour}:${minute}:00`;
}

export function toSchedulePayload(form) {
  return {
    title: form.title.trim(),
    memo: form.memo,
    start_date: formatDate(form.startDate),
    end_date: formatDate(form.endDate),
    start_time: form.is_all_day ? null : formatTime(form.startTime),
    end_time: form.is_all_day ? null : formatTime(form.endTime),
    is_all_day: form.is_all_day,
    is_todo: form.is_todo,
    todo_status: form.is_todo ? form.todo_status : 'pending',
  };
}

export function scheduleToForm(schedule) {
  return {
    title: schedule?.title || '',
    memo: schedule?.memo || '',
    startDate: parseDate(schedule?.start_date),
    endDate: parseDate(schedule?.end_date),
    startTime: parseTime(schedule?.start_time),
    endTime: parseTime(schedule?.end_time || schedule?.start_time || '10:00'),
    is_all_day: schedule?.is_all_day ?? true,
    is_todo: schedule?.is_todo ?? false,
    todo_status: schedule?.todo_status || 'pending',
  };
}

export default function ScheduleForm({ initialSchedule, mode = 'create', onSubmit, submitting = false }) {
  const initialForm = useMemo(() => scheduleToForm(initialSchedule), [initialSchedule]);
  const [form, setForm] = useState(initialForm);

  function update(field, value) {
    setForm((current) => {
      const next = { ...current, [field]: value };
      if (field === 'startDate' && next.endDate < value) {
        next.endDate = value;
      }
      return next;
    });
  }

  function submit(event) {
    event.preventDefault();
    onSubmit(toSchedulePayload(form));
  }

  return (
    <form className="form-stack schedule-form" onSubmit={submit}>
      <label>
        제목
        <input value={form.title} onChange={(event) => update('title', event.target.value)} required />
      </label>
      <label>
        메모
        <textarea value={form.memo} onChange={(event) => update('memo', event.target.value)} />
      </label>
      <div className="picker-grid">
        <label>
          <span><Calendar size={16} />시작 날짜</span>
          <DatePicker selected={form.startDate} onChange={(date) => update('startDate', date)} dateFormat="yyyy.MM.dd" locale={ko} />
        </label>
        <label>
          <span><Calendar size={16} />종료 날짜</span>
          <DatePicker selected={form.endDate} minDate={form.startDate} onChange={(date) => update('endDate', date)} dateFormat="yyyy.MM.dd" locale={ko} />
        </label>
      </div>
      <label className="toggle-row">
        <input type="checkbox" checked={form.is_all_day} onChange={(event) => update('is_all_day', event.target.checked)} />
        <span>하루 종일</span>
      </label>
      {!form.is_all_day && (
        <div className="picker-grid">
          <label>
            <span><Clock size={16} />시작 시간</span>
            <DatePicker selected={form.startTime} onChange={(date) => update('startTime', date)} showTimeSelect showTimeSelectOnly timeIntervals={15} timeCaption="시간" dateFormat="HH:mm" locale={ko} />
          </label>
          <label>
            <span><Clock size={16} />종료 시간</span>
            <DatePicker selected={form.endTime} onChange={(date) => update('endTime', date)} showTimeSelect showTimeSelectOnly timeIntervals={15} timeCaption="시간" dateFormat="HH:mm" locale={ko} />
          </label>
        </div>
      )}
      <label className="toggle-row">
        <input type="checkbox" checked={form.is_todo} onChange={(event) => update('is_todo', event.target.checked)} />
        <span>할 일</span>
      </label>
      {form.is_todo && mode === 'edit' && (
        <label>
          할 일 상태
          <select value={form.todo_status} onChange={(event) => update('todo_status', event.target.value)}>
            <option value="pending">미완</option>
            <option value="done">완료</option>
            <option value="canceled">취소</option>
          </select>
        </label>
      )}
      <button className="primary-button" type="submit" disabled={submitting}>
        {mode === 'edit' ? <Save size={18} /> : <CheckCircle2 size={18} />}
        {mode === 'edit' ? '변경사항 저장' : '일정 만들기'}
      </button>
    </form>
  );
}
