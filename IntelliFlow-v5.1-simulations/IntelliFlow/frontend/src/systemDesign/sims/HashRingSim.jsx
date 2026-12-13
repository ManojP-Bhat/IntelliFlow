import React, { useRef } from 'react';
import Segmented from '../../components/Segmented.jsx';
import SimFrame from '../SimFrame.jsx';
import { Slider, Stage, Stats, useCommand, useLoop } from '../engine.jsx';

// Sharding data over servers. With "hash mod N", changing N moves almost every key.
// With consistent hashing, servers and keys sit on a ring; a key belongs to the next server clockwise,
// so adding or removing one server only moves the keys next to it.
const CX = 320;
const CY = 178;
const R = 125;
const KEY_COUNT = 32;
const SERVER_NAMES = ['S1', 'S2', 'S3', 'S4', 'S5', 'S6'];

// FNV-1a followed by a bit-mixing step, so similar names (user:101, user:102 …) land far apart on the ring.
function hash(str) {
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193) >>> 0; }
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b) >>> 0;
  h ^= h >>> 13; h = Math.imul(h, 0xc2b2ae35) >>> 0;
  h ^= h >>> 16;
  return h >>> 0;
}
const KEYS = Array.from({ length: KEY_COUNT }, (_, i) => {
  const name = `user:${101 + i}`;
  const h = hash(name);
  return { name, h, pos: h / 4294967296 };
});
// Real systems hash the server name too. Here the servers sit at evenly spread points so the picture stays easy to
// read (with only a few random points the arcs would be very uneven, which is what "virtual nodes" fix).
const SERVER_POS = [0.06, 0.31, 0.56, 0.81, 0.44, 0.93];
const SERVERS = SERVER_NAMES.map((name, i) => ({ name, pos: SERVER_POS[i] }));

function assign(mode, count) {
  const active = SERVERS.slice(0, count);
  if (mode === 'mod') return KEYS.map((k) => active[k.h % count].name);
  const sorted = [...active].sort((a, b) => a.pos - b.pos);
  return KEYS.map((k) => (sorted.find((s) => s.pos >= k.pos) || sorted[0]).name);
}
const point = (pos, r = R) => {
  const a = pos * 2 * Math.PI - Math.PI / 2;
  return { x: CX + r * Math.cos(a), y: CY + r * Math.sin(a) };
};
function arc(from, to, r) {
  let span = to - from;
  if (span <= 0) span += 1;
  const a = point(from, r);
  const b = point(from + span, r);
  return `M ${a.x} ${a.y} A ${r} ${r} 0 ${span > 0.5 ? 1 : 0} 1 ${b.x} ${b.y}`;
}

export const RING_DEFAULTS = { servers: 4, mode: 'ring' };

