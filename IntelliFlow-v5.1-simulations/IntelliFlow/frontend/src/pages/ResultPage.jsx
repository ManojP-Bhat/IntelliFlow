import React, { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { useAssistantContext } from '../AssistantContext.jsx';
import { useAuth } from '../AuthContext.jsx';
import Icon from '../components/Icons.jsx';
import ScoreRing from '../components/ScoreRing.jsx';
import Tabs from '../components/Tabs.jsx';
import { LANG_LABEL, formatDateTime, scoreColor } from '../utils.js';

function Bar({ name, value }) {
  return (
    <div className="bar-row">
      <span className="name">{name}</span>
      <div className="bar"><div style={{ width: `${value}%`, background: scoreColor(value) }} /></div>
      <span className="val">{value}</span>
    </div>
  );
}

function CodeBox({ code, language }) {
  const [copied, setCopied] = useState(false);
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch { /* clipboard may be blocked */ }
  };
  if (!code) return <p className="muted">The code for this review is not available.</p>;
  return (
    <div>
      <div className="row spread mb-sm">
        <span className="muted small">{language} · {code.split('\n').length} lines</span>
        <button className="btn small ghost" onClick={copy}><Icon name={copied ? 'check' : 'copy'} size={16} /> {copied ? 'Copied' : 'Copy'}</button>
      </div>
      <pre className="code-view"><code>{code}</code></pre>
    </div>
  );
}

