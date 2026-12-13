import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import ReviewItem from '../components/ReviewItem.jsx';
import Segmented from '../components/Segmented.jsx';

export default function HistoryPage() {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  const [filter, setFilter] = useState('ALL');

  useEffect(() => { api.reviews().then(setRows).catch((e) => setError(e.message)); }, []);

  const shown = rows ? rows.filter((r) => filter === 'ALL' || r.language === filter) : [];
  return (
    <div className="stack narrow-wide">
      <header>
        <h1>My reviews</h1>
        <p className="lead">Open any review to see the full analysis again.</p>
      </header>
      <Segmented block label="Filter by language" value={filter} onChange={setFilter}
                 options={[{ value: 'ALL', label: 'All' }, { value: 'JAVA', label: 'Java' }, { value: 'PYTHON', label: 'Python' }, { value: 'CPP', label: 'C++' }]} />
      {error && <div className="alert error">{error}</div>}
      {!rows && !error && <p className="muted">Loading your reviews…</p>}
      {rows && rows.length === 0 && (
        <div className="panel center"><p>You have no saved reviews yet.</p><Link className="btn" to="/review">Review your first code</Link></div>
      )}
      {rows && rows.length > 0 && shown.length === 0 && <p className="muted">No {filter === 'CPP' ? 'C++' : filter.toLowerCase()} reviews yet.</p>}
      {shown.length > 0 && (
        <>
          <p className="muted small">{shown.length} review{shown.length > 1 ? 's' : ''}</p>
          <div className="review-list">{shown.map((r) => <ReviewItem key={r.id} r={r} />)}</div>
        </>
      )}
    </div>
  );
}
