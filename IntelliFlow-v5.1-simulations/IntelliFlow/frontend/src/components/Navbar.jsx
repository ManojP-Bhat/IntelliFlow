import React, { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../AuthContext.jsx';
import { NAV_ITEMS } from '../nav.js';
import Icon from './Icons.jsx';
import Logo from './Logo.jsx';
import ThemeToggle from './ThemeToggle.jsx';

function AccountMenu() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  const box = useRef(null);

  useEffect(() => setOpen(false), [pathname]);
  useEffect(() => {
    if (!open) return undefined;
    const onDown = (e) => { if (box.current && !box.current.contains(e.target)) setOpen(false); };
    const onKey = (e) => { if (e.key === 'Escape') setOpen(false); };
    document.addEventListener('mousedown', onDown);
    document.addEventListener('touchstart', onDown);
    document.addEventListener('keydown', onKey);
    return () => { document.removeEventListener('mousedown', onDown); document.removeEventListener('touchstart', onDown); document.removeEventListener('keydown', onKey); };
  }, [open]);

  const initial = (user.name || '?').trim().charAt(0).toUpperCase();
  return (
    <div className="account" ref={box}>
      <button className="account-btn" onClick={() => setOpen(!open)} aria-haspopup="menu" aria-expanded={open} aria-label="Account menu">
        <span className="avatar">{initial}</span>
        <span className="account-name">{user.name}</span>
        <Icon name="down" size={16} />
      </button>
      {open && (
        <div className="menu" role="menu">
          <div className="menu-head">
            <b>{user.name}</b>
            <span className="muted small">{user.email}</span>
          </div>
          <Link role="menuitem" to="/dashboard">Dashboard</Link>
          <Link role="menuitem" to="/history">My reviews</Link>
          <Link role="menuitem" to="/ai-setup">AI setup (optional)</Link>
          <button role="menuitem" onClick={() => { logout(); setOpen(false); navigate('/'); }}>Log out</button>
        </div>
      )}
    </div>
  );
}

export default function Navbar() {
  const { user } = useAuth();
  const { pathname } = useLocation();
  return (
    <header className="topbar">
      <div className="topbar-inner">
        <Link to="/" className="brand" aria-label="IntelliFlow home"><Logo /></Link>
        <nav className="topnav" aria-label="Main">
          {NAV_ITEMS.map((n) => (
            <Link key={n.to} to={n.to} className={n.active(pathname) ? 'active' : ''} aria-current={n.active(pathname) ? 'page' : undefined}>{n.label}</Link>
          ))}
        </nav>
        <div className="topbar-actions">
          {user ? <AccountMenu /> : (
            <>
              <Link to="/login" className="btn small ghost hide-mobile">Log in</Link>
              <Link to="/register" className="btn small">Sign up</Link>
            </>
          )}
          <ThemeToggle />
        </div>
      </div>
    </header>
  );
}
