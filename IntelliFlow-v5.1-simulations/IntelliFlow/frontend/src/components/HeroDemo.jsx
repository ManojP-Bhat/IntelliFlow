import React, { useEffect, useMemo, useState } from 'react';
import ArrayCells from './ArrayCells.jsx';
import { binarySearchSteps } from '../algorithms.js';
import { usePrefersReducedMotion } from '../hooks.js';

/** A small self-playing binary search on the Home page: shows what the app teaches in 10 seconds. */
export default function HeroDemo() {
  const steps = useMemo(() => binarySearchSteps([2, 5, 8, 12, 16, 23, 38], 23), []);
  const reduced = usePrefersReducedMotion();
  const [i, setI] = useState(0);

  useEffect(() => {
    if (reduced) return undefined;
    const last = i >= steps.length - 1;
    const id = setTimeout(() => setI(last ? 0 : i + 1), last ? 3200 : 2600);
    return () => clearTimeout(id);
  }, [i, reduced, steps.length]);

  const step = steps[i];
  return (
    <div className="demo" aria-label="Animated example of binary search">
      <div className="demo-head">
        <b>Binary search, step by step</b>
        <span className="muted small">Find 23</span>
      </div>
      <ArrayCells step={step} algo="Binary Search" />
      <p className="demo-text">{step.text}</p>
      <div className="demo-foot">
        <span className="muted small">Step {i + 1} of {steps.length}</span>
        <button className="btn small ghost" onClick={() => setI((i + 1) % steps.length)}>Next step</button>
      </div>
    </div>
  );
}