export default function ResultPage() {
  const { id } = useParams();
  const location = useLocation();
  const [result, setResult] = useState(location.state?.result || null);
  const [code, setCode] = useState(location.state?.code || '');
  const [error, setError] = useState('');
  const [tab, setTab] = useState('summary');
  const [showAllPatterns, setShowAllPatterns] = useState(false);
  const { setCtx } = useAssistantContext();
  const { user } = useAuth();

  // tell the assistant which review the student is looking at
  useEffect(() => {
    if (!result) return undefined;
    setCtx({ type: 'review', language: result.language, score: result.score, timeComplexity: result.timeComplexity,
      spaceComplexity: result.spaceComplexity, timeReason: result.timeComplexityReason, spaceReason: result.spaceComplexityReason,
      patterns: result.detectedPatterns, issues: result.issues, suggestions: result.suggestions, code });
    return () => setCtx(null);
  }, [result, code]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (id && !result) api.review(id).then(setResult).catch((e) => setError(e.message));
    if (id && !code) api.reviewCode(id).then((d) => setCode(d.code)).catch(() => {});
  }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  if (error) return <div className="alert error">{error} <Link to="/history">Back to My reviews</Link></div>;
  if (!result) {
    return id ? <p className="muted">Loading review…</p> : (
      <div className="panel center"><h1 className="h2">No review to show</h1><p className="muted">Analyze some code first.</p><Link className="btn" to="/review">Go to Code Review</Link></div>
    );
  }
  const r = result;
  const b = r.scoreBreakdown;
  const langLabel = LANG_LABEL[r.language] || r.language;
  const patterns = r.patternDetails || [];
  const shownPatterns = showAllPatterns ? patterns : patterns.slice(0, 3);
  const fixCount = (r.issues?.length || 0) + (r.suggestions?.length || 0);

  return (
    <div className="stack">
      {r.warning && <div className="alert warn">{r.warning}</div>}
      {r.saved === false && !id && !user && (
        <div className="callout info">This review was <b>not saved</b> because you are not logged in. <Link to="/login">Log in</Link> to keep a history.</div>
      )}
      {r.saved === false && !id && user && !r.warning && <div className="alert warn">This review was not saved to your history. Please try again.</div>}
      {r.newAchievements?.length > 0 && (
        <div className="alert ok"><Icon name="trophy" size={18} /> New badge{r.newAchievements.length > 1 ? 's' : ''} earned: {r.newAchievements.map((a, i) => <React.Fragment key={a.badge}>{i > 0 && ', '}<b>{a.badge}</b></React.Fragment>)}. {r.newAchievements.map((a) => a.description).join(' ')}</div>
      )}

      <section className="panel result-head">
        <div className="result-top">
          <ScoreRing score={r.score} />
          <div className="result-title">
            {id && <Link to="/history" className="back-link"><Icon name="left" size={16} /> My reviews</Link>}
            <h1 className="h2">{r.problemTitle}</h1>
            <div className="meta-row">
              <span className="lang-chip">{langLabel}</span>
              {r.createdAt && <span className="muted small">{formatDateTime(r.createdAt)}</span>}
            </div>
          </div>
        </div>
        <p className="result-summary">{r.summary}</p>
      </section>

      <section className="grid cols-2 tight">
        <div className="panel cx">
          <p className="cx-label">Time complexity <span className="tag">Estimated</span></p>
          <div className="big">{r.timeComplexity}</div>
          <p className="small muted">{r.timeComplexityReason}</p>
        </div>
        <div className="panel cx">
          <p className="cx-label">Space complexity <span className="tag">Estimated</span></p>
          <div className="big">{r.spaceComplexity}</div>
          <p className="small muted">{r.spaceComplexityReason}</p>
        </div>
      </section>
      <p className="fineprint tight-top"><Icon name="info" size={15} /> {r.complexityNote} <Link to="/learning?tab=charts">What does Big-O mean?</Link></p>

      <div>
        <Tabs label="Review sections" idPrefix="res" value={tab} onChange={setTab} fill
              tabs={[{ id: 'summary', label: 'Summary' }, { id: 'improve', label: 'Improve', badge: fixCount }, { id: 'code', label: 'Your code' }]} />
        <div id="res-panel" role="tabpanel" aria-labelledby={`res-${tab}`} className="tab-panel stack">
          {tab === 'summary' && (
            <>
              <section>
                <h2 className="h3">Patterns we found <span className="tag">Detected</span></h2>
                {patterns.length === 0 ? <p className="muted">No specific DSA pattern was recognised. That is fine for simple code.</p> : (
                  <>
                    <ul className="plain-list">
                      {shownPatterns.map((p) => (
                        <li key={p.name} className="pattern"><Icon name="check" size={18} /><div><b>{p.name}</b><p className="muted small">{p.reason}</p></div></li>
                      ))}
                    </ul>
                    {patterns.length > 3 && <button className="link-btn" onClick={() => setShowAllPatterns(!showAllPatterns)}>{showAllPatterns ? 'Show fewer' : `Show all ${patterns.length}`}</button>}
                  </>
                )}
              </section>

              {r.learning && (
                <section className="callout learn">
                  <Icon name="book" size={22} />
                  <div>
                    <h2 className="h3">Learn the idea: {r.learning.concept}</h2>
                    <p>{r.learning.aboutThisCode}</p>
                    <Link className="btn small" to={`/learning?concept=${encodeURIComponent(r.learning.concept)}`}>Open the lesson</Link>
                  </div>
                </section>
              )}

              <details className="disclosure">
                <summary>How is the score calculated?</summary>
                <div className="disclosure-body">
                  <Bar name="Code quality" value={b.codeQuality} />
                  <Bar name="Complexity" value={b.complexity} />
                  <Bar name="Readability" value={b.readability} />
                  <Bar name="DSA usage" value={b.dsaUsage} />
                  <Bar name="Overall" value={b.overall} />
                  <p className="small muted mt-sm">{r.scoreExplanation}</p>
                </div>
              </details>

              <details className="disclosure">
                <summary>How was each part produced?</summary>
                <div className="disclosure-body">
                  <dl className="defs">
                    {Object.entries(r.analysisTypes || {}).map(([k, v]) => <React.Fragment key={k}><dt>{k}</dt><dd>{v}</dd></React.Fragment>)}
                  </dl>
                </div>
              </details>
            </>
          )}

          {tab === 'improve' && (
            <>
              <section>
                <h2 className="h3">Fix these first <span className="tag">Rule-based</span></h2>
                {r.issues.length === 0
                  ? <div className="note good"><Icon name="check" size={18} /> No issues found. Nice work!</div>
                  : <ul className="plain-list">{r.issues.map((s, i) => <li key={i} className="note bad"><Icon name="alert" size={18} /><span>{s}</span></li>)}</ul>}
              </section>
              <section>
                <h2 className="h3">Ideas to make it better <span className="tag">Rule-based</span></h2>
                {r.suggestions.length === 0
                  ? <p className="muted">No suggestions. Nice work!</p>
                  : <ul className="plain-list">{r.suggestions.map((s, i) => <li key={i} className="note tip"><Icon name="bulb" size={18} /><span>{s}</span></li>)}</ul>}
              </section>
              {r.aiInsight && (
                <section>
                  <h2 className="h3">AI feedback <span className="tag ai">AI-generated</span></h2>
                  <p className={r.aiInsight.enabled ? '' : 'muted'}>{r.aiInsight.message}</p>
                  {!r.aiInsight.enabled && !r.aiInsight.message?.includes('not requested') && <p className="small"><Link to="/ai-setup">How to switch on AI feedback</Link></p>}
                  {r.aiInsight.suggestions?.length > 0 && <ul className="clean">{r.aiInsight.suggestions.map((s, i) => <li key={i}>{s}</li>)}</ul>}
                </section>
              )}
            </>
          )}

          {tab === 'code' && <CodeBox code={code} language={langLabel} />}
        </div>
      </div>

      <div className="row">
        <Link className="btn" to="/review">Analyze another</Link>
        {user && <Link className="btn secondary" to="/history">My reviews</Link>}
      </div>
    </div>
  );
}
