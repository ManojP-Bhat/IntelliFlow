import React, { useEffect, useRef, useState } from 'react';

// Small animation toolkit shared by every system design simulation.
// A simulation keeps its "world" in a ref, moves it forward in step(dt), and React redraws the SVG each frame.

/** Runs step(dtSeconds) on every animation frame while `running`. `speed` makes it faster or slower. */
export function useLoop(step, running, speed = 1) {
  const [, setFrame] = useState(0);
  const stepRef = useRef(step);
  stepRef.current = step;
  useEffect(() => {
    if (!running) return undefined;
    let raf;
    let last = performance.now();
    const loop = (now) => {
      const dt = Math.min(0.05, (now - last) / 1000) * speed; // a hidden tab never makes things jump
      last = now;
      stepRef.current(dt);
      setFrame((f) => (f + 1) % 1000000);
      raf = requestAnimationFrame(loop);
    };
    raf = requestAnimationFrame(loop);
    return () => cancelAnimationFrame(raf);
  }, [running, speed]);
}

/** Runs `fn` whenever a new command (same name twice is fine: the nonce changes) arrives from the player. */
export function useCommand(command, fn) {
  const fnRef = useRef(fn);
  fnRef.current = fn;
  useEffect(() => {
    if (command && command.name) fnRef.current(command.name);
  }, [command?.nonce]); // eslint-disable-line react-hooks/exhaustive-deps
}

export const lerp = (a, b, t) => a + (b - a) * t;
const ease = (t) => (t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2);

let nextId = 1;
/** A message travelling from one point to another in `dur` seconds. */
export function packet(from, to, dur, cls, label, data) {
  return { id: nextId++, from, to, t: 0, dur: Math.max(0.12, dur), cls, label, data };
}

/** Moves packets forward; returns the ones that arrived (and removes them from the list). */
export function advance(list, dt) {
  const arrived = [];
  for (let i = list.length - 1; i >= 0; i--) {
    const p = list[i];
    p.t += dt / p.dur;
    if (p.t >= 1) {
      arrived.push(p);
      list.splice(i, 1);
    }
  }
  return arrived.reverse();
}

/** Simple timers that follow the simulation clock (so they pause and speed up with it). */
export function runTimers(world, dt) {
  world.clock = (world.clock || 0) + dt;
  if (!world.timers || world.timers.length === 0) return;
  const due = world.timers.filter((t) => t.at <= world.clock);
  world.timers = world.timers.filter((t) => t.at > world.clock);
  due.forEach((t) => t.fn());
}
export function after(world, seconds, fn) {
  (world.timers = world.timers || []).push({ at: (world.clock || 0) + seconds, fn });
}

// ---------------------------------------------------------------- SVG pieces

export function Stage({ children, label, height = 360 }) {
  return (
    <div className="sd-stage-wrap">
      <svg className="sd-stage" viewBox={`0 0 640 ${height}`} role="img" aria-label={label} preserveAspectRatio="xMidYMid meet">
        {children}
      </svg>
    </div>
  );
}

/** A box such as "Browser" or "Database". */
export function Node({ x, y, w = 120, h = 56, title, sub, state = '', onClick, tone = '' }) {
  return (
    <g className={`sd-node ${state} ${tone}`} transform={`translate(${x - w / 2} ${y - h / 2})`} onClick={onClick}
       style={onClick ? { cursor: 'pointer' } : undefined} role={onClick ? 'button' : undefined}>
      <rect width={w} height={h} rx="12" />
      <text x={w / 2} y={sub ? h / 2 - 3 : h / 2 + 5} className="sd-t">{title}</text>
      {sub && <text x={w / 2} y={h / 2 + 15} className="sd-s">{sub}</text>}
    </g>
  );
}

export function Wire({ a, b, cls = '' }) {
  return <line className={`sd-wire ${cls}`} x1={a.x} y1={a.y} x2={b.x} y2={b.y} />;
}

export function Packet({ p, r = 7 }) {
  const t = ease(Math.min(1, p.t));
  const x = lerp(p.from.x, p.to.x, t);
  const y = lerp(p.from.y, p.to.y, t);
  return (
    <g className={`sd-pk ${p.cls || ''}`}>
      <circle cx={x} cy={y} r={r} />
      {p.label && <text x={x} y={y - r - 6}>{p.label}</text>}
    </g>
  );
}

// ---------------------------------------------------------------- controls

export function Slider({ label, value, min, max, step = 1, unit = '', onChange, hint }) {
  return (
    <div className="sd-slider">
      <div className="sd-slider-top"><span className="label inline">{label}</span><b>{value}{unit}</b></div>
      <input type="range" min={min} max={max} step={step} value={value} onChange={(e) => onChange(Number(e.target.value))} aria-label={label} />
      {hint && <p className="muted small">{hint}</p>}
    </div>
  );
}

export function Toggle({ label, checked, onChange }) {
  return (
    <label className="check sd-toggle">
      <input type="checkbox" checked={checked} onChange={(e) => onChange(e.target.checked)} />
      <span>{label}</span>
    </label>
  );
}

export function Stats({ items }) {
  return (
    <div className="sd-stats">
      {items.map(([num, label, cls]) => (
        <div key={label} className={'sd-stat ' + (cls || '')}><b>{num}</b><span>{label}</span></div>
      ))}
    </div>
  );
}
