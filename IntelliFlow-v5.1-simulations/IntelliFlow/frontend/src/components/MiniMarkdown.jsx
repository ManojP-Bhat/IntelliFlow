import React from 'react';

// A tiny, safe markdown renderer for assistant answers: **bold**, *italic*, `code`,
// "- " lists, "1. " lists and ``` code blocks. It builds React elements (no innerHTML).
function inline(text) {
  return text.split(/(\*\*[^*]+\*\*|`[^`]+`|\*[^*\s][^*]*\*)/).map((p, i) => {
    if (!p) return null;
    if (p.startsWith('**') && p.endsWith('**') && p.length > 4) return <strong key={i}>{p.slice(2, -2)}</strong>;
    if (p.startsWith('`') && p.endsWith('`') && p.length > 2) return <code key={i}>{p.slice(1, -1)}</code>;
    if (p.startsWith('*') && p.endsWith('*') && p.length > 2) return <em key={i}>{p.slice(1, -1)}</em>;
    return <React.Fragment key={i}>{p}</React.Fragment>;
  });
}

export default function MiniMarkdown({ text }) {
  const lines = String(text || '').split('\n');
  const out = [];
  let i = 0;
  while (i < lines.length) {
    const l = lines[i];
    if (l.startsWith('```')) {
      const code = [];
      i++;
      while (i < lines.length && !lines[i].startsWith('```')) { code.push(lines[i]); i++; }
      i++;
      out.push(<pre key={out.length}><code>{code.join('\n')}</code></pre>);
    } else if (/^#{1,4} /.test(l)) {
      out.push(<p key={out.length}><strong>{inline(l.replace(/^#{1,4} /, ''))}</strong></p>);
      i++;
    } else if (/^- /.test(l)) {
      const items = [];
      while (i < lines.length && /^- /.test(lines[i])) { items.push(lines[i].slice(2)); i++; }
      out.push(<ul key={out.length}>{items.map((it, k) => <li key={k}>{inline(it)}</li>)}</ul>);
    } else if (/^\d+\. /.test(l)) {
      const items = [];
      while (i < lines.length && /^\d+\. /.test(lines[i])) { items.push(lines[i].replace(/^\d+\. /, '')); i++; }
      out.push(<ol key={out.length}>{items.map((it, k) => <li key={k}>{inline(it)}</li>)}</ol>);
    } else if (!l.trim()) {
      i++;
    } else {
      const para = [];
      while (i < lines.length && lines[i].trim() && !lines[i].startsWith('```') && !/^#{1,4} /.test(lines[i]) && !/^- /.test(lines[i]) && !/^\d+\. /.test(lines[i])) { para.push(lines[i]); i++; }
      out.push(
        <p key={out.length}>
          {para.map((ln, k) => <React.Fragment key={k}>{k > 0 && <br />}{inline(ln)}</React.Fragment>)}
        </p>
      );
    }
  }
  return <div className="md">{out}</div>;
}
