import React, { useRef } from 'react';
import Segmented from '../../components/Segmented.jsx';
import SimFrame from '../SimFrame.jsx';
import { Node, Packet, Slider, Stage, Stats, Toggle, Wire, advance, packet, useCommand, useLoop } from '../engine.jsx';

// A load balancer spreads incoming requests over several servers.
// Each server works on one request at a time and keeps a short queue; a full queue or a dead server means an error.
const CLIENT = { x: 70, y: 180 };
const LB = { x: 245, y: 180 };
const SERVER_X = 535;
const QUEUE_MAX = 5;
const SERVICE = 0.75; // seconds of work per request on a normal server
const serverY = (n, i) => 40 + (i + 0.5) * (280 / n);
const ALGO_NAME = { rr: 'Round robin', least: 'Least connections', random: 'Random' };

export const LB_DEFAULTS = { servers: 3, rate: 3, algo: 'rr', slow: false, health: true };

const newServer = (i) => ({ id: i, queue: [], busy: 0, current: null, up: true, handled: 0, flash: 0, flashText: '' });

export default function LoadBalancerSim({ params, set, running, speed, command, player }) {
  const w = useRef({ t: 0, acc: 0, rr: 0, packets: [], servers: [0, 1, 2].map(newServer), served: 0, latency: 0, errors: 0 }).current;

  // Match the number of servers to the setting (existing servers keep their state).
  while (w.servers.length < params.servers) w.servers.push(newServer(w.servers.length));
  if (w.servers.length > params.servers) w.servers.length = params.servers;
  const n = w.servers.length;
  const pos = (i) => ({ x: SERVER_X, y: serverY(n, i) });
  const serviceTime = (s) => (params.slow && s.id === 0 ? SERVICE * 3 : SERVICE);

  const choose = () => {
    const candidates = w.servers.filter((s) => s.up || !params.health);
    if (candidates.length === 0) return null;
    if (params.algo === 'random') return candidates[Math.floor(Math.random() * candidates.length)];
    if (params.algo === 'least') return candidates.reduce((best, s) => ((s.queue.length + (s.current ? 1 : 0)) < (best.queue.length + (best.current ? 1 : 0)) ? s : best));
    const s = candidates[w.rr % candidates.length];
    w.rr += 1;
    return s;
  };
  const fail = (s, text) => { w.errors += 1; if (s) { s.flash = 0.8; s.flashText = text; } };

  useLoop((dt) => {
    w.t += dt;
    w.acc += dt * params.rate;
    while (w.acc >= 1) {
      w.acc -= 1;
      w.packets.push(packet(CLIENT, LB, 0.45, 'req', '', { kind: 'toLb', born: w.t }));
    }
    for (const p of advance(w.packets, dt)) {
      if (p.data.kind === 'toLb') {
        const s = choose();
        if (!s) { fail(null); continue; }
        w.packets.push(packet(LB, pos(w.servers.indexOf(s)), 0.45, 'req', '', { kind: 'toServer', born: p.data.born, server: s }));
      } else if (p.data.kind === 'toServer') {
        const s = p.data.server;
        if (!w.servers.includes(s)) continue;
        if (!s.up) fail(s, '502 server down');
        else if (s.queue.length >= QUEUE_MAX) fail(s, '503 too busy');
        else s.queue.push({ born: p.data.born });
      } else if (p.data.kind === 'reply') {
        w.served += 1;
        w.latency += w.t - p.data.born;
      }
    }
    w.servers.forEach((s, i) => {
      if (s.flash > 0) s.flash -= dt;
      if (!s.up) return;
      if (!s.current && s.queue.length) { s.current = s.queue.shift(); s.busy = serviceTime(s); }
      if (s.current) {
        s.busy -= dt;
        if (s.busy <= 0) {
          s.handled += 1;
          w.packets.push(packet(pos(i), CLIENT, 0.6, 'ok', '', { kind: 'reply', born: s.current.born }));
          s.current = null;
        }
      }
    });
  }, running, speed);

  const toggleServer = (i) => {
    const s = w.servers[i];
    if (!s) return;
    s.up = !s.up;
    if (!s.up) { w.errors += s.queue.length + (s.current ? 1 : 0); s.queue = []; s.current = null; s.flash = 1; s.flashText = 'crashed'; }
  };
  useCommand(command, (name) => {
    if (name === 'crash') { const i = Math.min(1, w.servers.length - 1); if (w.servers[i].up) toggleServer(i); }
    if (name === 'recover' || name === 'enter') w.servers.forEach((s) => { s.up = true; });
    if (name === 'reset') { w.served = 0; w.latency = 0; w.errors = 0; w.servers.forEach((s) => { s.handled = 0; }); }
  });

  const totalHandled = w.servers.reduce((a, s) => a + s.handled, 0) || 1;
  const capacity = w.servers.filter((s) => s.up).reduce((a, s) => a + 1 / serviceTime(s), 0);

  const stage = (
    <Stage label={`Load balancer using ${ALGO_NAME[params.algo]} across ${n} servers`}>
      {w.servers.map((s, i) => <Wire key={i} a={LB} b={pos(i)} cls={s.up ? 'on' : 'dead'} />)}
      <Wire a={CLIENT} b={LB} cls="on" />
      <text x="16" y="26" className="sd-note">{ALGO_NAME[params.algo]} · {params.rate} requests/s in · capacity ≈ {capacity.toFixed(1)}/s</text>
      <Node {...CLIENT} w={104} title="Users" sub={`${params.rate} req/s`} />
      <Node {...LB} w={120} title="Load balancer" sub={ALGO_NAME[params.algo]} state="active" />
      {w.servers.map((s, i) => {
        const p = pos(i);
        const h = Math.min(54, 260 / n - 10);
        return (
          <g key={i}>
            {s.queue.map((_, q) => <rect key={q} className="sd-qbox" x={p.x - 82 - q * 13} y={p.y - 6} width="10" height="12" rx="2" />)}
            <Node x={p.x} y={p.y} w={128} h={h} title={`Server ${i + 1}`} onClick={() => { toggleServer(i); set({}); }}
                  sub={!s.up ? 'DOWN · click to restart' : params.slow && s.id === 0 ? `slow (3×) · ${s.handled} done` : `${s.handled} done`}
                  state={!s.up ? 'down' : s.current ? 'active' : ''} />
            {s.current && <rect className="sd-busy" x={p.x - 54} y={p.y + h / 2 - 7} height="3" rx="1.5" width={108 * (1 - Math.max(0, s.busy) / serviceTime(s))} />}
            {s.flash > 0 && <text x={p.x} y={p.y - h / 2 - 6} className="sd-err center">{s.flashText}</text>}
          </g>
        );
      })}
      {w.packets.map((p) => <Packet key={p.id} p={p} r={5} />)}
    </Stage>
  );

  const stats = (
    <div className="stack">
      <Stats items={[
        [w.served, 'Requests served'],
        [w.served ? `${(w.latency / w.served).toFixed(1)} s` : '–', 'Average response time'],
        [w.errors, 'Errors (502 / 503)', w.errors ? 'bad' : ''],
        [`${capacity.toFixed(1)}/s`, 'Total capacity'],
      ]} />
      <div className="panel">
        <h3 className="h3">Share of the work</h3>
        {w.servers.map((s, i) => (
          <div className="bar-row" key={i}>
            <span className="name">Server {i + 1}{!s.up ? ' (down)' : ''}</span>
            <div className="bar"><div style={{ width: `${(s.handled / totalHandled) * 100}%`, background: s.up ? 'var(--primary)' : '#c3cbdd' }} /></div>
            <span className="val">{s.handled}</span>
          </div>
        ))}
      </div>
    </div>
  );

  const controls = (
    <div className="stack">
      <div>
        <span className="label">How to pick a server</span>
        <Segmented block label="Algorithm" value={params.algo} onChange={(v) => set({ algo: v })}
                   options={[{ value: 'rr', label: 'Round robin' }, { value: 'least', label: 'Least busy' }, { value: 'random', label: 'Random' }]} />
      </div>
      <Slider label="Number of servers" value={params.servers} min={1} max={5} onChange={(v) => set({ servers: v })} />
      <Slider label="Incoming traffic" value={params.rate} min={1} max={10} unit=" req/s" onChange={(v) => set({ rate: v })} />
      <Toggle label="Server 1 is slow (3× slower)" checked={params.slow} onChange={(v) => set({ slow: v })} />
      <Toggle label="Health checks (skip dead servers)" checked={params.health} onChange={(v) => set({ health: v })} />
      <p className="muted small">Tip: click a server in the picture to crash it, and again to restart it.</p>
      <button className="btn secondary block" onClick={() => { w.served = 0; w.latency = 0; w.errors = 0; w.servers.forEach((s) => { s.handled = 0; }); set({}); }}>Reset counters</button>
    </div>
  );

  return <SimFrame stage={stage} player={player} stats={stats} controls={controls} />;
}
