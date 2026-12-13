import React from 'react';

/** Common layout of every simulation: the animated stage (+ the story player) on the left, controls on the right. */
export default function SimFrame({ stage, player, stats, controls, below }) {
  return (
    <div className="sd-sim">
      <div className="sd-main">
        <div className="panel sd-stage-panel">
          {stage}
          {player}
        </div>
        {stats}
        {below}
      </div>
      <aside className="panel sd-side" aria-label="Simulation settings">
        <h2 className="h3">Try it yourself</h2>
        {controls}
      </aside>
    </div>
  );
}
