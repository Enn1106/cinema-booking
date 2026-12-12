import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, setUnauthorizedHandler } from './api';

const Ctx = createContext(null);
export const useApp = () => useContext(Ctx);

export function AppProvider({ children }) {
  const [user, setUser] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem('cg_user') || 'null');
    } catch {
      return null;
    }
  });
  const [authModal, setAuthModal] = useState(null); // null | 'login' | 'register'
  const [toasts, setToasts] = useState([]);
  const [unread, setUnread] = useState(0);

  const toast = useCallback((message, kind = 'info') => {
    const id = Math.random().toString(36).slice(2);
    setToasts((t) => [...t, { id, message, kind }]);
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), 3800);
  }, []);

  const saveSession = (res) => {
    localStorage.setItem('cg_token', res.token);
    localStorage.setItem('cg_user', JSON.stringify(res.user));
    setUser(res.user);
  };

  const logout = useCallback(() => {
    localStorage.removeItem('cg_token');
    localStorage.removeItem('cg_user');
    setUser(null);
    setUnread(0);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      logout();
      toast('Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại', 'error');
    });
  }, [logout, toast]);

  const login = async (email, password) => {
    const res = await api.post('/auth/login', { email, password });
    saveSession(res);
    return res.user;
  };

  const register = async (payload) => {
    await api.post('/auth/register', payload);
    return login(payload.email, payload.password);
  };

  const refreshUnread = useCallback(() => {
    if (!localStorage.getItem('cg_token')) return;
    api.get('/notifications/unread-count').then((r) => setUnread(r.count)).catch(() => {});
  }, []);

  // Số thông báo chưa đọc: tải khi đăng nhập và làm mới mỗi 30 giây.
  useEffect(() => {
    if (!user) return undefined;
    refreshUnread();
    const t = setInterval(refreshUnread, 30000);
    return () => clearInterval(t);
  }, [user, refreshUnread]);

  const value = useMemo(
    () => ({ user, login, register, logout, authModal, setAuthModal, toast, toasts, unread, refreshUnread }),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [user, authModal, toasts, unread],
  );
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
