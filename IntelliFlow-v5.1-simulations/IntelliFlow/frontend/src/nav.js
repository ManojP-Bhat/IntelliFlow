// One list of destinations, used by both the top bar (desktop) and the bottom tab bar (phones).
// `noTab`: shown in the top bar only (the phone tab bar has room for 5; "My reviews" is also in the account menu).
export const NAV_ITEMS = [
  { to: '/', label: 'Home', icon: 'home', active: (p) => p === '/' },
  { to: '/review', label: 'Review code', tab: 'Review', icon: 'code', active: (p) => p === '/review' || p === '/result' },
  { to: '/learning', label: 'Learn', icon: 'book', active: (p) => p.startsWith('/learning') },
  { to: '/system-design', label: 'System design', tab: 'Systems', icon: 'server', active: (p) => p.startsWith('/system-design') },
  { to: '/history', label: 'My reviews', icon: 'history', needsLogin: true, noTab: true, active: (p) => p === '/history' || p.startsWith('/reviews/') },
  { to: '/dashboard', label: 'Dashboard', icon: 'dashboard', needsLogin: true, active: (p) => p === '/dashboard' },
];
