import { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { getMe, logout as clearSession } from '../api/auth';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [checkingAuth, setCheckingAuth] = useState(true);

  async function refreshUser() {
    const token = localStorage.getItem('lifecoach_access') || localStorage.getItem('lifecoach_refresh');
    if (!token) {
      setUser(null);
      setCheckingAuth(false);
      return null;
    }

    try {
      const me = await getMe();
      setUser(me);
      return me;
    } catch {
      setUser(null);
      return null;
    } finally {
      setCheckingAuth(false);
    }
  }

  function logout() {
    clearSession();
    setUser(null);
  }

  useEffect(() => {
    refreshUser();

    function handleLogout() {
      setUser(null);
      setCheckingAuth(false);
    }

    window.addEventListener('lifecoach:logout', handleLogout);
    return () => window.removeEventListener('lifecoach:logout', handleLogout);
  }, []);

  const value = useMemo(
    () => ({
      user,
      checkingAuth,
      isAuthenticated: Boolean(user),
      refreshUser,
      logout,
    }),
    [user, checkingAuth],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) {
    throw new Error('useAuth must be used inside AuthProvider.');
  }
  return value;
}
