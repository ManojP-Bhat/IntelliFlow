import React, { useRef } from 'react';
import Segmented from '../../components/Segmented.jsx';
import SimFrame from '../SimFrame.jsx';
import { Node, Packet, Slider, Stage, Stats, Wire, advance, after, packet, runTimers, useCommand, useLoop } from '../engine.jsx';

// Cache-aside: the app asks the cache first. A hit is answered at once; a miss goes to the slow database
// and the answer is stored in the cache, pushing out an older item when the cache is full.
const APP = { x: 80, y: 150 };
const CACHE = { x: 320, y: 150 };
const DB = { x: 560, y: 150 };
const KEYS = ['A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J'];
const POPULAR = [30, 20, 14, 10, 8, 6, 4, 3, 3, 2]; // a few items are asked for far more often
const HIT_MS = 1;
const MISS_MS = 50;

export const CACHE_DEFAULTS = { size: 4, rate: 1.5, pattern: 'popular', policy: 'lru' };

function pickKey(pattern) {
  if (pattern === 'uniform') return KEYS[Math.floor(Math.random() * KEYS.length)];
  let r = Math.random() * POPULAR.reduce((a, b) => a + b, 0);
  for (let i = 0; i < KEYS.length; i++) { r -= POPULAR[i]; if (r <= 0) return KEYS[i]; }
  return KEYS[0];
}

