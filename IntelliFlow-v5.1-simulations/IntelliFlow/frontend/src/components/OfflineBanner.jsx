import React from 'react';
import Icon from './Icons.jsx';
import { useOnline } from '../hooks.js';

export default function OfflineBanner() {
  const online = useOnline();
  if (online) return null;
  return (
    <div className="offline-banner" role="status">
      <Icon name="wifi" size={18} />
      <span>You are offline. Reviews, lessons and charts need an internet connection.</span>
    </div>
  );
}
