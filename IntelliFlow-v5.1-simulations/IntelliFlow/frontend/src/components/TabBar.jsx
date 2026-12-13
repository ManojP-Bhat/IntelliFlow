import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useAuth } from '../AuthContext.jsx';
import { NAV_ITEMS } from '../nav.js';
import Icon from './Icons.jsx';

// Bottom navigation for phones. Thumb-friendly and always in the same place, like a native app.
export default function TabBar() {
  const { user } = useAuth();
  const { pathname } = useLocation();
  // Signed-out visitors see "Log in" instead of the two pages that need an account.
  const shown = NAV_ITEMS.filter((n) => !n.noTab);
  const items = user
    ? shown
    : [...shown.filter((n) => !n.needsLogin), { to: '/login', label: 'Log in', icon: 'login', active: (p) => p === '/login' || p === '/register' }];
  return (
    <nav className="tabbar" aria-label="Main" style={{ '--cols': items.length }}>
      {items.map((n) => {
        const on = n.active(pathname);
        return (
          <Link key={n.to} to={n.to} className={'tabbar-item' + (on ? ' active' : '')} aria-current={on ? 'page' : undefined}>
            <Icon name={n.icon} size={22} />
            <span>{n.tab || n.label}</span>
          </Link>
        );
      })}
    </nav>
  );
}
