import { Link, NavLink } from 'react-router-dom';
import { useApp } from '../context';

export default function Header() {
  const { user, logout, setAuthModal, unread } = useApp();
  const initial = (user?.fullName || 'U').trim().charAt(0).toUpperCase();

  return (
    <header className="header">
      <div className="header-in">
        <Link to="/" className="logo">
          <span className="logo-mark">CV</span>
          <span>CI GI VI</span>
        </Link>
        <nav className="nav" aria-label="Điều hướng chính">
          <NavLink to="/" end>Phim</NavLink>
          {user && <NavLink to="/tickets">Vé của tôi</NavLink>}
          {user?.role === 'ADMIN' && <NavLink to="/admin">Quản trị</NavLink>}
        </nav>
        <div className="header-right">
          {user ? (
            <>
              <Link to="/notifications" className="bell" aria-label={'Thông báo, ' + unread + ' chưa đọc'}>
                <span>Thông báo</span>
                {unread > 0 && <span className="badge">{unread}</span>}
              </Link>
              <span className="user-pill">
                <span className="user-avatar" aria-hidden="true">{initial}</span>
                <span>{user.fullName}</span>
              </span>
              <button className="btn outline sm" onClick={logout}>Đăng xuất</button>
            </>
          ) : (
            <>
              <button className="btn outline sm" onClick={() => setAuthModal('login')}>Đăng nhập</button>
              <button className="btn sm" onClick={() => setAuthModal('register')}>Đăng ký</button>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
