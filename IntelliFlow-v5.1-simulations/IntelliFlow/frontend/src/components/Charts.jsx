import React, { useEffect, useState } from 'react';
import {
  LineChart, Line, BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer,
} from 'recharts';
import { api } from '../api.js';
import { useIsMobile } from '../hooks.js';
import { chartColors, useTheme } from '../theme.js';
const fmt = (v) => (v >= 1e9 ? (v / 1e9).toFixed(0) + 'B' : v >= 1e6 ? (v / 1e6).toFixed(0) + 'M' : v >= 1e3 ? (v / 1e3).toFixed(0) + 'k' : v);

function ScaleToggle({ log, setLog }) {
  return (
    <label className="check">
      <input type="checkbox" checked={log} onChange={(e) => setLog(e.target.checked)} />
      <span>Log scale <span className="muted">(recommended: otherwise the small curves look flat)</span></span>
    </label>
  );
}

function Hint({ children }) {
  return <p className="hint"><span aria-hidden="true">💡</span> <span><b>How to read this:</b> {children}</span></p>;
}

function Loading({ error }) {
  return error ? <div className="alert error">{error}</div> : <p className="muted">Loading chart…</p>;
}

/** Big-O growth curves: how many steps for input size n */
export function GrowthChart() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [log, setLog] = useState(true);
  const mobile = useIsMobile();
  const [theme] = useTheme();
  const cc = chartColors(theme);
  const COLORS = cc.series;
  useEffect(() => { api.growth().then(setData).catch((e) => setError(e.message)); }, []);
  if (!data) return <Loading error={error} />;
  return (
    <div>
      <h2 className="h3">How fast does the work grow?</h2>
      <Hint>Each line is a Big-O class. A line that shoots up is slow for big inputs. O(1) and O(log n) barely move, while O(n²) and O(2ⁿ) explode.</Hint>
      <ScaleToggle log={log} setLog={setLog} />
      <ResponsiveContainer width="100%" height={mobile ? 300 : 380}>
        <LineChart data={data.points} margin={{ top: 10, right: 12, left: mobile ? 0 : 25, bottom: 20 }}>
          <CartesianGrid strokeDasharray="3 3" />
          <XAxis dataKey="n" label={{ value: 'Input size n', position: 'insideBottom', offset: -10 }} />
          <YAxis scale={log ? 'log' : 'auto'} domain={log ? [0.5, 'auto'] : [0, 'auto']} allowDataOverflow tickFormatter={fmt}
                 width={mobile ? 38 : 60} label={mobile ? undefined : { value: 'Steps (illustrative)', angle: -90, position: 'insideLeft' }} />
          <Tooltip formatter={(v) => (v == null ? '–' : v.toLocaleString())} />
          <Legend verticalAlign="top" />
          {data.curves.map((c, i) => (
            <Line key={c.key} type="monotone" dataKey={c.key} name={c.label} stroke={COLORS[i % COLORS.length]}
                  strokeWidth={2} dot={false} connectNulls={false} />
          ))}
        </LineChart>
      </ResponsiveContainer>
      <p className="fineprint">{data.note}</p>
    </div>
  );
}

