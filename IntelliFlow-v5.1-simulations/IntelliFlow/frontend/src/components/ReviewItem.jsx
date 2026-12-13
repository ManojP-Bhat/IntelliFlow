import React from 'react';
import { Link } from 'react-router-dom';
import Icon from './Icons.jsx';
import { LANG_LABEL, formatDate, scoreColor } from '../utils.js';

/** One saved review as a tappable row (replaces the wide table, so it also works on phones). */
export default function ReviewItem({ r }) {
  const patterns = (r.detectedPatterns || []).filter((p) => p !== 'Array Traversal').slice(0, 3);
  return (
    <Link to={`/reviews/${r.id}`} className="review-item">
      <span className="mini-score" style={{ background: scoreColor(r.score) }} aria-label={`Score ${r.score}`}>{r.score}</span>
      <span className="ri-main">
        <span className="ri-title">{r.problemTitle}</span>
        <span className="ri-meta">
          <span className="lang-chip">{LANG_LABEL[r.language] || r.language}</span>
          <span>Time {r.timeComplexity}</span>
          <span>Space {r.spaceComplexity}</span>
          <span>{formatDate(r.createdAt)}</span>
        </span>
        {patterns.length > 0 && <span className="ri-patterns">{patterns.join(', ')}</span>}
      </span>
      <Icon name="right" size={18} className="ri-go" />
    </Link>
  );
}
