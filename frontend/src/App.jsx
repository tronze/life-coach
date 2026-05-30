import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { Activity, CalendarDays, Home, MessageCircle } from 'lucide-react';
import AuthPage from './pages/AuthPage.jsx';
import HomePage from './pages/HomePage.jsx';
import SchedulePage from './pages/SchedulePage.jsx';
import ScheduleCreatePage from './pages/ScheduleCreatePage.jsx';
import ScheduleDetailPage from './pages/ScheduleDetailPage.jsx';
import ScheduleEditPage from './pages/ScheduleEditPage.jsx';
import HealthPage from './pages/HealthPage.jsx';
import ChatPage from './pages/ChatPage.jsx';
import OnboardingPage from './pages/OnboardingPage.jsx';
import TabBar from './components/TabBar.jsx';
import { useAuth } from './auth/AuthContext.jsx';

function RequireAuth({ children }) {
  const { checkingAuth, isAuthenticated } = useAuth();
  if (checkingAuth) {
    return <div className="loading-screen">로그인 상태를 확인하고 있어요.</div>;
  }
  return isAuthenticated ? children : <Navigate to="/auth" replace />;
}

export default function App() {
  const location = useLocation();
  const { checkingAuth, isAuthenticated } = useAuth();
  const hideNav = ['/auth', '/onboarding'].includes(location.pathname);
  const tabs = [
    { to: '/', label: '홈', icon: Home },
    { to: '/schedule', label: '일정', icon: CalendarDays },
    { to: '/health', label: '건강', icon: Activity },
    { to: '/chat', label: '코치', icon: MessageCircle },
  ];

  return (
    <div className="app-shell">
      <main className={hideNav ? 'screen no-tab' : 'screen'}>
        <Routes>
          <Route
            path="/auth"
            element={
              checkingAuth
                ? <div className="loading-screen">로그인 상태를 확인하고 있어요.</div>
                : isAuthenticated
                  ? <Navigate to="/" replace />
                  : <AuthPage />
            }
          />
          <Route path="/onboarding" element={<RequireAuth><OnboardingPage /></RequireAuth>} />
          <Route path="/" element={<RequireAuth><HomePage /></RequireAuth>} />
          <Route path="/schedule" element={<RequireAuth><SchedulePage /></RequireAuth>} />
          <Route path="/schedule/new" element={<RequireAuth><ScheduleCreatePage /></RequireAuth>} />
          <Route path="/schedule/:id" element={<RequireAuth><ScheduleDetailPage /></RequireAuth>} />
          <Route path="/schedule/:id/edit" element={<RequireAuth><ScheduleEditPage /></RequireAuth>} />
          <Route path="/health" element={<RequireAuth><HealthPage /></RequireAuth>} />
          <Route path="/chat" element={<RequireAuth><ChatPage /></RequireAuth>} />
        </Routes>
      </main>
      {!hideNav && <TabBar tabs={tabs} />}
    </div>
  );
}
