import React from 'react';

/** Draws one frame of a visualizer step: the boxes, their indexes and pointers. */
export default function ArrayCells({ step, algo }) {
  if (!step) return null;
  const cellClass = (i) => {
    const c = ['cell'];
    if (algo === 'Binary Search') {
      if (i < step.lo || i > step.hi) c.push('out');
      if (i === step.mid) c.push('active');
      if (i === step.found) c.push('found');
    } else if (algo === 'Linear Search') {
      if (i === step.cur) c.push('active');
      if (i === step.found) c.push('found');
    } else {
      if (step.cmp && step.cmp.includes(i)) c.push('active');
      if (step.swap && step.swap.includes(i)) c.push('swap');
      if (step.sortedFrom !== undefined && i >= step.sortedFrom) c.push('done');
    }
    return c.join(' ');
  };
  const pointer = (i) => {
    if (algo !== 'Binary Search') return null;
    const p = [];
    if (i === step.lo) p.push('low');
    if (i === step.mid) p.push('mid');
    if (i === step.hi) p.push('high');
    return p.length ? p.join('/') : null;
  };
  return (
    <div className="cells" role="img" aria-label={`Array: ${step.arr.join(', ')}`}>
      {step.arr.map((v, i) => (
        <div key={i} className={cellClass(i)}>
          {pointer(i) && <span className="ptr">{pointer(i)}</span>}
          {v}
          <span className="idx">{i}</span>
        </div>
      ))}
    </div>
  );
}
