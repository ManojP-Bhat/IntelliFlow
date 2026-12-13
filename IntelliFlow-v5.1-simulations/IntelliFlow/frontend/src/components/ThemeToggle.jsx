import React from 'react';
import Icon from './Icons.jsx';
import { useTheme } from '../theme.js';

/** Light / dark switch in the top-right corner. */
export default function ThemeToggle() {
  const [theme, toggle] = useTheme();
  const dark = theme === 'dark';
  return (
    <button type="button" className="theme-btn" onClick={toggle} aria-pressed={dark}
            aria-label={dark ? 'Switch to light mode' : 'Switch to dark mode'} title={dark ? 'Switch to light mode' : 'Switch to dark mode'}>
      <Icon name={dark ? 'sun' : 'moon'} size={18} />
      <span className="theme-label">{dark ? 'Light' : 'Dark'}</span>
    </button>
  );
}
