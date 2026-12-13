import { useCallback, useEffect, useState } from 'react';

// Light / dark mode. The choice is saved on this device; light is the default.
// index.html applies the saved choice before the page draws, so there is no flash of the wrong colours.
const KEY = 'intelliflow_theme';
const EVENT = 'intelliflow-theme';

const current = () => (document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light');

function apply(theme) {
  document.documentElement.dataset.theme = theme;
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) meta.setAttribute('content', theme === 'dark' ? '#0f1424' : '#4338ca');
  try { localStorage.setItem(KEY, theme); } catch { /* private mode: works for this visit only */ }
  window.dispatchEvent(new Event(EVENT));
}

/** [theme, toggle] — theme is 'light' or 'dark'. Every component using it updates together. */
export function useTheme() {
  const [theme, setTheme] = useState(current);
  useEffect(() => {
    const sync = () => setTheme(current());
    window.addEventListener(EVENT, sync);
    return () => window.removeEventListener(EVENT, sync);
  }, []);
  const toggle = useCallback(() => apply(current() === 'dark' ? 'light' : 'dark'), []);
  return [theme, toggle];
}

/** Chart colours that read well on the current background. */
export function chartColors(theme) {
  return theme === 'dark'
    ? { series: ['#818cf8', '#4ade80', '#fbbf24', '#f87171', '#22d3ee', '#c084fc'], primary: '#818cf8', amber: '#fbbf24', grid: '#283250' }
    : { series: ['#4338ca', '#15803d', '#b45309', '#b91c1c', '#0e7490', '#7e22ce'], primary: '#4338ca', amber: '#b45309', grid: '#e2e7f1' };
}
