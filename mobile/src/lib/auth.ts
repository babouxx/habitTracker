import { create } from 'zustand';

import { API_URL } from '@/lib/config';
import { tokenStorage } from '@/lib/token-storage';

type AuthStatus = 'loading' | 'signedOut' | 'signedIn';

type AuthState = {
  status: AuthStatus;
  /** En mémoire uniquement, jamais persisté (plan §9). */
  accessToken: string | null;
};

export const useAuthStore = create<AuthState>(() => ({ status: 'loading', accessToken: null }));

export class AuthError extends Error {}

type TokenResponse = { accessToken: string; refreshToken: string };

async function postAuth(path: string, body: object) {
  return fetch(`${API_URL}/api/auth/${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
}

async function openSession(response: Response) {
  const tokens = (await response.json()) as TokenResponse;
  await tokenStorage.set(tokens.refreshToken);
  useAuthStore.setState({ status: 'signedIn', accessToken: tokens.accessToken });
  return tokens.accessToken;
}

export async function login(email: string, password: string) {
  const response = await postAuth('login', { email, password });
  if (!response.ok) {
    throw new AuthError('E-mail ou mot de passe incorrect.');
  }
  await openSession(response);
}

export async function register(email: string, password: string) {
  const response = await postAuth('register', { email, password });
  if (!response.ok) {
    throw new AuthError(response.status === 400
      ? 'Vérifie l’e-mail et le mot de passe (8 caractères minimum).'
      : 'Inscription refusée : ce compte existe déjà, ou les inscriptions sont fermées.');
  }
  await login(email, password);
}

export async function logout() {
  await tokenStorage.clear();
  useAuthStore.setState({ status: 'signedOut', accessToken: null });
}

let refreshInFlight: Promise<string> | null = null;

/**
 * Un seul refresh à la fois : les tokens tournent à chaque appel, et le serveur révoque toute la famille
 * s'il voit passer un token déjà utilisé. Deux requêtes en 401 simultanées ne doivent donc pas refresher chacune.
 */
export function refreshSession() {
  refreshInFlight ??= doRefresh().finally(() => {
    refreshInFlight = null;
  });
  return refreshInFlight;
}

async function doRefresh() {
  const refreshToken = await tokenStorage.get();
  if (!refreshToken) {
    await logout();
    throw new AuthError('Session expirée.');
  }
  const response = await postAuth('refresh', { refreshToken });
  if (response.status >= 400 && response.status < 500) {
    await logout();
    throw new AuthError('Session expirée.');
  }
  if (!response.ok) {
    throw new AuthError('Serveur indisponible.');
  }
  return openSession(response);
}

/** Au démarrage : un serveur injoignable ne doit pas effacer une session encore valable. */
export async function restoreSession() {
  try {
    await refreshSession();
  } catch {
    useAuthStore.setState({ status: 'signedOut', accessToken: null });
  }
}
