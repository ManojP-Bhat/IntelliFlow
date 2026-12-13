import React, { Suspense, lazy, useEffect } from 'react';
import { Routes, Route, Navigate, Link, useLocation } from 'react-router-dom';
import Navbar from './components/Navbar.jsx';
import TabBar from './components/TabBar.jsx';
import OfflineBanner from './components/OfflineBanner.jsx';
import AssistantWidget from './components/AssistantWidget.jsx';
import { useAuth } from './AuthContext.jsx';
import Home from './pages/Home.jsx';
import CodeReview from './pages/CodeReview.jsx';
import ResultPage from './pages/ResultPage.jsx';
import LearningPage from './pages/LearningPage.jsx';
import HistoryPage from './pages/HistoryPage.jsx';
import AuthPage from './pages/AuthPage.jsx';
import AiSetupPage from './pages/AiSetupPage.jsx';

// Dashboard uses the charts library, so it loads on demand.
const DashboardPage = lazy(() => import('./pages/DashboardPage.jsx'));
// System design simulations load on demand too.
const SystemDesignPage = lazy(() => import('./pages/SystemDesignPage.jsx'));

const TITLES = {
  '/': 'Learn code & algorithms', '/review': 'Review your code', '/result': 'Your review', '/learning': 'Learn',
  '/system-design': 'System design', '/history': 'My reviews', '/dashboard': 'Dashboard', '/ai-setup': 'AI setup', '/login': 'Log in', '/register': 'Sign up',
};

function Protected({ children }) {
  const { user } = useAuth();
  const location = useLocation();
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return children;
}

/** On every page change: scroll to the top, update the tab title and move focus to the content (helps screen readers). */
function PageChange() {
  const { pathname } = useLocation();
  useEffect(() => {
    window.scrollTo(0, 0);
    const t = pathname.startsWith('/reviews/') ? 'Your review' : pathname.startsWith('/system-design/') ? 'System design' : TITLES[pathname];
    document.title = (t ? t + ' – ' : '') + 'IntelliFlow';
    document.getElementById('main')?.focus({ preventScroll: true });
  }, [pathname]);
  return null;
}

export default function App() {
  return (
    <>
      <a className="skip-link" href="#main">Skip to content</a>
      <Navbar />
      <OfflineBanner />
      <PageChange />
      <main id="main" className="container" tabIndex={-1}>
        <Suspense fallback={<p className="muted">Loading…</p>}>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/review" element={<CodeReview />} />
          <Route path="/result" element={<ResultPage />} />
          <Route path="/reviews/:id" element={<Protected><ResultPage /></Protected>} />
          <Route path="/learning" element={<LearningPage />} />
          <Route path="/system-design" element={<SystemDesignPage />} />
          <Route path="/system-design/:topic" element={<SystemDesignPage />} />
          <Route path="/history" element={<Protected><HistoryPage /></Protected>} />
          <Route path="/dashboard" element={<Protected><DashboardPage /></Protected>} />
          <Route path="/ai-setup" element={<AiSetupPage />} />
          <Route path="/login" element={<AuthPage mode="login" />} />
          <Route path="/register" element={<AuthPage mode="register" />} />
          <Route path="*" element={<div className="panel center"><h1 className="h2">Page not found</h1><p className="muted">That page does not exist.</p><Link className="btn" to="/">Go home</Link></div>} />
        </Routes>
        </Suspense>
      </main>
      <footer className="footer">
        <p>IntelliFlow v5.1. Built for learning. Complexity, patterns and scores are estimates, so use them as hints and check by hand.</p>
        <p><Link to="/ai-setup">AI setup (optional)</Link></p>
      </footer>
      <TabBar />
      <AssistantWidget />
    </>
  );
}
