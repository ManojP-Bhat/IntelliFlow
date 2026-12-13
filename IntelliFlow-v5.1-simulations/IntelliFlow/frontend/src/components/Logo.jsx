import React from 'react';

// A tiny binary tree: a code structure (DSA) that also reads as a "flow".
export function LogoMark({ size = 30 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 32 32" aria-hidden="true" focusable="false">
      <rect width="32" height="32" rx="8" fill="#4338ca" />
      <path d="M16 9.5 9.5 22M16 9.5 22.5 22" stroke="#fff" strokeWidth="2.2" strokeLinecap="round" />
      <circle cx="16" cy="9.5" r="3.2" fill="#fff" />
      <circle cx="9.5" cy="22" r="3.2" fill="#c7cbff" />
      <circle cx="22.5" cy="22" r="3.2" fill="#c7cbff" />
    </svg>
  );
}

export default function Logo() {
  return (
    <span className="logo">
      <LogoMark />
      <span className="logo-text">IntelliFlow</span>
    </span>
  );
}