/** Complexity table + bar chart of steps at a chosen n */
export function ComplexityChart() {
  const [n, setN] = useState(1000);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const mobile = useIsMobile();
  const [theme] = useTheme();
  const cc = chartColors(theme);
  const COLORS = cc.series;
  useEffect(() => { setData(null); api.algorithms(n).then(setData).catch((e) => setError(e.message)); }, [n]);
  if (!data) return <Loading error={error} />;
  const chartData = data.algorithms.map((a) => ({ name: a.name, steps: a.steps ?? 0 }));
  return (
    <div>
      <h2 className="h3">How many steps for a given input size?</h2>
      <Hint>Choose how many items the algorithm has to handle. Shorter bars mean fewer steps, so a faster algorithm.</Hint>
      <div className="row mb-sm">
        <label className="label inline" htmlFor="size-n">Input size n =</label>
        <select id="size-n" className="auto" value={n} onChange={(e) => setN(Number(e.target.value))}>
          {[10, 100, 1000, 10000, 100000].map((v) => <option key={v} value={v}>{v.toLocaleString()}</option>)}
        </select>
      </div>
      <ResponsiveContainer width="100%" height={mobile ? 300 : 340}>
        <BarChart data={chartData} margin={{ top: 10, right: 12, left: 0, bottom: 70 }}>
          <CartesianGrid strokeDasharray="3 3" />
          <XAxis dataKey="name" interval={0} angle={-35} textAnchor="end" height={80} fontSize={12} />
          <YAxis scale="log" domain={[1, 'auto']} allowDataOverflow tickFormatter={fmt} width={mobile ? 38 : 60} />
          <Tooltip formatter={(v) => (v === 0 ? 'too large to show' : v.toLocaleString() + ' steps')} />
          <Bar dataKey="steps" fill={cc.primary} />
        </BarChart>
      </ResponsiveContainer>
      <p className="fineprint">{data.note} The scale is logarithmic. A missing bar means the number is astronomically large, such as 2ⁿ.</p>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Algorithm</th><th>Best</th><th>Average</th><th>Worst</th><th>Space</th></tr></thead>
          <tbody>
            {data.algorithms.map((a) => (
              <tr key={a.name}><td><b>{a.name}</b></td><td>{a.best}</td><td>{a.average}</td><td>{a.worst}</td><td>{a.space}</td></tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

/** Compare chosen algorithms, e.g. Bubble Sort vs Merge Sort vs Quick Sort */
export function CompareChart() {
  const ALL = ['Linear Search', 'Binary Search', 'Hash Table Lookup', 'Bubble Sort', 'Selection Sort', 'Insertion Sort',
    'Merge Sort', 'Quick Sort', 'Heap Sort', 'Naive Fibonacci'];
  const [chosen, setChosen] = useState(['Bubble Sort', 'Merge Sort', 'Quick Sort']);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [log, setLog] = useState(true);
  const mobile = useIsMobile();
  const [theme] = useTheme();
  const cc = chartColors(theme);
  const COLORS = cc.series;

  useEffect(() => {
    if (chosen.length === 0) { setData(null); return; }
    setError('');
    api.compare(chosen).then(setData).catch((e) => setError(e.message));
  }, [chosen]);

  const toggle = (name) => setChosen((c) => (c.includes(name) ? c.filter((x) => x !== name) : c.length < 6 ? [...c, name] : c));

  return (
    <div>
      <h2 className="h3">Compare algorithms side by side</h2>
      <Hint>Tap up to 6 algorithms. The lower a line sits, the fewer steps it needs. Try Bubble Sort against Merge Sort.</Hint>
      <div className="chip-wrap" role="group" aria-label="Algorithms to compare">
        {ALL.map((a) => (
          <button type="button" key={a} className={'chip' + (chosen.includes(a) ? ' active' : '')} aria-pressed={chosen.includes(a)} onClick={() => toggle(a)}>{a}</button>
        ))}
      </div>
      {error && <div className="alert error">{error}</div>}
      {chosen.length === 0 && <p className="muted">Select at least one algorithm.</p>}
      {data && (
        <>
          <ScaleToggle log={log} setLog={setLog} />
          <ResponsiveContainer width="100%" height={mobile ? 300 : 380}>
            <LineChart data={data.points} margin={{ top: 10, right: 12, left: 0, bottom: 20 }}>
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis dataKey="n" label={{ value: 'Input size n', position: 'insideBottom', offset: -10 }} />
              <YAxis scale={log ? 'log' : 'auto'} domain={log ? [1, 'auto'] : [0, 'auto']} allowDataOverflow tickFormatter={fmt} width={mobile ? 38 : 60} />
              <Tooltip formatter={(v) => (v == null ? 'too large' : v.toLocaleString() + ' steps')} />
              <Legend verticalAlign="top" />
              {data.algorithms.map((name, i) => (
                <Line key={name} type="monotone" dataKey={name} stroke={COLORS[i % COLORS.length]} strokeWidth={2} />
              ))}
            </LineChart>
          </ResponsiveContainer>
          <p className="fineprint">{data.note}</p>
          <div className="table-wrap">
            <table>
              <thead><tr><th>Algorithm</th><th>Best</th><th>Average</th><th>Worst</th><th>Space</th></tr></thead>
              <tbody>
                {data.details.map((a) => (
                  <tr key={a.name}><td><b>{a.name}</b></td><td>{a.best}</td><td>{a.average}</td><td>{a.worst}</td><td>{a.space}</td></tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}
    </div>
  );
}
