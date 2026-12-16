import { useCallback, useEffect, useState } from 'react';
import { AuthContext } from '@/context/contexts';
import {
  fetchCurrentUser,
  loginWithCredentials,
  logoutSession,
  refreshCsrfToken,
  setUnauthorizedHandler,
} from '@/api/client';

function clearSessionAlertDismissals() {
  try {
    const toDelete = [];
    for (let i = 0; i < window.sessionStorage.length; i += 1) {
      const key = window.sessionStorage.key(i);
      if (key && key.startsWith('libra_dismissed_alerts_')) {
        toDelete.push(key);
      }
    }
    toDelete.forEach((key) => window.sessionStorage.removeItem(key));
  } catch {
    // Ignore storage access errors cleanly.
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      clearSessionAlertDismissals();
      setUser(null);
    });
    return () => setUnauthorizedHandler(null);
  }, []);

  useEffect(() => {
    const controller = new AbortController();

    async function bootstrapSession() {
      try {
        await refreshCsrfToken(controller.signal);
        const me = await fetchCurrentUser(controller.signal);
        if (!controller.signal.aborted) {
          setUser(me);
        }
      } catch {
        if (!controller.signal.aborted) {
          setUser(null);
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    bootstrapSession();
    return () => controller.abort();
  }, []);

  const login = useCallback(async (email, password) => {
    const me = await loginWithCredentials(email, password);
    setUser(me);
    return me;
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutSession();
    } finally {
      clearSessionAlertDismissals();
      setUser(null);
    }
  }, []);

  const refreshUser = useCallback(async () => {
    const me = await fetchCurrentUser();
    setUser(me);
    return me;
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        isAuthenticated: Boolean(user),
        isStudent: user?.role === 'STUDENT',
        isLibrarian: user?.role === 'LIBRARIAN',
        login,
        logout,
        refreshUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}
