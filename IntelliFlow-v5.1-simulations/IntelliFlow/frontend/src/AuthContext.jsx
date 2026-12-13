import React, { createContext, useContext, useEffect, useState, useCallback } from 'react';
import { api, getStoredUser, storeUser, clearUser } from './api.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(getStoredUser());

  useEffect(() => {
    const onLogout = () => setUser(null);
    window.addEventListener('intelliflow-logout', onLogout);
    return () => window.removeEventListener('intelliflow-logout', onLogout);
  }, []);

  const finish = useCallback((data) => {
    storeUser(data);
    setUser(data);
  }, []);

  const login = async (email, password) => finish(await api.login(email, password));
  const register = async (name, email, password) => finish(await api.register(name, email, password));
  const logout = () => {
    clearUser();
    setUser(null);
  };

  return <AuthContext.Provider value={{ user, login, register, logout }}>{children}</AuthContext.Provider>;
}

export const useAuth = () => useContext(AuthContext);
