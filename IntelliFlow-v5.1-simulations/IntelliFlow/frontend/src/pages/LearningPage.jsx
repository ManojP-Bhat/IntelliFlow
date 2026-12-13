import React, { Suspense, lazy, useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api.js';
import { useAssistantContext } from '../AssistantContext.jsx';
import AlgorithmVisualizer from '../components/AlgorithmVisualizer.jsx';
import FlowDiagram from '../components/FlowDiagram.jsx';
import Icon from '../components/Icons.jsx';
import Tabs from '../components/Tabs.jsx';
import { HIDDEN, ORDER, VISUALIZABLE, buildMap, categoryOf, toneOf } from '../concepts.js';
import { useProgress } from '../progress.js';

// The charts library is large, so it is only downloaded when the student opens this tab.
const ChartsTab = lazy(() => import('../components/ChartsTab.jsx'));

const TOP_TABS = [{ id: 'lessons', label: 'Lessons' }, { id: 'visualizer', label: 'Visualizer' }, { id: 'charts', label: 'Big-O charts' }];
const STEPS = ['Idea', 'How it works', 'Dry run', 'Use it'];

/* ---------------------------------------------------------------- topic map */
function TopicMap({ concepts, error }) {
  const { done, isDone } = useProgress();
  const groups = useMemo(() => buildMap(concepts), [concepts]);
  const total = ORDER.filter((n) => concepts.some((c) => c.name === n)).length || ORDER.length;
  const finished = done.filter((n) => ORDER.includes(n)).length;
  const next = ORDER.find((n) => !done.includes(n) && concepts.some((c) => c.name === n));

  return (
    <div className="stack-lg">
      <header>
        <h1>Learn</h1>
        <p className="lead">Pick a topic. Every lesson is short and split into four small steps.</p>
        <div className="progress" role="progressbar" aria-valuemin={0} aria-valuemax={total} aria-valuenow={finished} aria-label="Lessons completed">
          <div className="progress-fill" style={{ width: `${total ? (finished / total) * 100 : 0}%` }} />
        </div>
        <p className="muted small">{finished} of {total} topics completed</p>
      </header>

      {error && <div className="alert error">{error}</div>}
      {!error && concepts.length === 0 && <p className="muted">Loading topics…</p>}

      {next && (
        <Link to={`/learning?concept=${encodeURIComponent(next)}`} className={'next-up tone-' + toneOf(next)}>
          <span><span className="small">{finished === 0 ? 'Good place to start' : 'Up next'}</span><b>{next}</b></span>
          <span className="btn small">{finished === 0 ? 'Start' : 'Continue'}</span>
        </Link>
      )}
      {!next && concepts.length > 0 && <div className="alert ok"><Icon name="trophy" size={18} /> You have completed every topic. Try the Visualizer or review some code to practise.</div>}

      {groups.map((g) => (
        <section key={g.id} className={'group tone-' + g.tone}>
          <h2 className="h3"><span className="dot" />{g.label} {g.hint && <span className="muted small">{g.hint}</span>}</h2>
          <div className="grid topic-grid">
            {g.concepts.map((c) => (
              <Link key={c.name} to={`/learning?concept=${encodeURIComponent(c.name)}`} className="topic">
                <span className="topic-name">{c.name}{isDone(c.name) && <span className="topic-done" aria-label="Completed"><Icon name="check" size={14} /></span>}</span>
                <span className="topic-what">{c.whatItDoes}</span>
                {c.timeComplexity && <span className="tag">Time {c.timeComplexity}</span>}
              </Link>
            ))}
          </div>
        </section>
      ))}
    </div>
  );
}

/* ------------------------------------------------------------------- lesson */
function Lesson({ name }) {
  const [c, setC] = useState(null);
  const [error, setError] = useState('');
  const [step, setStep] = useState(0);
  const { isDone, toggle } = useProgress();
  const idx = ORDER.indexOf(name);
  const nextTopic = idx >= 0 ? ORDER[idx + 1] : null;
  const cat = categoryOf(name);

  useEffect(() => {
    setC(null); setError(''); setStep(0);
    api.learning(name).then(setC).catch((e) => setError(e.message));
  }, [name]);

  const goStep = (n) => { setStep(n); window.scrollTo({ top: 0, behavior: 'smooth' }); };

  if (error) return <div className="stack"><Link to="/learning" className="back-link"><Icon name="left" size={16} /> All topics</Link><div className="alert error">{error}</div></div>;
  if (!c) return <p className="muted">Loading lesson…</p>;

  return (
    <article className={'lesson tone-' + toneOf(name)}>
      <Link to="/learning" className="back-link"><Icon name="left" size={16} /> All topics</Link>
      <header className="lesson-head">
        <h1>{c.concept}</h1>
        <div className="meta-row">
          {cat && <span className="cat-chip">{cat.label}</span>}
          {isDone(name) && <span className="done-chip"><Icon name="check" size={14} /> Completed</span>}
        </div>
      </header>

      <div className="stepper" role="group" aria-label="Lesson steps">
        {STEPS.map((s, i) => (
          <button key={s} className={'step-btn' + (i === step ? ' current' : i < step ? ' past' : '')} onClick={() => goStep(i)} aria-current={i === step ? 'step' : undefined}>
            <span className="num">{i < step ? <Icon name="check" size={15} /> : i + 1}</span>
            <span>{s}</span>
          </button>
        ))}
      </div>

      <div className="lesson-body stack">
        {step === 0 && (
          <>
            <p className="lesson-lead">{c.whatItDoes}</p>
            <p>{c.explanation}</p>
            <h2 className="h3">The big picture</h2>
            <FlowDiagram steps={c.visualization} />
          </>
        )}
        {step === 1 && (
          <>
            <h2 className="h3">How it works</h2>
            <ol className="num-steps">{c.howItWorks.map((s, i) => <li key={i}>{s}</li>)}</ol>
          </>
        )}
        {step === 2 && (
          <>
            <h2 className="h3">Follow this example</h2>
            <pre className="example">{c.example}</pre>
            <h2 className="h3">What happens, step by step</h2>
            <ul className="dry">{c.dryRun.map((s, i) => <li key={i}>{s}</li>)}</ul>
            {VISUALIZABLE.includes(name) && (
              <div className="callout learn">
                <Icon name="play" size={20} />
                <div><b>Want to see it move?</b><p className="muted">Watch {name} run on your own numbers.</p>
                  <Link className="btn small" to={`/learning?tab=visualizer&algo=${encodeURIComponent(name)}`}>Open the visualizer</Link></div>
              </div>
            )}
          </>
        )}
        {step === 3 && (
          <>
            <div className="grid cols-2 tight">
              <div className="panel cx"><p className="cx-label">Typical time</p><div className="big sm">{c.timeComplexity}</div></div>
              <div className="panel cx"><p className="cx-label">Typical space</p><div className="big sm">{c.spaceComplexity}</div></div>
            </div>
            <h2 className="h3">When should I use it?</h2>
            <p>{c.whenToUse}</p>
            <div className="grid cols-2">
              <section><h2 className="h3">Advantages</h2><ul className="clean">{c.advantages.map((s, i) => <li key={i}>{s}</li>)}</ul></section>
              <section><h2 className="h3">Ways to improve it</h2><ul className="clean">{c.improvements.map((s, i) => <li key={i}>{s}</li>)}</ul></section>
            </div>
            <p className="fineprint">Lessons are pre-written, not AI-generated. Stuck on something? Tap “Ask a doubt”.</p>
          </>
        )}
      </div>

      <div className="lesson-nav">
        {step > 0 ? <button className="btn secondary" onClick={() => goStep(step - 1)}><Icon name="left" size={18} /> Back</button> : <span />}
        {step < STEPS.length - 1 ? (
          <button className="btn" onClick={() => goStep(step + 1)}>Next: {STEPS[step + 1]} <Icon name="right" size={18} /></button>
        ) : (
          <div className="row end">
            <button className={'btn' + (isDone(name) ? ' secondary' : '')} onClick={() => toggle(name)}>
              <Icon name="check" size={18} /> {isDone(name) ? 'Completed' : 'Mark as done'}
            </button>
            {nextTopic && <Link className="btn secondary" to={`/learning?concept=${encodeURIComponent(nextTopic)}`}>Next topic <Icon name="right" size={18} /></Link>}
          </div>
        )}
      </div>
    </article>
  );
}

/* --------------------------------------------------------------------- page */
export default function LearningPage() {
  const [params, setParams] = useSearchParams();
  const [concepts, setConcepts] = useState([]);
  const [error, setError] = useState('');
  const { setCtx } = useAssistantContext();

  const tab = TOP_TABS.some((t) => t.id === params.get('tab')) ? params.get('tab') : 'lessons';
  const concept = params.get('concept');
  const chart = ['growth', 'size', 'compare'].includes(params.get('chart')) ? params.get('chart') : 'growth';

  useEffect(() => { api.learningList().then((l) => setConcepts(l.filter((c) => !HIDDEN.includes(c.name)))).catch((e) => setError(e.message)); }, []);

  // tell the assistant which lesson is open
  useEffect(() => {
    setCtx(tab === 'lessons' && concept ? { type: 'concept', concept } : null);
    return () => setCtx(null);
  }, [tab, concept]); // eslint-disable-line react-hooks/exhaustive-deps

  const setTab = (id) => setParams(id === 'lessons' ? {} : { tab: id });
  const setChart = (id) => setParams({ tab: 'charts', chart: id });

  return (
    <div className="stack-lg narrow-wide">
      <Tabs label="Learning sections" idPrefix="learn" value={tab} onChange={setTab} tabs={TOP_TABS} fill />
      <div id="learn-panel" role="tabpanel" aria-labelledby={`learn-${tab}`}>
        {tab === 'lessons' && (concept ? <Lesson name={concept} /> : <TopicMap concepts={concepts} error={error} />)}
        {tab === 'visualizer' && <AlgorithmVisualizer initialAlgo={params.get('algo')} />}
        {tab === 'charts' && <Suspense fallback={<p className="muted">Loading charts…</p>}><ChartsTab chart={chart} setChart={setChart} /></Suspense>}
      </div>
    </div>
  );
}
