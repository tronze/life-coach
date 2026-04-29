import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Link2, MessageCircle } from 'lucide-react';
import Header from '../components/Header.jsx';
import { getHealthInsights, getHealthMetrics } from '../api/lifecoach';

function translateInsight(text) {
  const messages = {
    'No health data has been recorded yet.': '아직 기록된 건강 데이터가 없어요.',
    'Add sleep data to receive sleep rhythm suggestions.': '수면 데이터를 추가하면 수면 리듬 제안을 받을 수 있어요.',
    'Mood stability will appear after heart-rate and mood data are added.': '심박수와 기분 데이터가 추가되면 기분 유지 상태가 표시돼요.',
    'Start with low-friction movement.': '부담이 적은 움직임부터 시작해 보세요.',
    'Stress is elevated; protect recovery windows.': '스트레스가 높은 편이에요. 회복 시간을 먼저 확보하세요.',
    'Stress looks manageable this week.': '이번 주 스트레스는 관리 가능한 수준이에요.',
    'Keep sleep and wake time within a 30-minute range for rhythm stability.': '취침과 기상 시간을 30분 범위 안에서 일정하게 유지해 보세요.',
    'Heart-rate mood signal is stable.': '심박 기반 기분 신호가 안정적이에요.',
    'Choose exercise intensity based on stress and mood state.': '스트레스와 기분 상태에 맞춰 운동 강도를 조절하세요.',
  };
  return messages[text] || text;
}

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

export default function HealthPage() {
  const navigate = useNavigate();
  const [insight, setInsight] = useState(null);
  const [hasHealthData, setHasHealthData] = useState(true);
  const [showConnectNote, setShowConnectNote] = useState(false);

  useEffect(() => {
    Promise.all([getHealthInsights(), getHealthMetrics()])
      .then(([insightData, metrics]) => {
        setInsight(insightData);
        setHasHealthData(metrics.length > 0);
      })
      .catch(() => {});
  }, []);

  return (
    <section className="health-page">
      <Header title="건강" subtitle="스트레스, 수면, 기분, 움직임을 확인해요." />
      {insight && (
        <>
          <div className="stress-panel">
            {!hasHealthData && (
              <button
                className="health-connect-button"
                onClick={() => setShowConnectNote(true)}
                type="button"
              >
                <Link2 size={18} />
                지금 연동하세요!
              </button>
            )}
            {showConnectNote && (
              <div className="health-connect-note">
                스마트 워치와 헬스 앱 데이터를 LifeCoach가 활용하는 연동 화면으로 이어질 예정입니다.
              </div>
            )}
            <div className="metric-ring">
              <span>{insight.stress.average_score}</span>
              <small>스트레스</small>
            </div>
            <p className="stress-caption">{translateInsight(insight.stress.message)}</p>
          </div>
          <div className="insight-grid">
            <article><h2>기분</h2><p>{translateInsight(insight.mood.message)}</p></article>
            <article><h2>수면</h2><p>{translateInsight(insight.sleep.message)}</p></article>
            <article><h2>스트레스 시간대</h2><p>{insight.stress.peak_window || '데이터가 더 필요해요'}</p></article>
            <article><h2>운동 추천</h2><p>{insight.exercise.recommendations.map(translateRecommendation).join(', ')}</p></article>
          </div>
          <button className="primary-button" onClick={() => navigate('/chat', { state: { prompt: '1주일 운동 일정을 할 일로 만들 수 있게 도와줘.' } })} type="button">
            <MessageCircle size={18} />
            운동 일정 만들기
          </button>
          <div className="health-tracking-block">
            <div className="section-title">주간 운동 추적</div>
            <p className="empty-text">코치가 주간 운동 계획을 만들면 운동 할 일이 여기에 표시돼요.</p>
          </div>
        </>
      )}
    </section>
  );
}