export default function HashRingSim({ params, set, running, speed, command, player }) {
  const w = useRef({ t: 0, prev: null, prevKey: '', moved: new Set(), movedAt: -10, last: null }).current;

  const owners = assign(params.mode, params.servers);
  const key = `${params.mode}:${params.servers}`;
  if (w.prevKey !== key) {
    if (w.prev && w.prevKey.split(':')[0] === params.mode) {
      // Only compare when the number of servers changed (switching the method is not a "move").
      const moved = new Set();
      owners.forEach((o, i) => { if (o !== w.prev[i]) moved.add(i); });
      w.moved = moved;
      w.movedAt = w.t;
      w.last = { moved: moved.size, from: Number(w.prevKey.split(':')[1]), to: params.servers };
    } else {
      w.moved = new Set();
      w.last = null;
    }
    w.prev = owners;
    w.prevKey = key;
  }

  useLoop((dt) => { w.t += dt; }, running, speed);
  useCommand(command, (name) => {
    if (name === 'add' && params.servers < 6) set({ servers: params.servers + 1 }, true);
    if (name === 'remove' && params.servers > 2) set({ servers: params.servers - 1 }, true);
  });

  const active = SERVERS.slice(0, params.servers);
  const sorted = [...active].sort((a, b) => a.pos - b.pos);
  const colorOf = (name) => 'sd-c' + SERVER_NAMES.indexOf(name);
  const since = w.t - w.movedAt;
  const pulse = since < 2.5 ? 1 - since / 2.5 : 0;
  const counts = active.map((s) => owners.filter((o) => o === s.name).length);

  const stage = (
    <Stage label={`${KEY_COUNT} keys spread over ${params.servers} servers using ${params.mode === 'ring' ? 'consistent hashing' : 'hash mod N'}`}>
      <text x="16" y="350" className="sd-note">{params.mode === 'ring' ? 'Consistent hashing: each key goes to the next server clockwise' : `hash(key) mod ${params.servers}: the remainder picks the server`}</text>
      <circle cx={CX} cy={CY} r={R} className="sd-ring" />
      {params.mode === 'ring' && sorted.map((s, i) => {
        const prev = sorted[(i - 1 + sorted.length) % sorted.length];
        return <path key={s.name} d={arc(prev.pos, s.pos, R + 16)} className={'sd-arc ' + colorOf(s.name)} />;
      })}
      {KEYS.map((k, i) => {
        const p = point(k.pos);
        const isMoved = w.moved.has(i);
        return (
          <g key={k.name} className={'sd-key ' + colorOf(owners[i])}>
            {isMoved && pulse > 0 && <circle cx={p.x} cy={p.y} r={7 + (1 - pulse) * 14} className="sd-halo" opacity={pulse} />}
            <circle cx={p.x} cy={p.y} r={isMoved && pulse > 0 ? 7 : 5.5} />
          </g>
        );
      })}
      {active.map((s) => {
        const p = point(s.pos, R + 16);
        const lp = point(s.pos, R + 40);
        return (
          <g key={s.name} className={'sd-server ' + colorOf(s.name)}>
            <rect x={p.x - 11} y={p.y - 11} width="22" height="22" rx="5" />
            <text x={lp.x} y={lp.y + 5}>{s.name}</text>
          </g>
        );
      })}
      <text x={CX} y={CY - 6} className="sd-clock center">{w.last ? `${w.last.moved} of ${KEY_COUNT}` : `${params.servers} servers`}</text>
      <text x={CX} y={CY + 16} className="sd-note center">{w.last ? `keys moved (${w.last.from} → ${w.last.to} servers)` : `${KEY_COUNT} keys (dots)`}</text>
    </Stage>
  );

  const ideal = Math.round(KEY_COUNT / params.servers);
  const stats = (
    <div className="stack">
      <Stats items={[
        [w.last ? `${Math.round((w.last.moved / KEY_COUNT) * 100)}%` : '–', 'Keys moved last change', w.last && w.last.moved / KEY_COUNT > 0.5 ? 'bad' : w.last ? 'good' : ''],
        [w.last ? `${Math.round((Math.abs(w.last.to - w.last.from) / Math.max(w.last.to, w.last.from)) * 100)}%` : '–', 'Minimum possible'],
        [params.servers, 'Servers'],
        [KEY_COUNT, 'Keys'],
      ]} />
      <div className="panel">
        <h3 className="h3">Keys per server <span className="muted small">(ideal ≈ {ideal})</span></h3>
        {active.map((s, i) => (
          <div className="bar-row" key={s.name}>
            <span className="name">{s.name}</span>
            <div className="bar"><div className={'sd-fill ' + colorOf(s.name)} style={{ width: `${(counts[i] / KEY_COUNT) * 100 * 2}%` }} /></div>
            <span className="val">{counts[i]}</span>
          </div>
        ))}
      </div>
    </div>
  );

  const controls = (
    <div className="stack">
      <div>
        <span className="label">How keys are placed</span>
        <Segmented block label="Method" value={params.mode} onChange={(v) => set({ mode: v })}
                   options={[{ value: 'mod', label: 'hash mod N' }, { value: 'ring', label: 'Consistent hashing' }]} />
      </div>
      <Slider label="Servers" value={params.servers} min={2} max={6} onChange={(v) => set({ servers: v })} />
      <div className="row">
        <button className="btn grow" onClick={() => set({ servers: Math.min(6, params.servers + 1) })} disabled={params.servers >= 6}>Add a server</button>
        <button className="btn secondary grow" onClick={() => set({ servers: Math.max(2, params.servers - 1) })} disabled={params.servers <= 2}>Remove one</button>
      </div>
      <p className="muted small">Moved keys pulse. Compare how many move with each method when you add a server.</p>
    </div>
  );

  return <SimFrame stage={stage} player={player} stats={stats} controls={controls} />;
}
