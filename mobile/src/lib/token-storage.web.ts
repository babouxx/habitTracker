const KEY = 'refresh-token';

/**
 * expo-secure-store n'existe pas sur le web : compromis assumé par le plan §9. Le refresh token reste lisible
 * par du JavaScript injecté, ce qui se limite tant que l'application est servie sur un réseau privé.
 */
export const tokenStorage = {
  get: async () => localStorage.getItem(KEY),
  set: async (token: string) => localStorage.setItem(KEY, token),
  clear: async () => localStorage.removeItem(KEY),
};
