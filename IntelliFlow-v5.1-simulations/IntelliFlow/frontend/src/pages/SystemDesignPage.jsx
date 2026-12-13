import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import Icon from '../components/Icons.jsx';
import { usePrefersReducedMotion } from '../hooks.js';
import StoryPlayer from '../systemDesign/StoryPlayer.jsx';
import { useSdProgress } from '../systemDesign/progress.js';
import { SD_GROUPS, SD_TOPICS, topicById } from '../systemDesign/topics.js';

// System design: animated simulations. /system-design lists the topics; /system-design/:topic plays one.

function TopicList() {
  const { done } = useSdProgress();
  const finished = SD_TOPICS.filter((t) => done.includes(t.id)).length;
  return (
    <div className="stack-lg">
      <header>
        <h1>System design, animated</h1>
        <p className="lead">Watch how real systems handle millions of users. Each topic plays like a short video, then lets you change the settings and see what happens.</p>
        <div className="progress" role="progressbar" aria-valuemin={0} aria-valuemax={SD_TOPICS.length} aria-valuenow={finished} aria-label="Stories watched">
          <div className="progress-fill" style={{ width: `${(finished / SD_TOPICS.length) * 100}%` }} />
        </div>
        <p className="muted small">{finished} of {SD_TOPICS.length} stories watched on this device</p>
      </header>

      {SD_GROUPS.map((g) => (
        <section key={g} className="group">
          <h2 className="h3">{g}</h2>
          <div className="topic-grid grid">
            {SD_TOPICS.filter((t) => t.group === g).map((t) => (
              <Link key={t.id} to={`/system-design/${t.id}`} className={'topic tone-' + t.tone}>
                <span className="topic-name">
                  {done.includes(t.id) && <span className="topic-done" aria-label="Watched"><Icon name="check" size={13} /></span>}
                  {t.title}
                </span>
                <span className="topic-what">{t.short}. {t.lead}</span>
                <span className="sd-topic-meta">
                  <span className="cat-chip"><Icon name="play" size={10} /> {t.scenes.length} chapters</span>
                  <span className="tag">{t.level}</span>
                  <span className="muted small">≈ {t.minutes} min</span>
                </span>
              </Link>
            ))}
          </div>
        </section>
      ))}

      <p className="fineprint"><Icon name="info" size={16} /> The simulations are simplified models made for learning. Numbers such as times and capacities are illustrative, not measurements of real systems.</p>
    </div>
  );
}

function TopicView({ topic }) {
  const reduced = usePrefersReducedMotion();
  const { markDone } = useSdProgress();
  const [params, setParams] = useState(() => ({ ...topic.defaults, ...topic.scenes[0].params }));
  const [mode, setMode] = useState('watch');
  const [scene, setScene] = useState(0);
  const [playing, setPlaying] = useState(!reduced);
  const [finished, setFinished] = useState(false);
  const [progress, setProgress] = useState(0);
  const [speed, setSpeed] = useState(1);
  const [command, setCommand] = useState(null);
  const clock = useRef({ elapsed: 0, fired: new Set() });

  const enterScene = useCallback((i) => {
    const s = topic.scenes[i];
    setScene(i);
    setParams({ ...topic.defaults, ...s.params });
    clock.current = { elapsed: 0, fired: new Set() };
    setCommand({ name: 'enter', nonce: Math.random() }); // lets a simulation reset things like crashed servers
    setProgress(0);
    setFinished(false);
  }, [topic]);

  // Story clock: advances chapters and fires their actions (only while watching and playing).
  useEffect(() => {
    if (mode !== 'watch' || !playing) return undefined;
    const id = setInterval(() => {
      const c = clock.current;
      const s = topic.scenes[scene];
      c.elapsed += 0.1 * speed;
      (s.commands || []).forEach((cmd, k) => {
        if (!c.fired.has(k) && c.elapsed >= cmd.at) {
          c.fired.add(k);
          setCommand({ name: cmd.name, nonce: Math.random() });
        }
      });
      setProgress(Math.min(1, c.elapsed / s.duration));
      if (c.elapsed >= s.duration) {
        if (scene < topic.scenes.length - 1) enterScene(scene + 1);
        else { setPlaying(false); setFinished(true); setProgress(1); markDone(topic.id); }
      }
    }, 100);
    return () => clearInterval(id);
  }, [mode, playing, scene, speed, topic, enterScene, markDone]);

  // Any change the student makes switches to free play (the story pauses, the simulation keeps running).
  const set = useCallback((patch, fromStory = false) => {
    setParams((p) => ({ ...p, ...patch }));
    if (!fromStory) { setMode('explore'); setPlaying(true); }
  }, []);

  const jump = (i) => {
    if (i < 0 || i >= topic.scenes.length) return;
    setMode('watch');
    enterScene(i);
    setPlaying(true);
  };
  const play = () => {
    if (mode === 'watch' && finished) { enterScene(0); }
    setPlaying(true);
  };
  const backToStory = () => { setMode('watch'); enterScene(scene); setPlaying(true); };

  const idx = SD_TOPICS.indexOf(topic);
  const prevT = SD_TOPICS[idx - 1];
  const nextT = SD_TOPICS[idx + 1];
  const Sim = topic.Sim;

  const player = (
    <StoryPlayer scenes={topic.scenes} index={scene} progress={progress} playing={playing} finished={finished} mode={mode} speed={speed}
                 onPlay={play} onPause={() => setPlaying(false)} onJump={jump} onSpeed={setSpeed} onBackToStory={backToStory} />
  );

  return (
    <div className={'stack-lg tone-' + topic.tone}>
      <header>
        <Link to="/system-design" className="back-link"><Icon name="left" size={16} /> All system design topics</Link>
        <h1>{topic.title}</h1>
        <div className="meta-row">
          <span className="cat-chip">{topic.group}</span>
          <span className="tag">{topic.level}</span>
          <span className="muted small">≈ {topic.minutes} min · {topic.scenes.length} chapters</span>
        </div>
        <p className="lead mt-sm">{topic.lead}</p>
      </header>

      <Sim params={params} set={set} running={playing} speed={speed} command={command} player={player} />

      <div className="grid cols-2">
        <section className="panel">
          <h2 className="h3">Key takeaways</h2>
          <ul className="clean">{topic.takeaways.map((t) => <li key={t}>{t}</li>)}</ul>
        </section>
        <section className="panel stack">
          <div>
            <h2 className="h3">In the real world</h2>
            <ul className="clean">{topic.realWorld.map((t) => <li key={t}>{t}</li>)}</ul>
          </div>
          <div className="callout learn">
            <Icon name="bulb" size={20} />
            <div><b>Interview tip</b><p className="small">{topic.interview}</p></div>
          </div>
        </section>
      </div>

      <nav className="lesson-nav" aria-label="More topics">
        {prevT ? <Link className="btn secondary" to={`/system-design/${prevT.id}`}><Icon name="left" size={16} /> {prevT.title}</Link> : <span />}
        {nextT ? <Link className="btn" to={`/system-design/${nextT.id}`}>{nextT.title} <Icon name="right" size={16} /></Link> : <Link className="btn" to="/system-design">All topics</Link>}
      </nav>
    </div>
  );
}

export default function SystemDesignPage() {
  const { topic } = useParams();
  if (!topic) return <TopicList />;
  const t = topicById(topic);
  if (!t) {
    return <div className="panel center stack"><h1 className="h2">Topic not found</h1><div><Link className="btn" to="/system-design">See all topics</Link></div></div>;
  }
  // key: a new topic starts with a fresh player and simulation
  return <TopicView key={t.id} topic={t} />;
}
