import React, { useEffect, useMemo, useState } from 'react';
import { ALGOS, parseNumbers } from '../algorithms.js';
import ArrayCells from './ArrayCells.jsx';
import Icon from './Icons.jsx';
import Segmented from './Segmented.jsx';

export default function AlgorithmVisualizer({ initialAlgo }) {
  const start = ALGOS[initialAlgo] ? initialAlgo : 'Binary Search';
  const [algo, setAlgo] = useState(start);
  const [text, setText] = useState(ALGOS[start].def);
  const [target, setTarget] = useState(String(ALGOS[start].target));
  // "applied" is what is currently being animated; text/target above are just what the student is typing
  const [applied, setApplied] = useState({ algo: start, nums: parseNumbers(ALGOS[start].def), target: ALGOS[start].target });
  const [idx, setIdx] = useState(0);
  const [playing, setPlaying] = useState(false);
  const [error, setError] = useState('');

  const cfg = ALGOS[algo];
  const steps = useMemo(() => ALGOS[applied.algo].build(applied.nums, applied.target), [applied]);
  const last = steps.length - 1;
  const step = steps[Math.min(idx, last)];

  useEffect(() => {
    if (!playing) return undefined;
    if (idx >= last) { setPlaying(false); return undefined; }
    const id = setTimeout(() => setIdx((i) => i + 1), 1400);
    return () => clearTimeout(id);
  }, [playing, idx, last]);

  const apply = (a, t, tg) => {
    const nums = parseNumbers(t);
    if (!nums) { setError('Enter 2 to 12 whole numbers separated by commas, for example 5, 1, 4.'); return false; }
    const tgNum = Number(tg);
    if (ALGOS[a].needsTarget && (tg.trim() === '' || !Number.isInteger(tgNum))) { setError('The target must be a whole number.'); return false; }
    setError(''); setIdx(0); setPlaying(false);
    setApplied({ algo: a, nums, target: tgNum });
    return true;
  };

  const changeAlgo = (a) => {
    setAlgo(a); setText(ALGOS[a].def); setTarget(String(ALGOS[a].target));
    apply(a, ALGOS[a].def, String(ALGOS[a].target));
  };

  return (
    <div className="stack">
      <header>
        <h1>Visualizer</h1>
        <p className="lead">Pick an algorithm, type your own numbers, and walk through it one step at a time.</p>
      </header>

      <Segmented block label="Algorithm" value={algo} onChange={changeAlgo} options={Object.keys(ALGOS).map((a) => ({ value: a, label: a }))} />

      <form className="panel viz-form" onSubmit={(e) => { e.preventDefault(); apply(algo, text, target); }}>
        <div className="viz-fields">
          <div className="grow">
            <label className="label" htmlFor="viz-nums">Numbers <span className="muted">(2 to 12, separated by commas)</span></label>
            <input id="viz-nums" value={text} onChange={(e) => setText(e.target.value)} inputMode="text" />
          </div>
          {cfg.needsTarget && (
            <div className="viz-target">
              <label className="label" htmlFor="viz-target">Look for</label>
              <input id="viz-target" value={target} onChange={(e) => setTarget(e.target.value)} inputMode="numeric" />
            </div>
          )}
          <button className="btn secondary">Restart</button>
        </div>
        {error && <div className="alert error" role="alert">{error}</div>}
      </form>

      <section className="panel viz-stage">
        <ArrayCells step={step} algo={applied.algo} />
        <div className="stepbox" aria-live="polite"><span className="small muted">Step {Math.min(idx, last) + 1} of {steps.length}</span>{step.text}</div>
        <div className="viz-controls">
          <button className="btn secondary" disabled={idx === 0} onClick={() => { setPlaying(false); setIdx(idx - 1); }}><Icon name="left" size={18} /> Back</button>
          <button className="btn ghost" onClick={() => { if (idx >= last) setIdx(0); setPlaying(!playing); }} aria-pressed={playing}>
            <Icon name={playing ? 'pause' : 'play'} size={16} /> {playing ? 'Pause' : idx >= last ? 'Replay' : 'Play'}
          </button>
          <button className="btn" disabled={idx >= last} onClick={() => { setPlaying(false); setIdx(idx + 1); }}>Next <Icon name="right" size={18} /></button>
        </div>
        <p className="viz-tip"><Icon name="bulb" size={16} /> {ALGOS[applied.algo].tip}</p>
        <p className="legend">
          <span><i className="sw active" /> being checked</span>
          <span><i className="sw found" /> found / sorted</span>
          {applied.algo === 'Bubble Sort' && <span><i className="sw swap" /> swapped</span>}
          {applied.algo === 'Binary Search' && <span><i className="sw out" /> discarded</span>}
        </p>
      </section>
    </div>
  );
}
