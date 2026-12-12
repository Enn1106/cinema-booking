import { useState } from 'react';
import { useApp } from '../context';

const DEMO = [
  { email: 'user@demo.vn', label: 'Khách hàng' },
  { email: 'user2@demo.vn', label: 'Khách hàng 2' },
  { email: 'admin@demo.vn', label: 'Quản trị' },
];

export default function AuthModal() {
  const { authModal, setAuthModal, login, register, toast } = useApp();
  const [form, setForm] = useState({ email: '', password: '', fullName: '', phone: '' });
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');
  if (!authModal) return null;
  const isLogin = authModal === 'login';
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setErr('');
    try {
      const u = isLogin ? await login(form.email, form.password) : await register(form);
      toast('Xin chào, ' + u.fullName, 'ok');
      setAuthModal(null);
    } catch (ex) {
      setErr(ex.message);
    } finally {
      setBusy(false);
    }
  };

  const quick = async (email) => {
    setBusy(true);
    setErr('');
    try {
      const u = await login(email, 'Demo@123');
      toast('Xin chào, ' + u.fullName, 'ok');
      setAuthModal(null);
    } catch (ex) {
      setErr(ex.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="overlay" onClick={() => setAuthModal(null)}>
      <div className="modal" role="dialog" aria-modal="true" aria-label={isLogin ? 'Đăng nhập' : 'Đăng ký'} onClick={(e) => e.stopPropagation()}>
        <div className="between">
          <h2>{isLogin ? 'Đăng nhập' : 'Đăng ký tài khoản'}</h2>
          <button type="button" className="btn outline sm" onClick={() => setAuthModal(null)} aria-label="Đóng">✕</button>
        </div>
        <form onSubmit={submit} className="form">
          {!isLogin && (
            <>
              <label>Họ và tên<input value={form.fullName} onChange={set('fullName')} placeholder="Nguyễn Văn A" required /></label>
              <label>Số điện thoại<input value={form.phone} onChange={set('phone')} placeholder="09xx xxx xxx" /></label>
            </>
          )}
          <label>Email<input type="email" value={form.email} onChange={set('email')} placeholder="you@example.com" required /></label>
          <label>Mật khẩu<input type="password" value={form.password} onChange={set('password')} placeholder="Tối thiểu 6 ký tự" required minLength={6} /></label>
          {err && <p className="error" role="alert">{err}</p>}
          <button className="btn wide" disabled={busy}>{busy ? 'Đang xử lý...' : isLogin ? 'Đăng nhập' : 'Tạo tài khoản'}</button>
        </form>
        {isLogin && (
          <div className="quick">
            <p className="muted small" style={{ margin: 0 }}>Đăng nhập nhanh (mật khẩu <span className="mono">Demo@123</span>):</p>
            <div className="row">
              {DEMO.map((d) => (
                <button key={d.email} type="button" className="btn outline sm" disabled={busy} onClick={() => quick(d.email)}>
                  {d.label}
                </button>
              ))}
            </div>
          </div>
        )}
        <p className="muted switch">
          {isLogin ? 'Chưa có tài khoản? ' : 'Đã có tài khoản? '}
          <button type="button" className="link" onClick={() => { setErr(''); setAuthModal(isLogin ? 'register' : 'login'); }}>
            {isLogin ? 'Đăng ký' : 'Đăng nhập'}
          </button>
        </p>
      </div>
    </div>
  );
}
