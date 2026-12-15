import { Navigate, Outlet, Route, Routes } from 'react-router-dom';
import AuthModal from './components/AuthModal';
import Header from './components/Header';
import { useApp } from './context';
import Admin from './pages/Admin';
import Book from './pages/Book';
import Home from './pages/Home';
import MovieDetail from './pages/MovieDetail';
import Notifications from './pages/Notifications';
import { MyTickets, Ticket } from './pages/Tickets';

function Layout() {
  return (
    <>
      <Header />
      <main className="main"><Outlet /></main>
      <footer className="muted" style={{ display: 'flex', gap: 6, alignItems: 'center', justifyContent: 'center', flexWrap: 'wrap', padding: '8px 16px', fontSize: 10, opacity: 0.6 }}>
        <a href="https://www.themoviedb.org" target="_blank" rel="noreferrer"><img src="/tmdb.svg" alt="TMDB" height="8" /></a>
        <span>This website uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB.</span>
      </footer>
    </>
  );
}

function Toasts() {
  const { toasts } = useApp();
  return (
    <div className="toasts" aria-live="polite">
      {toasts.map((t) => <div key={t.id} className={'toast ' + t.kind}>{t.message}</div>)}
    </div>
  );
}

export default function App() {
  return (
    <>
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<Home />} />
          <Route path="movies/:id" element={<MovieDetail />} />
          <Route path="book/:showtimeId" element={<Book />} />
          <Route path="tickets" element={<MyTickets />} />
          <Route path="tickets/:id" element={<Ticket />} />
          <Route path="notifications" element={<Notifications />} />
          <Route path="admin" element={<Admin />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Route>
      </Routes>
      <AuthModal />
      <Toasts />
    </>
  );
}
