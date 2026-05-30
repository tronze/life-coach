import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BatteryMedium, Coffee, HeartPulse, LogOut, MessageCircle, Sparkles } from 'lucide-react';
import Header from '../components/Header.jsx';
import SwipeTodoItem from '../components/SwipeTodoItem.jsx';
import { getHealthInsights, getTodaySchedules, updateTodoStatus } from '../api/lifecoach';
import { useAuth } from '../auth/AuthContext.jsx';
import { sortTodos } from '../utils/schedules';

function translateRecommendation(text) {
  const recommendations = {
    '20-minute light walk': '20분 가벼운 산책',
    '5-minute breathing break': '5분 호흡 휴식',
    '30-minute zone 2 walk': '30분 저강도 걷기',
    '10-minute mobility routine': '10분 모빌리티 루틴',
    '15-minute recovery walk': '15분 회복 산책',
    'guided breathing': '가이드 호흡',
    'gentle stretching': '가벼운 스트레칭',
    'interval walk': '인터벌 걷기',
    'bodyweight circuit': '맨몸 운동 서킷',
    'light jog': '가벼운 조깅',
  };
  return recommendations[text] || text;
}

function buildCoachCards(today, healthInsight) {
  const totalItems = today.todos.length + today.events.length;
  const pendingTodos = today.todos.filter((todo) => todo.todo_status === 'pending').length;
  const baseStress = healthInsight?.stress?.average_score || 42;
  const expectedStress = Math.min(100, Math.round(baseStress + pendingTodos * 5 + today.events.length * 4));
  const breakHours = expectedStress >= 75 ? 1.5 : expectedStress >= 55 ? 2 : 3;
  const peakWindow = healthInsight?.stress?.peak_window || (totalItems >= 4 ? '오후 늦게' : '유동적');
  const exercise = translateRecommendation(healthInsight?.exercise?.recommendations?.[0] || '10분 산책');
  const restIdea = expectedStress >= 70 ? '호흡 정리와 가벼운 스트레칭' : '짧은 산책, 물 마시기, 화면 쉬기';

  return [
    {
      id: 'stress',
      icon: HeartPulse,
      label: '예상 스트레스',
      value: `${expectedStress}/100`,
      detail: peakWindow === '유동적' ? '오늘은 여유를 조금 남겨두세요.' : `${peakWindow}에 무리가 올 수 있어요.`,
    },
    {
      id: 'breaks',
      icon: Coffee,
      label: '휴식 리듬',
      value: `${breakHours}시간마다`,
      detail: pendingTodos > 2 ? '다음 할 일 전에 한 번 쉬어가세요.' : '짧고 규칙적인 휴식이 좋아요.',
    },
    {
      id: 'rest',
      icon: BatteryMedium,
      label: '휴식 때 추천',
      value: restIdea,
      detail: '또 다른 일이 아니라 회복에 집중해요.',
    },
    {
      id: 'move',
      icon: Sparkles,
      label: '추천 움직임',
      value: exercise,
      detail: '오늘 에너지에 맞춰 강도를 조절하세요.',
    },
  ];
}

export default function HomePage() {
  const navigate = useNavigate();
  const { logout } = useAuth();
  const [today, setToday] = useState({ todos: [], events: [] });
  const [healthInsight, setHealthInsight] = useState(null);

  useEffect(() => {
    Promise.all([getTodaySchedules(), getHealthInsights()])
      .then(([todayData, insightData]) => {
        setToday(todayData);
        setHealthInsight(insightData);
      })
      .catch(() => setToday({ todos: [], events: [] }));
  }, []);

  async function changeTodoStatus(id, status) {
    await updateTodoStatus(id, status);
    setToday((current) => ({
      ...current,
      todos: current.todos.map((todo) => (todo.id === id ? { ...todo, todo_status: status } : todo)),
    }));
  }

  return (
    <section className="home-page">
      <div className="home-hero">
        <div className="home-title-row">
          <Header title="LifeCoach" subtitle="오늘 할 일을 단순하게 정리해요." />
          <button className="logout-button" onClick={logout} type="button" aria-label="로그아웃">
            <LogOut size={18} />
          </button>
        </div>
        <button className="chat-input-button" onClick={() => navigate('/chat')} type="button">
          <MessageCircle size={20} />
          <span>LifeCoach에게 무엇이든 물어보기...</span>
        </button>
      </div>
      <div className="coach-card-rail" aria-label="오늘 코칭 카드">
        {buildCoachCards(today, healthInsight).map(({ id, icon: Icon, label, value, detail }) => (
          <article className="coach-card" key={id}>
            <div className="coach-card-icon"><Icon size={18} /></div>
            <p>{label}</p>
            <strong>{value}</strong>
            <small>{detail}</small>
          </article>
        ))}
      </div>
      <div className="home-section-header">
        <div>
          <div className="section-title">오늘 할 일</div>
          <strong>{today.todos.length}개</strong>
        </div>
      </div>
      <div className="list-stack home-todo-list">
        {today.todos.length === 0 && <p className="empty-text">아직 할 일이 없어요.</p>}
        {sortTodos(today.todos).map((todo) => (
          <SwipeTodoItem
            key={todo.id}
            todo={todo}
            onOpen={(id) => navigate(`/schedule/${id}`)}
            onStatusChange={changeTodoStatus}
          />
        ))}
      </div>
    </section>
  );
}
