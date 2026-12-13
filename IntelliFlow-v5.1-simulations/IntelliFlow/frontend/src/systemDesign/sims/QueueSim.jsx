import React, { useRef } from 'react';
import SimFrame from '../SimFrame.jsx';
import { Node, Packet, Slider, Stage, Stats, Wire, advance, packet, useCommand, useLoop } from '../engine.jsx';

// A message queue sits between producers and consumers. Producers never wait; work piles up in the queue
// when messages arrive faster than the consumers can finish them, and drains when they catch up.
const PRODUCER = { x: 70, y: 170 };
const Q_LEFT = 160;
const Q_RIGHT = 440;
const Q_Y = 170;
const SLOT = 20;
const MAX_SHOWN = Math.floor((Q_RIGHT - Q_LEFT) / SLOT);
const CONSUMER_X = 560;
const consumerY = (n, i) => 40 + (i + 0.5) * (260 / n);

export const QUEUE_DEFAULTS = { produce: 2, consumers: 2, work: 1.2 };

export default function QueueSim({ params, set, running, speed, command, player }) {
  const w = useRef({ t: 0, acc: 0, queue: [], packets: [], workers: [], processed: 0, waitSum: 0, spikeUntil: 0, history: [], sampleAcc: 0, seq: 1 }).current;
  while (w.workers.length < params.consumers) w.workers.push({ msg: null, left: 0 });
  if (w.workers.length > params.consumers) {
    w.workers.slice(params.consumers).forEach((wk) => { if (wk.msg) w.queue.unshift(wk.msg); }); // unfinished work goes back
    w.workers.length = params.consumers;
  }
  const n = w.workers.length;
  const spiking = w.spikeUntil > w.t;
  const inRate = params.produce * (spiking ? 3 : 1);
  const capacity = params.consumers / params.work;
  const tailX = () => Math.min(Q_RIGHT - SLOT / 2, Q_LEFT + SLOT / 2 + w.queue.length * SLOT);

  useLoop((dt) => {
    w.t += dt;
    w.acc += dt * inRate;
    while (w.acc >= 1) {
      w.acc -= 1;
      w.packets.push(packet(PRODUCER, { x: tailX(), y: Q_Y }, 0.5, 'req', '', { kind: 'enqueue' }));
    }
    for (const p of advance(w.packets, dt)) {
      if (p.data.kind === 'enqueue') w.queue.push({ id: w.seq++, at: w.t });
      else if (p.data.kind === 'deliver') { const wk = w.workers[p.data.worker]; if (wk) { wk.msg = p.data.msg; wk.left = params.work; } else w.queue.unshift(p.data.msg); }
    }
    w.workers.forEach((wk, i) => {
      if (wk.msg) {
        wk.left -= dt;
        if (wk.left <= 0) { w.processed += 1; wk.msg = null; }
      } else if (!wk.reserved && w.queue.length) {
        const msg = w.queue.shift();
        w.waitSum += w.t - msg.at;
        wk.reserved = true;
        const p = packet({ x: Q_LEFT + SLOT / 2, y: Q_Y }, { x: CONSUMER_X, y: consumerY(n, i) }, 0.4, 'ok', '', { kind: 'deliver', worker: i, msg });
        w.packets.push(p);
      }
      if (wk.msg) wk.reserved = false;
    });
    w.sampleAcc += dt;
    if (w.sampleAcc >= 0.25) { w.sampleAcc = 0; w.history.push(w.queue.length); if (w.history.length > 120) w.history.shift(); }
  }, running, speed);

  useCommand(command, (name) => {
    if (name === 'spike') w.spikeUntil = w.t + 5;
    if (name === 'drain') { w.queue = []; w.history = []; }
  });

  const avgWait = w.processed ? w.waitSum / Math.max(1, w.processed) : 0;
  const keepingUp = inRate <= capacity;
  const maxH = Math.max(10, ...w.history);
  const spark = w.history.map((v, i) => `${(i / 119) * 600},${60 - (v / maxH) * 56}`).join(' ');

  const stage = (
    <Stage label={`Message queue with ${w.queue.length} waiting messages and ${n} consumers`}>
      <Wire a={PRODUCER} b={{ x: Q_LEFT, y: Q_Y }} cls="on" />
      {w.workers.map((_, i) => <Wire key={i} a={{ x: Q_RIGHT, y: Q_Y }} b={{ x: CONSUMER_X, y: consumerY(n, i) }} cls="on" />)}
      <text x="16" y="26" className={keepingUp ? 'sd-note' : 'sd-err'}>
        {inRate} msg/s in · consumers can do {capacity.toFixed(1)}/s · {keepingUp ? 'keeping up' : 'falling behind – the queue grows'}
      </text>
      <Node {...PRODUCER} w={110} title="Producers" sub={spiking ? 'traffic spike ×3!' : `${inRate} msg/s`} state={spiking ? 'down' : ''} />
      <rect className="sd-queue" x={Q_LEFT} y={Q_Y - 22} width={Q_RIGHT - Q_LEFT} height="44" rx="10" />
      <text x={(Q_LEFT + Q_RIGHT) / 2} y={Q_Y - 32} className="sd-t center">Queue · {w.queue.length} waiting</text>
      {w.queue.slice(0, MAX_SHOWN).map((m, i) => <rect key={m.id} className="sd-msg" x={Q_LEFT + 4 + i * SLOT} y={Q_Y - 9} width={SLOT - 6} height="18" rx="4" />)}
      {w.queue.length > MAX_SHOWN && <text x={Q_RIGHT - 4} y={Q_Y + 40} className="sd-err" textAnchor="end">+{w.queue.length - MAX_SHOWN} more</text>}
      <text x={Q_LEFT + 4} y={Q_Y + 40} className="sd-note">next out ←</text>
      {w.workers.map((wk, i) => {
        const y = consumerY(n, i);
        const h = Math.min(50, 240 / n - 8);
        return (
          <g key={i}>
            <Node x={CONSUMER_X} y={y} w={120} h={h} title={`Consumer ${i + 1}`} sub={wk.msg ? 'working…' : 'idle'} state={wk.msg ? 'active' : ''} />
            {wk.msg && <rect className="sd-busy" x={CONSUMER_X - 50} y={y + h / 2 - 7} height="3" rx="1.5" width={100 * (1 - Math.max(0, wk.left) / params.work)} />}
          </g>
        );
      })}
      {w.packets.map((p) => <Packet key={p.id} p={p} r={6} />)}
    </Stage>
  );

  const stats = (
    <div className="stack">
      <Stats items={[
        [w.queue.length, 'Waiting in the queue', w.queue.length > 10 ? 'bad' : ''],
        [w.processed, 'Processed'],
        [w.processed ? `${avgWait.toFixed(1)} s` : '–', 'Average wait'],
        [`${capacity.toFixed(1)}/s`, 'Consumer capacity'],
      ]} />
      <div className="panel">
        <h3 className="h3">Queue length over time</h3>
        <svg className="sd-spark" viewBox="0 0 600 64" preserveAspectRatio="none" role="img" aria-label={`Queue length, now ${w.queue.length}`}>
          <line x1="0" y1="60" x2="600" y2="60" className="sd-wire" />
          {w.history.length > 1 && <polyline points={spark} />}
        </svg>
        <p className="muted small">Peak {Math.max(0, ...w.history)} messages in the last 30 seconds.</p>
      </div>
    </div>
  );

  const controls = (
    <div className="stack">
      <Slider label="Messages produced" value={params.produce} min={0.5} max={6} step={0.5} unit="/s" onChange={(v) => set({ produce: v })} />
      <Slider label="Consumers (workers)" value={params.consumers} min={1} max={5} onChange={(v) => set({ consumers: v })} />
      <Slider label="Work per message" value={params.work} min={0.4} max={3} step={0.2} unit=" s" onChange={(v) => set({ work: v })} />
      <button className="btn block" onClick={() => { w.spikeUntil = w.t + 5; set({}); }} disabled={spiking}>Traffic spike (3× for 5 s)</button>
      <button className="btn secondary block" onClick={() => { w.queue = []; w.history = []; set({}); }}>Empty the queue</button>
    </div>
  );

  return <SimFrame stage={stage} player={player} stats={stats} controls={controls} />;
}
