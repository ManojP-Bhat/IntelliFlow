import React, { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { useAuth } from '../AuthContext.jsx';
import Segmented from '../components/Segmented.jsx';
import { SAMPLES } from '../samples.js';
import { isUntouched, templateFor } from '../templates.js';

const MAX_CHARS = 20000;
const FALLBACK_LANGS = [
  { code: 'JAVA', label: 'Java' }, { code: 'PYTHON', label: 'Python' }, { code: 'CPP', label: 'C++' },
];

export default function CodeReview() {
  const [languages, setLanguages] = useState(FALLBACK_LANGS);
  const [language, setLanguage] = useState('JAVA');
  const [code, setCode] = useState(templateFor('JAVA'));
  const [title, setTitle] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [aiOn, setAiOn] = useState(false);      // is AI configured on the server?
  const [useAi, setUseAi] = useState(true);     // the student's choice for this review
  const escaped = useRef(false);
  const navigate = useNavigate();
  const { user } = useAuth();

  useEffect(() => { api.languages().then((l) => Array.isArray(l) && l.length && setLanguages(l)).catch(() => {}); }, []);
  useEffect(() => { api.aiStatus().then((s) => setAiOn(!!s?.enabled)).catch(() => setAiOn(false)); }, []);

  const tooLong = code.length > MAX_CHARS;

  // Like LeetCode: switching language loads that language's starter template,
  // unless the student has already written their own code.
  const changeLanguage = (l) => {
    if (isUntouched(code)) setCode(templateFor(l));
    setLanguage(l);
    setError('');
  };

  const analyze = async () => {
    setError('');
    if (!code.trim()) { setError('Add some code first. Paste your solution or try one of the examples.'); return; }
    if (code.trim() === templateFor(language).trim()) { setError('Write your solution inside the template first, then analyze it.'); return; }
    if (tooLong) { setError(`Your code is longer than ${MAX_CHARS.toLocaleString()} characters. Please shorten it.`); return; }
    setLoading(true);
    try {
      const result = await api.analyze(language, code, title, aiOn && useAi);
      if (result.id) navigate(`/reviews/${result.id}`, { state: { result, code } });
      else navigate('/result', { state: { result, code } });
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  };

  const loadSample = (s) => {
    if (!isUntouched(code) && !window.confirm('Replace your current code with this example?')) return;
    setCode(s.code);
    setTitle(s.title);
    setError('');
  };

  // Tab inserts spaces in the editor. Press Esc first if you want Tab to move to the next field instead.
  const onKeyDown = (e) => {
    if (e.key === 'Escape') { escaped.current = true; return; }
    if (e.key === 'Tab') {
      if (escaped.current) { escaped.current = false; return; }
      e.preventDefault();
      const t = e.target;
      const s = t.selectionStart;
      setCode(code.slice(0, s) + '    ' + code.slice(t.selectionEnd));
      requestAnimationFrame(() => { t.selectionStart = t.selectionEnd = s + 4; });
    } else {
      escaped.current = false;
    }
  };

  return (
    <div className="stack narrow">
      <header>
        <h1>Review your code</h1>
        <p className="lead">Paste a solution and you will get a score, an estimated Big-O, the patterns we spot and tips to improve.</p>
      </header>

      {!user && (
        <div className="callout info">
          <span>You are not logged in, so this review will not be saved. <Link to="/login">Log in</Link> or <Link to="/register">sign up</Link> to keep a history.</span>
        </div>
      )}

      <section className="panel stack">
        <div>
          <span className="label" id="lang-label">1. Choose the language</span>
          <Segmented block label="Programming language" value={language} onChange={changeLanguage}
                     options={languages.map((l) => ({ value: l.code, label: l.label }))} />
        </div>

        <div>
          <label className="label" htmlFor="code-editor">2. Paste your code</label>
          {SAMPLES[language] && (
            <div className="sample-row">
              <span className="muted small">No code handy? Try an example:</span>
              <div className="chip-row">
                {SAMPLES[language].map((s) => <button key={s.title} type="button" className="chip" onClick={() => loadSample(s)}>{s.title}</button>)}
              </div>
            </div>
          )}
          <textarea id="code-editor" className="editor" value={code} onChange={(e) => setCode(e.target.value)} onKeyDown={onKeyDown}
                    spellCheck={false} autoCapitalize="off" autoCorrect="off" placeholder="Paste your code here…" aria-describedby="code-count" />
          <div className="editor-foot">
            <span id="code-count" className={'small ' + (tooLong ? 'danger-text' : 'muted')}>{code.length.toLocaleString()} / {MAX_CHARS.toLocaleString()} characters</span>
            <span className="muted small hide-touch">Tab adds spaces. Press Esc, then Tab, to leave the box.</span>
            <span className="editor-actions">
              {code.trim() !== templateFor(language).trim() && <button type="button" className="link-btn" onClick={() => { if (isUntouched(code) || window.confirm('Replace your code with the starter template?')) setCode(templateFor(language)); }}>Reset to template</button>}
              {code && <button type="button" className="link-btn" onClick={() => { setCode(''); setTitle(''); }}>Clear</button>}
            </span>
          </div>
        </div>

        <div>
          <label className="label" htmlFor="problem-title">Problem name <span className="muted">(optional)</span></label>
          <input id="problem-title" value={title} onChange={(e) => setTitle(e.target.value)} placeholder="e.g. Two Sum" maxLength={150} />
        </div>

        <div>
          <label className="check" style={{ marginBottom: 0 }}>
            <input type="checkbox" checked={aiOn && useAi} disabled={!aiOn} onChange={(e) => setUseAi(e.target.checked)} />
            <span>Include AI feedback <span className="muted">(optional)</span></span>
          </label>
          <p className="muted small" style={{ margin: '.25rem 0 0 1.9rem' }}>
            {aiOn
              ? 'Adds an AI-generated summary and tips, clearly labelled. Untick for the rule-based review only (faster, works offline).'
              : <>AI is switched off on this server, so you will get the rule-based review only. <Link to="/ai-setup">How to switch on AI</Link></>}
          </p>
        </div>

        {error && <div className="alert error" role="alert">{error}</div>}
        <button className="btn lg block" onClick={analyze} disabled={loading || tooLong}>
          {loading ? <><span className="spinner" aria-hidden="true" /> Analyzing…</> : 'Analyze my code'}
        </button>
      </section>
    </div>
  );
}
