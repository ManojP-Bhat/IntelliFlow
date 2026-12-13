import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import App from './App.jsx';
import { AuthProvider } from './AuthContext.jsx';
import { AssistantProvider } from './AssistantContext.jsx';
import './styles.css';

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <AssistantProvider>
          <App />
        </AssistantProvider>
      </AuthProvider>
    </BrowserRouter>
  </React.StrictMode>
);

// Makes the app installable and quick to reopen on phones. Only in the production build.
if ('serviceWorker' in navigator && import.meta.env.PROD) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => { /* the app works fine without it */ });
  });
}
