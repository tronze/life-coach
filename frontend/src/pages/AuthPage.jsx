import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { login, register } from '../api/auth';
import { useAuth } from '../auth/AuthContext.jsx';

export default function AuthPage() {
  const navigate = useNavigate();
  const { refreshUser } = useAuth();
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ email: '', password: '', name: '' });
  const [error, setError] = useState('');

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    try {
      if (mode === 'register') {
        await register(form);
      }
      await login(form.email, form.password);
      await refreshUser();
      navigate(mode === 'register' ? '/onboarding' : '/', { replace: true });
    } catch (err) {
      setError(err.response?.data?.detail || '이메일과 비밀번호를 확인해 주세요.');
    }
  }

  return (
    <section className="auth-screen">
      <div>
        <p className="eyebrow">LifeCoach</p>
        <h1>{mode === 'login' ? '다시 만나 반가워요' : '코칭을 시작해 볼까요'}</h1>
      </div>
      <form className="form-stack" onSubmit={handleSubmit}>
        {mode === 'register' && (
          <label>
            이름
            <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
          </label>
        )}
        <label>
          이메일
          <input type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
        </label>
        <label>
          비밀번호
          <input type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} minLength={8} required />
        </label>
        {error && <p className="error-text">{error}</p>}
        <button className="primary-button" type="submit">{mode === 'login' ? '로그인' : '회원가입'}</button>
      </form>
      <button className="text-button" type="button" onClick={() => setMode(mode === 'login' ? 'register' : 'login')}>
        {mode === 'login' ? '계정 만들기' : '이미 계정이 있어요'}
      </button>
    </section>
  );
}
