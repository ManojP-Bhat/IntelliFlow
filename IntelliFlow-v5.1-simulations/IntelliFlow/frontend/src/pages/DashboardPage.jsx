import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { BarChart, Bar, LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from 'recharts';
import { api } from '../api.js';
import { useAuth } from '../AuthContext.jsx';
import Icon from '../components/Icons.jsx';
import ReviewItem from '../components/ReviewItem.jsx';
import { ORDER } from '../concepts.js';
import { useProgress } from '../progress.js';
import { chartColors, useTheme } from '../theme.js';

function Stat({ num, label }) {
  return <div className="panel stat"><div className="num">{num}</div><div className="lbl">{label}</div></div>;
}

export default function DashboardPage() {
  const [d, setD] = useState(null);
  const [error, setError] = useState('');
  const { user } = useAuth();
  const { done } = useProgress();
  const [theme] = useTheme();
  const cc = chartColors(theme);
  useEffect(() => { api.dashboard().then(setD).catch((e) => setError(e.message)); }, []);

  if (error) return <div className="alert error">{error}</div>;
  if (!d) return <p className="muted">Loading your dashboard…</p>;

  const patternData = Object.entries(d.patternCounts || {}).map(([name, count]) => ({ name, count }));
  const trend = (d.scoreTrend || []).map((score, i) => ({ review: i + 1, score }));
  const langTotal = d.javaReviews + d.pythonReviews + d.cppReviews;
  const langs = [['Java', d.javaReviews, 'java'], ['Python', d.pythonReviews, 'py'], ['C++', d.cppReviews, 'cpp']];
  const finished = done.filter((n) => ORDER.includes(n)).length;
  const lessonToRevisit = ORDER.includes(d.mostUsedPattern) ? d.mostUsedPattern : null;

  return (
    <div className="stack-lg">
      <header>
        <h1>Your progress</h1>
        <p className="lead">Hi {user?.name}. Here is how your practice is going.</p>
      </header>

      <div className="grid cols-4 tight">
        <Stat num={d.totalReviews} label="Reviews" />
        <Stat num={d.totalReviews ? d.averageScore : '–'} label="Average score" />
        <Stat num={d.mostUsedPattern || '–'} label="Most used pattern" />
        <Stat num={`${finished}/${ORDER.length}`} label="Lessons completed" />
      </div>

      {d.totalReviews === 0 ? (
        <div className="panel center stack"><p>No reviews yet. Your first one earns the “First Review” badge.</p><div><Link className="btn" to="/review">Review your first code</Link></div></div>
      ) : (
        <>
          <section className="panel">
            <h2 className="h3">Score over your last {trend.length} review{trend.length > 1 ? 's' : ''}</h2>
            <ResponsiveContainer width="100%" height={210}>
              <LineChart data={trend} margin={{ top: 8, right: 12, left: -18, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" stroke={cc.grid} /><XAxis dataKey="review" /><YAxis domain={[0, 100]} /><Tooltip />
                <Line type="monotone" dataKey="score" stroke={cc.primary} strokeWidth={2.5} dot={{ r: 3 }} />
              </LineChart>
            </ResponsiveContainer>
          </section>

          {patternData.length > 0 && (
            <section className="panel">
              <h2 className="h3">Patterns found in your code</h2>
              <ResponsiveContainer width="100%" height={Math.max(150, patternData.length * 38 + 30)}>
                <BarChart data={patternData} layout="vertical" margin={{ top: 0, right: 12, left: 0, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke={cc.grid} horizontal={false} />
                  <XAxis type="number" allowDecimals={false} /><YAxis type="category" dataKey="name" width={104} fontSize={12} /><Tooltip />
                  <Bar dataKey="count" fill={cc.amber} radius={[0, 4, 4, 0]} />
                </BarChart>
              </ResponsiveContainer>
              {lessonToRevisit && <p className="small mt-sm">Tip: you use <b>{lessonToRevisit}</b> a lot. <Link to={`/learning?concept=${encodeURIComponent(lessonToRevisit)}`}>Revisit that lesson</Link>.</p>}
            </section>
          )}

          <section className="panel">
            <h2 className="h3">Languages you practise</h2>
            <div className="split" role="img" aria-label={langs.map(([n, c]) => `${n} ${c}`).join(', ')}>
              {langs.filter(([, c]) => c > 0).map(([n, c, k]) => <span key={n} className={'split-' + k} style={{ flexGrow: c }} />)}
            </div>
            <ul className="split-legend">{langs.map(([n, c, k]) => <li key={n}><i className={'split-' + k} />{n}: <b>{c}</b>{langTotal ? <span className="muted"> ({Math.round((c / langTotal) * 100)}%)</span> : null}</li>)}</ul>
          </section>

          <section>
            <div className="row spread"><h2 className="h3">Recent reviews</h2><Link to="/history" className="small">See all</Link></div>
            <div className="review-list">{d.recentReviews.map((r) => <ReviewItem key={r.id} r={r} />)}</div>
          </section>
        </>
      )}

      <section>
        <h2 className="h3">Badges</h2>
        {d.achievements.length === 0 ? <p className="muted">No badges yet. Your first review earns “First Review”.</p> : (
          <div className="grid cols-3 tight">
            {d.achievements.map((a) => (
              <div key={a.badge} className="badge-tile"><span className="badge-ico"><Icon name="trophy" size={20} /></span><div><b>{a.badge}</b><p className="small muted">{a.description}</p></div></div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
