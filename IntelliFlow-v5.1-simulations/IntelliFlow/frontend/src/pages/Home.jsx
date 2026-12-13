import React from 'react';
import { Link } from 'react-router-dom';
import HeroDemo from '../components/HeroDemo.jsx';
import Icon from '../components/Icons.jsx';
import { ORDER } from '../concepts.js';
import { usePwaInstall } from '../hooks.js';
import { useProgress } from '../progress.js';

const PATHS = [
  { to: '/review', icon: 'code', tone: 'blue', title: 'Review my code', text: 'Paste a solution and get a score, an estimated Big-O and tips to improve it.' },
  { to: '/learning', icon: 'book', tone: 'green', title: 'Learn a concept', text: `${ORDER.length} short lessons, each in four small steps.` },
  { to: '/learning?tab=visualizer', icon: 'play', tone: 'amber', title: 'Watch an algorithm run', text: 'Step through searching and sorting with your own numbers.' },
];

const HOW = [
  ['Paste your code', 'Pick Java, Python or C++ and paste a solution, or load an example.'],
  ['Read the result', 'See the score, the estimated speed and memory use, and what to fix first.'],
  ['Learn the idea behind it', 'Open the matching lesson to see how the algorithm works.'],
];

export default function Home() {
  const { done } = useProgress();
  const { canInstall, install } = usePwaInstall();
  const finished = done.filter((n) => ORDER.includes(n)).length;

  return (
    <div className="stack-lg">
      <section className="hero">
        <div className="hero-copy">
          <h1>Paste your code. Understand what it does.</h1>
          <p className="lead">IntelliFlow reviews Java, Python and C++ solutions, estimates how fast they run, and explains the algorithm behind them one step at a time.</p>
          <div className="row">
            <Link className="btn lg" to="/review">Review my code</Link>
            <Link className="btn lg secondary" to="/learning">Start learning</Link>
          </div>
          <p className="muted small">No account needed to try it. Sign up only if you want to save your reviews.</p>
        </div>
        <HeroDemo />
      </section>

      {finished > 0 && (
        <Link to="/learning" className="banner-link">
          <Icon name="check" size={20} />
          <span><b>{finished} of {ORDER.length} topics completed.</b> Keep going</span>
          <Icon name="right" size={18} />
        </Link>
      )}

      {canInstall && (
        <div className="banner">
          <Icon name="download" size={20} />
          <span>Install IntelliFlow on your phone for quick access.</span>
          <button className="btn small" onClick={install}>Install</button>
        </div>
      )}

      <section>
        <h2>Where would you like to start?</h2>
        <div className="grid cols-3 mt">
          {PATHS.map((p) => (
            <Link key={p.to} to={p.to} className={'path-tile tone-' + p.tone}>
              <span className="path-icon"><Icon name={p.icon} size={24} /></span>
              <h3>{p.title}</h3>
              <p>{p.text}</p>
            </Link>
          ))}
        </div>
      </section>

      <Link to="/system-design" className="sd-promo">
        <span className="sd-promo-icon"><Icon name="server" size={26} /></span>
        <span className="sd-promo-text">
          <span className="cat-chip">New · animated</span>
          <b>System design, animated</b>
          <span className="muted">Watch requests travel through DNS, load balancers, caches and queues, then change the settings and see what breaks.</span>
        </span>
        <span className="btn">Watch now <Icon name="right" size={16} /></span>
      </Link>

      <section className="how">
        <h2>How it works</h2>
        <ol className="how-list">
          {HOW.map(([title, text], i) => (
            <li key={title}>
              <span className="how-num">{i + 1}</span>
              <div><b>{title}</b><p className="muted">{text}</p></div>
            </li>
          ))}
        </ol>
        <p className="fineprint">IntelliFlow is not a compiler or a professional analysis tool. Results marked “Estimated” or “Detected” are hints to help you learn, so double-check them by hand.</p>
      </section>
    </div>
  );
}
