import React, { useEffect, useState } from 'react';
import { scoreColor, scoreLabel } from '../utils.js';

/** Circular score (0-100). The ring fills once when the result opens. */
export default function ScoreRing({ score, size = 104 }) {
  const [shown, setShown] = useState(0);
  useEffect(() => {
    const id = requestAnimationFrame(() => setShown(score));
    return () => cancelAnimationFrame(id);
  }, [score]);
  const r = 46;
  const c = 2 * Math.PI * r;
  const color = scoreColor(score);
  return (
    <div className="score-ring" style={{ width: size, height: size }} role="img" aria-label={`Score ${score} out of 100, ${scoreLabel(score)}`}>
      <svg viewBox="0 0 108 108" width={size} height={size} aria-hidden="true">
        <circle cx="54" cy="54" r={r} fill="none" stroke="#e5e9f3" strokeWidth="9" />
        <circle
          cx="54" cy="54" r={r} fill="none" stroke={color} strokeWidth="9" strokeLinecap="round"
          strokeDasharray={c} strokeDashoffset={c - (c * Math.max(0, Math.min(100, shown))) / 100}
          transform="rotate(-90 54 54)" className="score-ring-arc"
        />
      </svg>
      <div className="score-ring-text">
        <b style={{ color }}>{score}</b>
        <span>{scoreLabel(score)}</span>
      </div>
    </div>
  );
}
