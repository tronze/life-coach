import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import Header from '../components/Header.jsx';
import ScheduleForm from '../components/ScheduleForm.jsx';
import { createSchedule } from '../api/lifecoach';
import { dateKey } from '../utils/schedules';

export default function ScheduleCreatePage() {
  const navigate = useNavigate();
  const location = useLocation();
  const [submitting, setSubmitting] = useState(false);
  const selectedDate = location.state?.date || dateKey(new Date());

  async function submit(payload) {
    setSubmitting(true);
    const schedule = await createSchedule(payload);
    navigate(`/schedule/${schedule.id}`, { replace: true });
  }

  return (
    <section>
      <Header title="새 일정" subtitle="일정 또는 할 일을 추가하세요." />
      <ScheduleForm
        initialSchedule={{ start_date: selectedDate, end_date: selectedDate, is_all_day: true, is_todo: false }}
        onSubmit={submit}
        submitting={submitting}
      />
    </section>
  );
}
