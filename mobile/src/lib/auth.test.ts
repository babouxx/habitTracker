import { refreshSession, useAuthStore } from '@/lib/auth';
import { tokenStorage } from '@/lib/token-storage';

jest.mock('@/lib/token-storage', () => ({
  tokenStorage: { get: jest.fn(), set: jest.fn(), clear: jest.fn() },
}));

const storage = jest.mocked(tokenStorage);

function respondWith(status: number, body: object = {}) {
  globalThis.fetch = jest.fn().mockResolvedValue({ ok: status < 400, status, json: async () => body });
}

describe('refreshSession', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    storage.get.mockResolvedValue('ancien-token');
    useAuthStore.setState({ status: 'signedIn', accessToken: 'expiré' });
  });

  it('ne fait qu’un refresh pour deux requêtes simultanées', async () => {
    respondWith(200, { accessToken: 'nouveau', refreshToken: 'suivant' });

    const tokens = await Promise.all([refreshSession(), refreshSession()]);

    expect(tokens).toEqual(['nouveau', 'nouveau']);
    expect(globalThis.fetch).toHaveBeenCalledTimes(1);
    expect(storage.set).toHaveBeenCalledWith('suivant');
  });

  it('ferme la session si le serveur refuse le token', async () => {
    respondWith(401);

    await expect(refreshSession()).rejects.toThrow('Session expirée.');

    expect(useAuthStore.getState().status).toBe('signedOut');
    expect(storage.clear).toHaveBeenCalled();
  });

  it('garde le token si le serveur est indisponible', async () => {
    respondWith(503);

    await expect(refreshSession()).rejects.toThrow('Serveur indisponible.');

    expect(storage.clear).not.toHaveBeenCalled();
  });
});
