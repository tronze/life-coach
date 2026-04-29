import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ChevronDown, ChevronLeft, ChevronRight, ChevronUp, Plus } from 'lucide-react';
import Header from '../components/Header.jsx';
import SwipeTodoItem from '../components/SwipeTodoItem.jsx';
import { getMonthSchedules, updateTodoStatus } from '../api/lifecoach';
import { dateKey, isScheduleOnDate, sortEvents, sortTodos, formatScheduleTime } from '../utils/schedules';

function buildMonthDays(anchorDate) {
  const year = anchorDate.getFullYear();
  const month = anchorDate.getMonth();
  const first = new Date(year, month, 1);
  const last = new Date(year, month + 1, 0);
  const leading = first.getDay();
  const days = [];
  for (let index = 0; index < leading; index += 1) {
    days.push(null);
  }
  for (let day = 1; day <= last.getDate(); day += 1) {
    days.push(new Date(year, month, day));
  }
  while (days.length % 7 !== 0) {
    days.push(null);
  }
  return days;
}

function buildWeekDays(selectedDate) {
  const start = new Date(selectedDate);
  start.setDate(selectedDate.getDate() - selectedDate.getDay());
  return Array.from({ length: 7 }, (_, index) => {
    const day = new Date(start);
    day.setDate(start.getDate() + index);
    return day;
  });
}

export default function SchedulePage() {
  const navigate = useNavigate();
  const [anchorDate, setAnchorDate] = useState(new Date());
  const [selectedDate, setSelectedDate] = useState(new Date());
  const [isCalendarExpanded, setIsCalendarExpanded] = useState(false);
  const [month, setMonth] = useState({ schedules: [] });

  async function load(targetDate = anchorDate) {
    const data = await getMonthSchedules(targetDate.getFullYear(), targetDate.getMonth() + 1);
    setMonth(data);
  }

  useEffect(() => {
    load(anchorDate).catch(() => {});
  }, [anchorDate]);

  const selectedKey = dateKey(selectedDate);
  const days = useMemo(
    () => (isCalendarExpanded ? buildMonthDays(anchorDate) : buildWeekDays(selectedDate)),
    [anchorDate, isCalendarExpanded, selectedDate],
  );
  const selectedSchedules = month.schedules.filter((schedule) => isScheduleOnDate(schedule, selectedKey));
  const todos = sortTodos(selectedSchedules.filter((schedule) => schedule.is_todo));
  const events = sortEvents(selectedSchedules.filter((schedule) => !schedule.is_todo));

  function moveMonth(delta) {
    const next = new Date(anchorDate.getFullYear(), anchorDate.getMonth() + delta, 1);
    setAnchorDate(next);
    setSelectedDate(next);
    setIsCalendarExpanded(true);
  }

  function selectDate(day) {
    setSelectedDate(day);
    setIsCalendarExpanded(false);
    if (day.getFullYear() !== anchorDate.getFullYear() || day.getMonth() !== anchorDate.getMonth()) {
      setAnchorDate(new Date(day.getFullYear(), day.getMonth(), 1));
    }
  }

  async function changeTodoStatus(id, status) {
    await updateTodoStatus(id, status);
    await load(anchorDate);
  }

  return (
    <section>
      <Header title="일정" subtitle="날짜를 눌러 일정을 확인하세요." />
      <div className="schedule-toolbar">
        <button aria-label="이전 달" onClick={() => moveMonth(-1)} type="button"><ChevronLeft size={20} /></button>
        <strong>{anchorDate.getFullYear()}.{`${anchorDate.getMonth() + 1}`.padStart(2, '0')}</strong>
        <button aria-label="다음 달" onClick={() => moveMonth(1)} type="button"><ChevronRight size={20} /></button>
      </div>
      <div className="weekday-row">
        {['일', '월', '화', '수', '목', '금', '토'].map((day, index) => <span key={`${day}-${index}`}>{day}</span>)}
      </div>
      <div className="month-grid">
        {days.map((day, index) => {
          if (!day) return <div className="day-cell empty" key={`empty-${index}`} />;
          const key = dateKey(day);
          const count = month.schedules.filter((item) => isScheduleOnDate(item, key)).length;
          const isSelected = key === selectedKey;
          const isOutsideMonth = day.getMonth() !== anchorDate.getMonth();
          return (
            <button className={`day-cell ${count ? 'has-item' : ''} ${isSelected ? 'selected' : ''} ${isOutsideMonth ? 'outside-month' : ''}`} key={key} onClick={() => selectDate(day)} type="button">
              {day.getDate()}
              {count > 0 && <small>{count}</small>}
            </button>
          );
        })}
      </div>
      <button className="calendar-toggle" onClick={() => setIsCalendarExpanded((value) => !value)} type="button">
        {isCalendarExpanded ? <ChevronUp size={18} /> : <ChevronDown size={18} />}
        {isCalendarExpanded ? '선택한 주만 보기' : '월 전체 보기'}
      </button>
      <div className="selected-day-header">
        <div>
          <div className="section-title">선택한 날짜</div>
          <strong>{selectedKey}</strong>
        </div>
        <button className="icon-text-button" onClick={() => navigate('/schedule/new', { state: { date: selectedKey } })} type="button">
          <Plus size={18} />추가
        </button>
      </div>
      <div className="segmented-block">
        <div className="section-title">할 일</div>
        {todos.length === 0 && <p className="empty-text">이 날짜에는 할 일이 없어요.</p>}
        {todos.map((todo) => (
          <SwipeTodoItem key={todo.id} todo={todo} onOpen={(id) => navigate(`/schedule/${id}`)} onStatusChange={changeTodoStatus} />
        ))}
      </div>
      <div className="segmented-block">
        <div className="section-title">일정</div>
        {events.length === 0 && <p className="empty-text">이 날짜에는 일정이 없어요.</p>}
        {events.map((event) => (
          <button className="schedule-row" key={event.id} onClick={() => navigate(`/schedule/${event.id}`)} type="button">
            <span>
              <strong>{event.title}</strong>
              <small>{formatScheduleTime(event)}</small>
            </span>
          </button>
        ))}
      </div>
    </section>
  );
}
