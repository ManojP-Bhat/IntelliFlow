import React, { useRef } from 'react';
import Segmented from '../../components/Segmented.jsx';
import SimFrame from '../SimFrame.jsx';
import { Node, Packet, Slider, Stage, Stats, Toggle, Wire, packet, useCommand, useLoop } from '../engine.jsx';

// "What happens when you open a website": DNS lookup -> connection set-up (TCP + TLS, or QUIC) -> HTTP request.
// Every arrow is a message crossing the network, so a longer distance (round-trip time) slows every step.
const POS = { browser: { x: 95, y: 255 }, resolver: { x: 320, y: 78 }, server: { x: 545, y: 255 } };
const SLOW = 8; // slow motion: 1 ms of network time is shown as 8 ms on screen
const PHASE_LABEL = { dns: 'DNS lookup', tcp: 'TCP handshake', tls: 'TLS encryption', quic: 'QUIC handshake', http: 'Request + response' };

function plan(p, connOpen) {
  const half = p.rtt / 2;
  const phases = [];
  if (p.dns === 'lookup') {
    const ask = Math.round(p.rtt * 0.8) + 20;
    phases.push({ key: 'dns', legs: [
      { from: 'browser', to: 'resolver', label: 'Where is example.com?', ms: 15, waitMs: ask, waitLabel: 'asking root, .com and the site’s name server…' },
      { from: 'resolver', to: 'browser', label: '93.184.216.34', ms: 15 },
    ] });
  }
  if (!connOpen) {
    if (p.protocol === 'h3') {
      phases.push({ key: 'quic', legs: [
        { from: 'browser', to: 'server', label: 'QUIC Initial + TLS hello', ms: half },
        { from: 'server', to: 'browser', label: 'Handshake done', ms: half },
      ] });
    } else {
      phases.push({ key: 'tcp', legs: [
        { from: 'browser', to: 'server', label: 'SYN', ms: half },
        { from: 'server', to: 'browser', label: 'SYN-ACK', ms: half },
      ] });
      phases.push({ key: 'tls', legs: p.protocol === 'h1' ? [
        { from: 'browser', to: 'server', label: 'ClientHello', ms: half },
        { from: 'server', to: 'browser', label: 'ServerHello + certificate', ms: half },
        { from: 'browser', to: 'server', label: 'Key exchange', ms: half },
        { from: 'server', to: 'browser', label: 'Finished', ms: half },
      ] : [
        { from: 'browser', to: 'server', label: 'ClientHello + key share', ms: half },
        { from: 'server', to: 'browser', label: 'ServerHello + certificate', ms: half },
      ] });
    }
  }
  phases.push({ key: 'http', legs: [
    { from: 'browser', to: 'server', label: 'GET /', ms: half, waitMs: p.server, waitLabel: 'building the page…' },
    { from: 'server', to: 'browser', label: '200 OK + HTML', ms: half },
  ] });
  phases.forEach((ph) => { ph.ms = ph.legs.reduce((s, l) => s + l.ms + (l.waitMs || 0), 0); });
  return phases;
}

export const NETWORKING_DEFAULTS = { rtt: 80, dns: 'lookup', protocol: 'h2', keepAlive: false, server: 50 };

