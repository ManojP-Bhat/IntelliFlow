import React, { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { useAssistantContext } from '../AssistantContext.jsx';
import Icon from './Icons.jsx';
import MiniMarkdown from './MiniMarkdown.jsx';

const MAX_CHARS = 1000;

function starterChips(ctx) {
  if (ctx?.type === 'review') {
    const main = (ctx.patterns || []).find((p) => p !== 'Array Traversal');
    return [`Why is my time complexity ${ctx.timeComplexity}?`, 'How can I improve this code?', 'What does my score mean?', main ? `Explain ${main} with an example` : 'Which pattern did you detect?'];
  }
  if (ctx?.type === 'concept') {
    return [`Explain ${ctx.concept} simply`, 'Show me a dry run', 'When should I use it?', 'What is the time complexity?'];
  }
  return ['What is Big-O notation?', 'Explain binary search with an example', 'Difference between stack and queue', 'How is my score calculated?'];
}

function contextLabel(ctx) {
  if (ctx?.type === 'review') return `Your ${({ JAVA: 'Java', PYTHON: 'Python', CPP: 'C++' })[ctx.language] || ''} review · score ${ctx.score}`;
  if (ctx?.type === 'concept') return `Lesson: ${ctx.concept}`;
  return null;
}

export default function AssistantWidget() {
  const { ctx } = useAssistantContext();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState([]);       // {role, content, source?, followUps?, concept?, error?}
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [status, setStatus] = useState(null);
  const endRef = useRef(null);
  const inputRef = useRef(null);

  useEffect(() => {
    if (open && !status) api.assistantStatus().then(setStatus).catch(() => setStatus({ aiEnabled: false, mode: 'Knowledge base' }));
    if (open) setTimeout(() => inputRef.current?.focus(), 50);
  }, [open]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => { endRef.current?.scrollIntoView({ behavior: 'smooth' }); }, [messages, loading, open]);

  // on phones the panel covers the whole screen, so stop the page behind it from scrolling
  useEffect(() => {
    if (!open || window.innerWidth > 600) return undefined;
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => { document.body.style.overflow = prev; };
  }, [open]);

  useEffect(() => {
    const onKey = (e) => { if (e.key === 'Escape') setOpen(false); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, []);

  const send = async (text) => {
    const question = (text ?? input).trim();
    if (!question || loading) return;
    const history = messages.filter((m) => !m.error).slice(-6).map((m) => ({ role: m.role, content: m.content }));
    setMessages((m) => [...m, { role: 'user', content: question }]);
    setInput('');
    setLoading(true);
    try {
      const context = ctx ? { ...ctx, code: ctx.code ? ctx.code.slice(0, 4000) : undefined } : undefined;
      const r = await api.ask(question, context, history);
      setMessages((m) => [...m, { role: 'assistant', content: r.answer, source: r.source, followUps: r.followUps, concept: r.relatedConcept }]);
    } catch (e) {
      setMessages((m) => [...m, { role: 'assistant', content: e.message, error: true }]);
    } finally {
      setLoading(false);
    }
  };

  const onKeyDown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(); }
  };

  const label = contextLabel(ctx);
  const lastAssistant = [...messages].reverse().find((m) => m.role === 'assistant' && !m.error);

  return (
    <>
      {!open && (
        <button className="asst-fab" onClick={() => setOpen(true)} aria-label="Open the AI assistant">
          <Icon name="chat" size={20} /> <span>Ask a doubt</span>
        </button>
      )}
      {open && (
        <section className="asst-panel" role="dialog" aria-modal="true" aria-label="IntelliFlow assistant">
          <header className="asst-head">
            <div>
              <b>IntelliFlow Assistant</b>
              <div className="asst-sub">{status ? status.mode : 'Knowledge base'}</div>
            </div>
            <div className="row" style={{ gap: '.3rem' }}>
              <button className="asst-icon" title="Clear chat" aria-label="Clear chat" onClick={() => setMessages([])}><Icon name="trash" size={16} /></button>
              <button className="asst-icon" title="Close" aria-label="Close assistant" onClick={() => setOpen(false)}><Icon name="x" size={16} /></button>
            </div>
          </header>
          {label && <div className="asst-ctx">Asking about: <b>{label}</b></div>}

          <div className="asst-body">
            <div className="asst-msg bot">
              <MiniMarkdown text={'Hi! Ask me any doubt about **data structures, algorithms, complexity** or your review result.'} />
            </div>
            {messages.length === 0 && (
              <div className="asst-chips">
                {starterChips(ctx).map((c) => <button key={c} className="asst-chip" onClick={() => send(c)}>{c}</button>)}
              </div>
            )}
            {messages.map((m, i) => (
              <div key={i} className={'asst-msg ' + (m.role === 'user' ? 'me' : m.error ? 'bot err' : 'bot')}>
                {m.role === 'user' ? m.content : m.error ? <span>{m.content}</span> : <MiniMarkdown text={m.content} />}
                {m.role === 'assistant' && !m.error && (
                  <div className="asst-meta">
                    <span className={'tag' + (m.source === 'AI-generated' ? ' ai' : '')}>{m.source}</span>
                    {m.concept && <button className="asst-link" onClick={() => navigate(`/learning?concept=${encodeURIComponent(m.concept)}`)}>Open lesson: {m.concept} →</button>}
                  </div>
                )}
              </div>
            ))}
            {loading && <div className="asst-msg bot"><span className="asst-dots" aria-label="Thinking"><i /><i /><i /></span></div>}
            {!loading && lastAssistant?.followUps?.length > 0 && messages[messages.length - 1] === lastAssistant && (
              <div className="asst-chips">
                {lastAssistant.followUps.map((c) => <button key={c} className="asst-chip" onClick={() => send(c)}>{c}</button>)}
              </div>
            )}
            <div ref={endRef} />
          </div>

          <footer className="asst-foot">
            <textarea ref={inputRef} value={input} maxLength={MAX_CHARS} rows={2} onChange={(e) => setInput(e.target.value)} onKeyDown={onKeyDown}
                      placeholder="Type your doubt… (Enter to send)" aria-label="Your question" />
            <button className="btn small" onClick={() => send()} disabled={loading || !input.trim()}>Send</button>
          </footer>
          <div className="asst-note">Explanations help you learn – verify important facts with your teacher or textbook.</div>
        </section>
      )}
    </>
  );
}
