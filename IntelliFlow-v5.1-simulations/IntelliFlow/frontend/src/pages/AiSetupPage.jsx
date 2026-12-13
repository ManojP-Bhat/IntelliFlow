import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { useAuth } from '../AuthContext.jsx';

const ENV_GEMINI = 'GEMINI_API_KEY=paste-your-gemini-key-here';
const ENV_CLAUDE = 'ANTHROPIC_API_KEY=sk-ant-paste-your-key-here';

export default function AiSetupPage() {
  const { user } = useAuth();
  const [status, setStatus] = useState(null);      // { enabled, model, provider }
  const [statusError, setStatusError] = useState('');
  const [testing, setTesting] = useState(false);
  const [test, setTest] = useState(null);          // { ok, message }

  const loadStatus = () => {
    setStatusError('');
    api.aiStatus().then(setStatus).catch((e) => setStatusError(e.message));
  };
  useEffect(loadStatus, []);

  const runTest = async () => {
    setTest(null);
    setTesting(true);
    try {
      setTest(await api.aiTest());
    } catch (e) {
      setTest({ ok: false, message: e.message });
    } finally {
      setTesting(false);
    }
  };

  return (
    <div className="stack narrow-wide">
      <div className="panel">
        <h1 className="h2">AI setup <span className="tag ai">Optional</span></h1>
        <p className="callout info">Students do not need this page. It is for whoever runs or hosts IntelliFlow and wants to switch on the AI features.</p>
        <p className="muted">
          IntelliFlow already works without AI (rule-based review). Adding a free Google Gemini key (or a paid Anthropic key) switches on the extra
          <b> AI feedback</b> box on every review and lets the <b>Doubt Assistant</b> answer open-ended questions.
        </p>

        {statusError && <div className="alert error">{statusError}</div>}
        {status && status.enabled && (
          <div className="alert ok">AI is <b>ON</b>. Provider: <b>{status.provider === 'GEMINI' ? 'Google Gemini' : 'Anthropic Claude'}</b>, model: <b>{status.model}</b>. Use the button at the bottom to check that the key really works.</div>
        )}
        {status && !status.enabled && (
          <div className="alert warn">AI is <b>OFF</b> – the backend has no API key yet. Follow the steps below (about 5 minutes).</div>
        )}
      </div>

      <div className="panel">
        <h2 className="h3">Step 1 – Get an API key</h2>
        <h3 className="h4">Option A – Google Gemini (free, no card) <span className="tag">Recommended</span></h3>
        <ol className="steps">
          <li>Open <a href="https://aistudio.google.com/apikey" target="_blank" rel="noreferrer">aistudio.google.com/apikey</a> and sign in with a Google account.</li>
          <li>Click <b>Create API key</b> and copy it.</li>
        </ol>
        <p className="muted small">
          The free tier has daily and per-minute limits (the default model <b>gemini-3.1-flash-lite</b> is enough for a demo).
          Google may use free-tier prompts to improve its products, so do not send private code.
        </p>
        <h3 className="h4">Option B – Anthropic Claude (paid)</h3>
        <ol className="steps">
          <li>Open <a href="https://console.anthropic.com" target="_blank" rel="noreferrer">console.anthropic.com</a> and create an account. This is the <b>developer Console</b>, separate from the Claude.ai chat app – a Claude chat subscription does not include API access.</li>
          <li>Go to <b>Billing</b>. New accounts may get a small one-time trial credit; if you don't see any, add a small amount (a few dollars is enough).</li>
          <li>Go to <b>Settings → API keys → Create key</b>, give it a name (for example <i>intelliflow</i>) and <b>copy the key now</b> – it is shown only once. It starts with <code>sk-ant-</code>.</li>
        </ol>
        <p className="muted small">
          Cost: the default model (<b>claude-haiku-5-5</b>) is Anthropic's cheapest. One review sends a few thousand characters,
          so it costs a fraction of a cent. In the Console you can also set a monthly spending limit.
        </p>
      </div>

      <div className="panel">
        <h2 className="h3">Step 2 – Give the key to the backend</h2>
        <p>In the <b>backend</b> folder (next to <code>pom.xml</code>) create a file named exactly <code>.env</code> with <b>one</b> of these lines:</p>
        <pre className="code-view" style={{ maxHeight: 'none' }}><code>{ENV_GEMINI}</code></pre>
        <pre className="code-view" style={{ maxHeight: 'none' }}><code>{ENV_CLAUDE}</code></pre>
        <p className="muted small">If both are present, Gemini is used.</p>
        <ul className="clean small muted">
          <li>No quotes and no spaces around <code>=</code>. Windows: make sure it is not saved as <code>.env.txt</code>.</li>
          <li>There is a ready-made <code>backend/.env.example</code> you can copy and rename.</li>
          <li>The file is listed in <code>.gitignore</code>, so the key is not uploaded to GitHub. Never paste the key into the frontend code.</li>
          <li>Alternative: in IntelliJ → Run → Edit Configurations → Environment variables → <code>GEMINI_API_KEY=...</code> (or <code>ANTHROPIC_API_KEY=...</code>)</li>
        </ul>
      </div>

      <div className="panel">
        <h2 className="h3">Step 3 – Restart the backend and test</h2>
        <p>Stop the backend (red ■ in IntelliJ) and run it again – keys are read only at start-up. Then:</p>
        <div className="row">
          <button className="btn secondary" onClick={loadStatus}>Refresh status</button>
          <button className="btn" onClick={runTest} disabled={testing || !user || (status && !status.enabled)}>
            {testing ? 'Testing…' : 'Test connection'}
          </button>
        </div>
        {!user && <p className="muted small mt"><Link to="/login">Log in</Link> to use the test button.</p>}
        {user && status && !status.enabled && <p className="muted small mt">The test button is enabled once the backend has a key.</p>}
        {test && <div className={'alert mt ' + (test.ok ? 'ok' : 'error')}>{test.message}</div>}
        <p className="muted small mt">
          Common results: <b>key was rejected</b> → the key was copied incompletely or has spaces/quotes ·
          <b> free-tier limit reached</b> → wait a minute · <b>no credit left</b> (Claude) → add credit under Billing · <b>model not found</b> → check <code>GEMINI_MODEL</code> / <code>INTELLIFLOW_AI_MODEL</code>.
          The exact reason is also printed in the backend console (look for <code>AI call failed</code>).
        </p>
      </div>
    </div>
  );
}
