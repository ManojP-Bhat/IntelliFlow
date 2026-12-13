import { useCallback, useEffect, useState } from 'react';

// Which lessons the student has finished. Stored only in this browser/device (no account needed).
const KEY = 'intelliflow_lessons_done';
const EVT = 'intelliflow-progress';

function read() {
  try {
    const v = JSON.parse(localStorage.getItem(KEY));
    return Array.isArray(v) ? v : [];
  } catch {
    return [];
  }
}
function write(list) {
  try { localStorage.setItem(KEY, JSON.stringify(list)); } catch { /* storage may be blocked - ignore */ }
  window.dispatchEvent(new Event(EVT));
}

export function useProgress() {
  const [done, setDone] = useState(read);
  useEffect(() => {
    const sync = () => setDone(read());
    window.addEventListener(EVT, sync);
    window.addEventListener('storage', sync);
    return () => { window.removeEventListener(EVT, sync); window.removeEventListener('storage', sync); };
  }, []);

  const toggle = useCallback((name) => {
    const cur = read();
    const next = cur.includes(name) ? cur.filter((x) => x !== name) : [...cur, name];
    setDone(next);
    write(next);
  }, []);

  return { done, isDone: (name) => done.includes(name), toggle };
}
