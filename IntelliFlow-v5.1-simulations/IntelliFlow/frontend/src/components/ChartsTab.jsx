import React from 'react';
import Segmented from './Segmented.jsx';
import { ComplexityChart, CompareChart, GrowthChart } from './Charts.jsx';

export default function ChartsTab({ chart, setChart }) {
  return (
    <div className="stack">
      <header>
        <h1>Big-O charts</h1>
        <p className="lead">Big-O describes how the work grows as the input gets bigger. These charts make that visible.</p>
      </header>
      <Segmented block label="Chart type" value={chart} onChange={setChart}
                 options={[{ value: 'growth', label: 'Growth' }, { value: 'size', label: 'At size n' }, { value: 'compare', label: 'Compare' }]} />
      <div className="panel">
        {chart === 'growth' && <GrowthChart />}
        {chart === 'size' && <ComplexityChart />}
        {chart === 'compare' && <CompareChart />}
      </div>
    </div>
  );
}