export default function CacheSim({ params, set, running, speed, command, player }) {
  const w = useRef({ t: 0, acc: 0, packets: [], slots: [], hits: 0, misses: 0, recent: [], flashes: [], evicted: null, dbBusy: 0 }).current;
  if (w.slots.length > params.size) w.slots.length = params.size; // shrinking the cache drops the newest extra slots

  const slotX = (i) => CACHE.x - ((params.size - 1) * 40) / 2 + i * 40;
  const flash = (i, cls) => w.flashes.push({ i, cls, until: w.t + 0.7 });
  const record = (hit) => { w.recent.push(hit); if (w.recent.length > 24) w.recent.shift(); };

  const store = (key) => {
    const existing = w.slots.findIndex((s) => s.key === key);
    if (existing >= 0) { w.slots[existing].used = w.t; return existing; }
    if (w.slots.length < params.size) { w.slots.push({ key, used: w.t, added: w.t }); return w.slots.length - 1; }
    const field = params.policy === 'lru' ? 'used' : 'added';
    let victim = 0;
    w.slots.forEach((s, i) => { if (s[field] < w.slots[victim][field]) victim = i; });
    w.evicted = { key: w.slots[victim].key, i: victim, until: w.t + 1.1 };
    w.slots[victim] = { key, used: w.t, added: w.t };
    return victim;
  };

  useLoop((dt) => {
    w.t += dt;
    runTimers(w, dt);
    w.acc += dt * params.rate;
    while (w.acc >= 1) {
      w.acc -= 1;
      const key = pickKey(params.pattern);
      w.packets.push(packet(APP, CACHE, 0.55, 'req', key, { kind: 'ask', key }));
    }
    for (const p of advance(w.packets, dt)) {
      const { kind, key } = p.data;
      if (kind === 'ask') {
        const i = w.slots.findIndex((s) => s.key === key);
        if (i >= 0) {
          w.slots[i].used = w.t;
          w.hits += 1; record(true); flash(i, 'hit');
          w.packets.push(packet(CACHE, APP, 0.45, 'ok', key + ' ✓', { kind: 'done' }));
        } else {
          w.misses += 1; record(false);
          w.missFlash = w.t + 0.6;
          w.packets.push(packet(CACHE, DB, 0.6, 'slow', key + '?', { kind: 'db', key }));
        }
      } else if (kind === 'db') {
        w.dbBusy += 1;
        after(w, 0.7, () => {
          w.dbBusy -= 1;
          w.packets.push(packet(DB, CACHE, 0.6, 'slow', key, { kind: 'fill', key }));
        });
      } else if (kind === 'fill') {
        flash(store(key), 'new');
        w.packets.push(packet(CACHE, APP, 0.45, 'ok', key, { kind: 'done' }));
      }
    }
    w.flashes = w.flashes.filter((f) => f.until > w.t);
    if (w.evicted && w.evicted.until < w.t) w.evicted = null;
  }, running, speed);

  const clear = () => { w.slots = []; w.hits = 0; w.misses = 0; w.recent = []; };
  useCommand(command, (name) => { if (name === 'clear') clear(); });

  const total = w.hits + w.misses;
  const hitRate = total ? Math.round((w.hits / total) * 100) : 0;
  const avg = total ? (w.hits * HIT_MS + w.misses * MISS_MS) / total : 0;

  const stage = (
    <Stage label={`Cache with ${params.size} slots in front of a database`}>
      <Wire a={APP} b={CACHE} cls="on" />
      <Wire a={CACHE} b={DB} cls={w.dbBusy ? 'on' : ''} />
      <text x="16" y="26" className="sd-note">Ask the cache first · hit ≈ {HIT_MS} ms · miss ≈ {MISS_MS} ms</text>
      <Node {...APP} w={110} title="App server" sub="needs data" />
      <Node {...CACHE} w={150} title="Cache (memory)" sub={`${w.slots.length}/${params.size} items`} state="active" />
      <Node {...DB} w={120} title="Database" sub={w.dbBusy ? 'reading disk…' : 'slow but complete'} state={w.dbBusy ? 'active' : ''} />
      {w.missFlash > w.t && <text x={CACHE.x} y={CACHE.y - 40} className="sd-err center">MISS</text>}
      <text x={CACHE.x} y={232} className="sd-note center">cache slots ({params.policy === 'lru' ? 'evicts least recently used' : 'evicts oldest first'})</text>
      {Array.from({ length: params.size }).map((_, i) => {
        const s = w.slots[i];
        const f = w.flashes.find((x) => x.i === i);
        return (
          <g key={i} className={'sd-slot ' + (f ? f.cls : '') + (s ? '' : ' empty')}>
            <rect x={slotX(i) - 17} y={244} width="34" height="34" rx="8" />
            <text x={slotX(i)} y={266}>{s ? s.key : ''}</text>
          </g>
        );
      })}
      {w.evicted && (
        <text x={slotX(w.evicted.i)} y={300 + (1.1 - (w.evicted.until - w.t)) * 22} className="sd-err center" opacity={Math.max(0, (w.evicted.until - w.t) / 1.1)}>{w.evicted.key} out</text>
      )}
      <g transform="translate(20 330)">
        <text x="0" y="12" className="sd-note">last requests:</text>
        {w.recent.map((h, i) => <rect key={i} x={96 + i * 21} y={0} width="16" height="16" rx="4" className={h ? 'sd-hit' : 'sd-miss'} />)}
      </g>
      {w.packets.map((p) => <Packet key={p.id} p={p} />)}
    </Stage>
  );

  const stats = (
    <Stats items={[
      [total ? `${hitRate}%` : '–', 'Hit rate', hitRate >= 70 ? 'good' : ''],
      [total ? `${avg.toFixed(0)} ms` : '–', 'Average response'],
      [w.hits, 'Hits (fast)'],
      [w.misses, 'Misses (database)'],
    ]} />
  );

  const controls = (
    <div className="stack">
      <Slider label="Cache size" value={params.size} min={1} max={8} unit=" items" onChange={(v) => set({ size: v })} hint={`The database holds ${KEYS.length} items (A–J).`} />
      <div>
        <span className="label">What do users ask for?</span>
        <Segmented block label="Access pattern" value={params.pattern} onChange={(v) => set({ pattern: v })}
                   options={[{ value: 'popular', label: 'A few popular items' }, { value: 'uniform', label: 'Everything equally' }]} />
      </div>
      <div>
        <span className="label">When full, remove…</span>
        <Segmented block label="Eviction policy" value={params.policy} onChange={(v) => set({ policy: v })}
                   options={[{ value: 'lru', label: 'Least recently used' }, { value: 'fifo', label: 'Oldest (FIFO)' }]} />
      </div>
      <Slider label="Requests per second" value={params.rate} min={0.5} max={5} step={0.5} onChange={(v) => set({ rate: v })} />
      <button className="btn secondary block" onClick={() => { clear(); set({}); }}>Empty the cache (cold start)</button>
    </div>
  );

  return <SimFrame stage={stage} player={player} stats={stats} controls={controls} />;
}
