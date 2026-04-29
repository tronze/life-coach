import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import Header from '../components/Header.jsx';
import { getOnboardingQuestions, saveOnboardingProfile } from '../api/lifecoach';

const questionLabels = {
  age: '나이를 알려주세요.',
  gender: '성별을 선택해 주세요.',
  occupation_type: '평소 어떤 일을 하거나 어떤 생활 패턴을 가지고 있나요?',
  bedtime: '보통 몇 시에 잠드나요?',
  wake_time: '보통 몇 시에 일어나나요?',
  free_time_windows: '주로 여유가 생기는 시간대를 적어주세요. 여러 개면 쉼표로 구분해 주세요.',
  fatigue_level: '요즘 피로도를 1부터 10 사이로 표현하면 어느 정도인가요?',
  stress_sources: '주요 스트레스 원인을 적어주세요. 여러 개면 쉼표로 구분해 주세요.',
  improvement_goals: '가장 개선하고 싶은 것을 적어주세요. 여러 개면 쉼표로 구분해 주세요.',
};

const choiceLabels = {
  female: '여성',
  male: '남성',
  non_binary: '논바이너리',
  prefer_not_to_say: '답변하지 않음',
};

export default function OnboardingPage() {
  const navigate = useNavigate();
  const [questions, setQuestions] = useState([]);
  const [step, setStep] = useState(0);
  const [answers, setAnswers] = useState({});
  const current = questions[step];

  useEffect(() => {
    getOnboardingQuestions().then((data) => setQuestions(data.questions)).catch(() => {});
  }, []);

  function parseValue(question, value) {
    if (question.answer_type === 'number' || question.answer_type === 'scale') return Number(value);
    if (question.answer_type === 'multi_text') return value.split(',').map((item) => item.trim()).filter(Boolean);
    return value;
  }

  async function submit(event) {
    event.preventDefault();
    const value = event.currentTarget.answer.value;
    const nextAnswers = { ...answers, [current.field]: parseValue(current, value) };
    setAnswers(nextAnswers);
    event.currentTarget.reset();
    if (step + 1 < questions.length) {
      setStep(step + 1);
      return;
    }
    await saveOnboardingProfile({ ...nextAnswers, interests: [] });
    navigate('/', { replace: true });
  }

  if (!current) return null;

  return (
    <section className="onboarding-screen">
      <Header title="온보딩" subtitle={`${step + 1} / ${questions.length}`} />
      <div className="bubble assistant">{questionLabels[current.field] || current.question}</div>
      <form className="chat-form onboarding-form" onSubmit={submit}>
        {current.choices ? (
          <select name="answer" required>
            {current.choices.map((choice) => <option key={choice} value={choice}>{choiceLabels[choice] || choice}</option>)}
          </select>
        ) : (
          <input name="answer" type={current.answer_type === 'time' ? 'time' : 'text'} min="1" max="10" required />
        )}
        <button className="primary-button" type="submit">다음</button>
      </form>
    </section>
  );
}
