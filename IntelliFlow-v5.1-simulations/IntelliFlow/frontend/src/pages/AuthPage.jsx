import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../AuthContext.jsx';

export default function AuthPage({ mode }) {
  const isRegister = mode === 'register';
  const { login, register } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [show, setShow] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      if (isRegister) await register(name, email, password);
      else await login(email, password);
      navigate(location.state?.from || '/dashboard', { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="panel auth">
      <h1 className="h2">{isRegister ? 'Create your account' : 'Welcome back'}</h1>
      <p className="muted">{isRegister ? 'Save your reviews, track your progress and earn badges.' : 'Log in to see your saved reviews and progress.'}</p>
      {location.state?.from && !isRegister && <div className="callout info">Please log in to open that page.</div>}
      {error && <div className="alert error" role="alert">{error}</div>}
      <form onSubmit={submit} className="stack">
        {isRegister && (
          <div><label className="label" htmlFor="auth-name">Name</label>
            <input id="auth-name" value={name} onChange={(e) => setName(e.target.value)} required autoComplete="name" /></div>
        )}
        <div><label className="label" htmlFor="auth-email">Email</label>
          <input id="auth-email" type="email" inputMode="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="email" autoCapitalize="off" /></div>
        <div>
          <label className="label" htmlFor="auth-pass">Password {isRegister && <span className="muted">(at least 6 characters)</span>}</label>
          <div className="input-wrap">
            <input id="auth-pass" type={show ? 'text' : 'password'} value={password} onChange={(e) => setPassword(e.target.value)} required
                   minLength={isRegister ? 6 : 1} autoComplete={isRegister ? 'new-password' : 'current-password'} />
            <button type="button" className="link-btn" onClick={() => setShow(!show)} aria-pressed={show}>{show ? 'Hide' : 'Show'}</button>
          </div>
        </div>
        <button className="btn lg block" disabled={loading}>{loading ? 'Please wait…' : isRegister ? 'Create account' : 'Log in'}</button>
      </form>
      <p className="center small mt">
        {isRegister ? <>Already have an account? <Link to="/login">Log in</Link></> : <>New here? <Link to="/register">Create an account</Link></>}
      </p>
    </div>
  );
}
