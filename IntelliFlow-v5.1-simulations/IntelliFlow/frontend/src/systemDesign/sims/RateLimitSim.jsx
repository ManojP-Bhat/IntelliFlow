import React, { useRef } from 'react';
import SimFrame from '../SimFrame.jsx';
import { Node, Packet, Slider, Stage, Stats, Wire, advance, after, packet, runTimers, useCommand, useLoop } from '../engine.jsx';

// Token bucket: tokens drip into a bucket at a fixed rate (up to its size). Every request must take one token.
// No token left -> the request is rejected with "429 Too Many Requests". The bucket size allows short bursts.
const CLIENT = { x: 75, y: 170 };
const BUCKET = { x: 320, y: 170 };
const API = { x: 560, y: 170 };

export const RATE_DEFAULTS = { capacity: 5, refill: 1, rate: 1.5 };

export default function RateLimitSim({ params, set, running, speed, command, player }) {
  const w = useRef({ t: 0, acc: 0, tokens: 5, packets: [], accepted: 0, rejected: 0, recent: [] }).current;
  if (w.tokens > params.capacity) w.tokens = params.capacity;

  const send = () => w.packets.push(packet(CLIENT, BUCKET, 0.5, 'req', '', { kind: 'in' }));
  const burst = (count) => { for (let i = 0; i < count; i++) after(w, i * 0.07, send); };
  const record = (ok) => { w.recent.push(ok); if (w.recent.length > 24) w.recent.shift(); };

  useLoop((dt) => {
    w.t += dt;
    runTimers(w, dt);
    w.tokens = Math.min(params.capacity, w.tokens + params.refill * dt);
    w.acc += dt * params.rate;
    while (w.acc >= 1) { w.acc -= 1; send(); }
    for (const p of advance(w.packets, dt)) {
      if (p.data.kind === 'in') {
        if (w.tokens >= 1) {
          w.tokens -= 1; w.accepted += 1; record(true);
          w.packets.push(packet(BUCKET, API, 0.5, 'ok', '', { kind: 'pass' }));
        } else {
          w.rejected += 1; record(false);
          w.packets.push(packet(BUCKET, CLIENT, 0.5, 'bad', '429', { kind: 'reject' }));
        }
      }
    }
  }, running, speed);

  useCommand(command, (name) => {
    if (name === 'burst') burst(10);
    if (name === 'reset') { w.accepted = 0; w.rejected = 0; w.recent = []; w.tokens = params.capacity; }
  });

  const whole = Math.floor(w.tokens);
  const frac = w.tokens - whole;
  const cols = 5;
  const total = w.accepted + w.rejected;

  const stage = (
    <Stage label={`Token bucket holding ${whole} of ${params.capacity} tokens`}>
      <Wire a={CLIENT} b={{ x: BUCKET.x - 70, y: BUCKET.y }} cls="on" />
      <Wire a={{ x: BUCKET.x + 70, y: BUCKET.y }} b={API} cls="on" />
      <text x="16" y="26" className="sd-note">+{params.refill} token/s · bucket holds {params.capacity} · traffic {params.rate} req/s</text>
      <Node {...CLIENT} w={110} title="Clients" sub={`${params.rate} req/s`} />
      <Node {...API} w={110} title="API server" sub="protected" />
      {/* the bucket */}
      <path className="sd-bucket" d={`M ${BUCKET.x - 70} ${BUCKET.y - 80} L ${BUCKET.x - 56} ${BUCKET.y + 70} Q ${BUCKET.x} ${BUCKET.y + 84} ${BUCKET.x + 56} ${BUCKET.y + 70} L ${BUCKET.x + 70} ${BUCKET.y - 80}`} />
      <text x={BUCKET.x} y={BUCKET.y - 92} className="sd-t center">Token bucket</text>
      {Array.from({ length: params.capacity }).map((_, i) => {
        const row = Math.floor(i / cols);
        const col = i % cols;
        const x = BUCKET.x - 44 + col * 22;
        const y = BUCKET.y + 52 - row * 24;
        return <circle key={i} cx={x} cy={y} r="9" className={i < whole ? 'sd-token' : 'sd-token empty'} />;
      })}
      {whole < params.capacity && <circle cx={BUCKET.x} cy={BUCKET.y - 120 + frac * 60} r="6" className="sd-token drop" opacity={0.35 + frac * 0.65} />}
      <text x={BUCKET.x} y={BUCKET.y + 106} className="sd-clock center small">{whole} / {params.capacity} tokens</text>
      <g transform="translate(20 330)">
        <text x="0" y="12" className="sd-note">last requests:</text>
        {w.recent.map((ok, i) => <rect key={i} x={96 + i * 21} y={0} width="16" height="16" rx="4" className={ok ? 'sd-hit' : 'sd-miss'} />)}
      </g>
      {w.packets.map((p) => <Packet key={p.id} p={p} r={6} />)}
    </Stage>
  );

  const stats = (
    <Stats items={[
      [w.accepted, 'Allowed through'],
      [w.rejected, 'Rejected (429)', w.rejected ? 'bad' : ''],
      [total ? `${Math.round((w.accepted / total) * 100)}%` : '–', 'Allowed'],
      [`${whole}/${params.capacity}`, 'Tokens left'],
    ]} />
  );

  const controls = (
    <div className="stack">
      <Slider label="Bucket size (burst allowance)" value={params.capacity} min={1} max={10} unit=" tokens" onChange={(v) => set({ capacity: v })} />
      <Slider label="Refill speed (tokens per second)" value={params.refill} min={0.5} max={5} step={0.5} unit="/s" onChange={(v) => set({ refill: v })} hint="This is the long-run limit: on average, no more than this many requests per second get through." />
      <Slider label="Normal traffic" value={params.rate} min={0} max={5} step={0.5} unit=" req/s" onChange={(v) => set({ rate: v })} />
      <button className="btn block" onClick={() => { burst(10); set({}); }}>Send a burst of 10 requests</button>
      <button className="btn secondary block" onClick={() => { w.accepted = 0; w.rejected = 0; w.recent = []; set({}); }}>Reset counters</button>
    </div>
  );

  return <SimFrame stage={stage} player={player} stats={stats} controls={controls} />;
}
