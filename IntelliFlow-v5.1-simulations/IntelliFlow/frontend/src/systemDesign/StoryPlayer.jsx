import React from 'react';
import Icon from '../components/Icons.jsx';

const SPEEDS = [0.5, 1, 2];

/** Play / pause / replay glyphs drawn solid, so the two pause bars stay clearly separate. */
function PlayIcon({ state, size = 20 }) {
  if (state === 'pause') return <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true"><rect x="6" y="4.5" width="4" height="15" rx="1.2" fill="currentColor" /><rect x="14" y="4.5" width="4" height="15" rx="1.2" fill="currentColor" /></svg>;
  if (state === 'replay') return <Icon name="repeat" size={size} />;
  return <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true"><path d="M8 5.2v13.6a1 1 0 0 0 1.5.86l11-6.8a1 1 0 0 0 0-1.72l-11-6.8A1 1 0 0 0 8 5.2z" fill="currentColor" /></svg>;
}

/**
 * Video-style controls under the simulation: caption, chapter bar (click to jump), play / pause, previous / next, speed.
 * In "explore" mode it shrinks to a single line that leads back to the story.
 */
export default function StoryPlayer({ scenes, index, progress, playing, finished, mode, speed, onPlay, onPause, onJump, onSpeed, onBackToStory }) {
  const scene = scenes[index];
  const speedButtons = (
    <div className="sd-speed" role="group" aria-label="Playback speed">
      {SPEEDS.map((s) => (
        <button key={s} type="button" className={speed === s ? 'on' : ''} aria-pressed={speed === s} onClick={() => onSpeed(s)}>{s}×</button>
      ))}
    </div>
  );

  if (mode === 'explore') {
    return (
      <div className="sd-player explore">
        <button type="button" className="sd-play" onClick={playing ? onPause : onPlay} aria-label={playing ? 'Pause the simulation' : 'Resume the simulation'}>
          <PlayIcon state={playing ? 'pause' : 'play'} size={18} />
        </button>
        <span className="grow small"><b>Free play.</b> <span className="muted">Change the settings on the right and watch what happens.</span></span>
        {speedButtons}
        <button type="button" className="btn small secondary" onClick={onBackToStory}><Icon name="repeat" size={16} /> Back to the story</button>
      </div>
    );
  }

  return (
    <div className="sd-player">
      <div className="sd-caption" aria-live="polite">
        <span className="sd-chapter-no">Chapter {index + 1} of {scenes.length}</span>
        <b>{scene.title}</b>
        <p>{scene.text}</p>
      </div>
      <div className="sd-chapters" role="tablist" aria-label="Chapters">
        {scenes.map((s, i) => (
          <button key={s.title} type="button" role="tab" aria-selected={i === index} title={`${i + 1}. ${s.title}`} onClick={() => onJump(i)}
                  className={'sd-chap' + (i < index ? ' past' : '') + (i === index ? ' now' : '')}>
            <span style={{ width: `${i < index ? 100 : i === index ? Math.round(progress * 100) : 0}%` }} />
          </button>
        ))}
      </div>
      <div className="sd-controls-row">
        <button type="button" className="sd-ctl" onClick={() => onJump(index - 1)} disabled={index === 0} aria-label="Previous chapter"><Icon name="left" size={18} /></button>
        <button type="button" className="sd-play" onClick={playing ? onPause : onPlay} aria-label={playing ? 'Pause' : finished ? 'Replay' : 'Play'}>
          <PlayIcon state={playing ? 'pause' : finished ? 'replay' : 'play'} size={20} />
        </button>
        <button type="button" className="sd-ctl" onClick={() => onJump(index + 1)} disabled={index === scenes.length - 1} aria-label="Next chapter"><Icon name="right" size={18} /></button>
        <span className="grow muted small sd-hide-xs">{finished ? 'Story finished. Replay it, or try the settings yourself.' : playing ? 'Playing…' : 'Paused'}</span>
        {speedButtons}
      </div>
    </div>
  );
}