export default function NetworkingSim({ params, set, running, speed, command, player }) {
  const w = useRef({ phases: [], pi: 0, li: 0, packet: null, wait: 0, waitNode: null, waitLabel: '', clockMs: 0, busy: false, result: null, conn: false, lastProto: params.protocol, lastKeep: params.keepAlive }).current;

  // Changing the protocol or turning keep-alive off closes the open connection.
  if (w.lastProto !== params.protocol || (w.lastKeep && !params.keepAlive)) w.conn = false;
  w.lastProto = params.protocol;
  w.lastKeep = params.keepAlive;

  const leg = () => w.phases[w.pi]?.legs[w.li];
  const launch = () => {
    const l = leg();
    w.packet = packet(POS[l.from], POS[l.to], (l.ms * SLOW) / 1000, w.phases[w.pi].key, l.label);
  };
  const start = () => {
    w.phases = plan(params, w.conn);
    w.pi = 0; w.li = 0; w.wait = 0; w.waitNode = null; w.clockMs = 0; w.busy = true; w.result = null;
    launch();
  };
  const next = () => {
    w.li += 1;
    if (w.li >= w.phases[w.pi].legs.length) { w.pi += 1; w.li = 0; }
    if (w.pi >= w.phases.length) {
      const total = w.phases.reduce((s, ph) => s + ph.ms, 0);
      w.busy = false;
      w.clockMs = total;
      w.result = {
        total,
        trips: w.phases.reduce((s, ph) => s + ph.legs.length / 2, 0),
        dns: w.phases.find((ph) => ph.key === 'dns')?.ms || 0,
        setup: w.phases.filter((ph) => ph.key === 'tcp' || ph.key === 'tls' || ph.key === 'quic').reduce((s, ph) => s + ph.ms, 0),
        phases: w.phases.map((ph) => ({ key: ph.key, ms: ph.ms })),
      };
      w.conn = params.keepAlive;
      return;
    }
    launch();
  };

  useLoop((dt) => {
    if (w.packet) {
      w.packet.t += dt / w.packet.dur;
      w.clockMs += (dt * 1000) / SLOW;
      if (w.packet.t >= 1) {
        w.packet = null;
        const l = leg();
        if (l.waitMs) { w.wait = (l.waitMs * SLOW) / 1000; w.waitNode = l.to; w.waitLabel = l.waitLabel; } else next();
      }
    } else if (w.wait > 0) {
      w.wait -= dt;
      w.clockMs += (dt * 1000) / SLOW;
      if (w.wait <= 0) { w.wait = 0; w.waitNode = null; next(); }
    }
  }, running, speed);

  useCommand(command, (name) => {
    if (name === 'send') start();
    if (name === 'close' || name === 'enter') { w.conn = false; }
  });

  const phase = w.busy ? w.phases[w.pi]?.key : null;
  const r = w.result;
  const total = r ? r.total : w.phases.reduce((s, ph) => s + ph.ms, 0) || 1;

  const stage = (
    <Stage label="Browser, DNS resolver and web server exchanging messages">
      <Wire a={POS.browser} b={POS.resolver} cls={phase === 'dns' ? 'on' : ''} />
      <Wire a={POS.browser} b={POS.server} cls={w.conn ? 'open' : phase && phase !== 'dns' ? 'on' : ''} />
      <text x="16" y="26" className="sd-clock">{Math.round(w.clockMs)} ms</text>
      <text x="16" y="44" className="sd-note">network clock · slow motion ×{SLOW}</text>
      {w.conn && !w.busy && <text x={(POS.browser.x + POS.server.x) / 2} y={POS.browser.y + 24} className="sd-note center">connection kept open (keep-alive)</text>}
      {phase && <text x="624" y="26" className={'sd-phase ' + phase} textAnchor="end">{PHASE_LABEL[phase]}</text>}
      <Node {...POS.browser} title="Browser" sub="your laptop" state={w.busy ? 'active' : ''} />
      <Node {...POS.resolver} title="DNS resolver" sub="your ISP" state={phase === 'dns' ? 'active' : ''} />
      <Node {...POS.server} title="Web server" sub="example.com" state={phase && phase !== 'dns' ? 'active' : ''} />
      {w.waitNode && (
        <g className="sd-wait">
          <circle cx={POS[w.waitNode].x} cy={POS[w.waitNode].y} r={46} />
          <text x={POS[w.waitNode].x} y={POS[w.waitNode].y + (w.waitNode === 'resolver' ? 54 : -42)}>{w.waitLabel}</text>
        </g>
      )}
      {w.packet && <Packet p={w.packet} />}
      {!w.busy && !r && <text x="320" y="330" className="sd-note center">Press “Send request” to open the page</text>}
    </Stage>
  );

  const stats = (
    <div className="stack">
      <Stats items={[
        [r ? `${Math.round(r.total)} ms` : '–', 'Time to first byte'],
        [r ? r.trips : '–', 'Round trips'],
        [r ? `${Math.round(r.dns)} ms` : '–', 'DNS lookup'],
        [r ? `${Math.round(r.setup)} ms` : '–', 'Connection set-up'],
      ]} />
      {r && (
        <div className="panel">
          <h3 className="h3">Where the time goes</h3>
          <div className="sd-timeline" role="img" aria-label={r.phases.map((ph) => `${PHASE_LABEL[ph.key]} ${Math.round(ph.ms)} ms`).join(', ')}>
            {r.phases.map((ph) => <span key={ph.key} className={'sd-seg ' + ph.key} style={{ flexGrow: ph.ms }} />)}
          </div>
          <ul className="sd-legend">
            {r.phases.map((ph) => <li key={ph.key}><i className={'sd-seg ' + ph.key} />{PHASE_LABEL[ph.key]}: <b>{Math.round(ph.ms)} ms</b> <span className="muted">({Math.round((ph.ms / total) * 100)}%)</span></li>)}
          </ul>
        </div>
      )}
    </div>
  );

  const controls = (
    <div className="stack">
      <Slider label="Distance to the server (round trip)" value={params.rtt} min={10} max={300} step={10} unit=" ms" onChange={(v) => set({ rtt: v })}
              hint={params.rtt <= 30 ? 'Same city' : params.rtt <= 120 ? 'Another country' : 'Another continent'} />
      <div>
        <span className="label">Where is the address found?</span>
        <Segmented block label="DNS" value={params.dns} onChange={(v) => set({ dns: v })}
                   options={[{ value: 'cached', label: 'Browser cache' }, { value: 'lookup', label: 'Full lookup' }]} />
      </div>
      <div>
        <span className="label">Protocol</span>
        <Segmented block label="Protocol" value={params.protocol} onChange={(v) => set({ protocol: v })}
                   options={[{ value: 'h1', label: 'HTTP/1.1 + TLS 1.2' }, { value: 'h2', label: 'HTTP/2 + TLS 1.3' }, { value: 'h3', label: 'HTTP/3 (QUIC)' }]} />
      </div>
      <Toggle label="Keep the connection open (keep-alive)" checked={params.keepAlive} onChange={(v) => set({ keepAlive: v })} />
      <Slider label="Server work time" value={params.server} min={0} max={300} step={10} unit=" ms" onChange={(v) => set({ server: v })} />
      <button className="btn block" onClick={() => { set({}); start(); }} disabled={w.busy}>{w.busy ? 'Request on its way…' : r ? 'Send again' : 'Send request'}</button>
      {w.conn && <button className="link-btn" onClick={() => { w.conn = false; set({}); }}>Close the connection</button>}
    </div>
  );

  return <SimFrame stage={stage} player={player} stats={stats} controls={controls} />;
}
