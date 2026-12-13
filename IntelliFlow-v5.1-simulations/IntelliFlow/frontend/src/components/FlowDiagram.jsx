import React from 'react';

// Input -> Processing -> Intermediate steps -> Output (stacks vertically on phones)
export default function FlowDiagram({ steps }) {
  if (!steps || steps.length === 0) return null;
  return (
    <div className="flow">
      {steps.map((s, i) => (
        <React.Fragment key={s.stage}>
          <div className="step"><b>{s.stage}</b>{s.description}</div>
          {i < steps.length - 1 && <div className="arrow" aria-hidden="true">→</div>}
        </React.Fragment>
      ))}
    </div>
  );
}
