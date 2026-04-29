import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Edit3, Trash2 } from 'lucide-react';
import Header from '../components/Header.jsx';
import { deleteSchedule, getSchedule } from '../api/lifecoach';
import { formatScheduleTime, formatTodoStatus } from '../utils/schedules';

const statusLabels = {
  pending: '미완',
  done: '완료',
  canceled: '취소',
};

export default function ScheduleDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [schedule, setSchedule] = useState(null);

  useEffect(() => {
    getSchedule(id).then(setSchedule).catch(() => navigate('/schedule', { replace: true }));
  }, [id, navigate]);

  async function remove() {
    await deleteSchedule(id);
    navigate('/schedule', { replace: true });
  }

  if (!schedule) return null;

  return (
    <section>
      <Header title="일정 상세" subtitle={schedule.is_todo ? '할 일 항목' : '일반 일정'} />
      <article className={`detail-panel status-${schedule.todo_status}`}>
        <div className="detail-title-row">
          <h2>{schedule.title}</h2>
          {schedule.is_todo && <em>{statusLabels[schedule.todo_status]}</em>}
        </div>
        <dl>
          <div><dt>날짜</dt><dd>{schedule.start_date}{schedule.end_date !== schedule.start_date ? ` - ${schedule.end_date}` : ''}</dd></div>
          <div><dt>시간</dt><dd>{formatScheduleTime(schedule)}</dd></div>
          <div><dt>유형</dt><dd>{schedule.is_todo ? `할 일 (${formatTodoStatus(schedule.todo_status)})` : '일정'}</dd></div>
          {schedule.memo && <div><dt>메모</dt><dd>{schedule.memo}</dd></div>}
        </dl>
      </article>
      <div className="action-stack">
        <button className="primary-button" onClick={() => navigate(`/schedule/${id}/edit`)} type="button"><Edit3 size={18} />편집</button>
        <button className="danger-button" onClick={remove} type="button"><Trash2 size={18} />삭제</button>
      </div>
    </section>
  );
}
