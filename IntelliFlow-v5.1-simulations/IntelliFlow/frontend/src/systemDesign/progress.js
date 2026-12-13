import { useCallback, useEffect, useState } from 'react';

// Which system design stories the student has watched to the end. Stored only on this device.
const KEY = 'intelliflow_sd_done';
const EVT = 'intelliflow-sd-progress';

function read() {
  try {
    const v = JSON.parse(localStorage.getItem(KEY));
    return Array.isArray(v) ? v : [];
  } catch {
    return [];
  }
}

export function useSdProgress() {
  const [done, setDone] = useState(read);
  useEffect(() => {
    const sync = () => setDone(read());
    window.addEventListener(EVT, sync);
    window.addEventListener('storage', sync);
    return () => { window.removeEventListener(EVT, sync); window.removeEventListener('storage', sync); };
  }, []);
  const markDone = useCallback((id) => {
    const cur = read();
    if (cur.includes(id)) return;
    const next = [...cur, id];
    try { localStorage.setItem(KEY, JSON.stringify(next)); } catch { /* storage blocked: progress just is not saved */ }
    setDone(next);
    window.dispatchEvent(new Event(EVT));
  }, []);
  return { done, markDone };
}
