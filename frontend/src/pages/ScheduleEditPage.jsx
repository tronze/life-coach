import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import Header from '../components/Header.jsx';
import ScheduleForm from '../components/ScheduleForm.jsx';
import { getSchedule, updateSchedule } from '../api/lifecoach';

export default function ScheduleEditPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [schedule, setSchedule] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    getSchedule(id).then(setSchedule).catch(() => navigate('/schedule', { replace: true }));
  }, [id, navigate]);

  async function submit(payload) {
    setSubmitting(true);
    const updated = await updateSchedule(id, payload);
    navigate(`/schedule/${updated.id}`, { replace: true });
  }

  if (!schedule) return null;

  return (
    <section>
      <Header title="일정 편집" subtitle={schedule.is_todo ? '할 일 상태도 여기서 변경할 수 있어요.' : '일정 내용을 수정하세요.'} />
      <ScheduleForm initialSchedule={schedule} mode="edit" onSubmit={submit} submitting={submitting} />
    </section>
  );
}
