# mobile/

Client unique Expo (iOS, Android, web). Détails d'architecture : section 9 du plan.

```bash
npm install
cp .env.example .env     # EXPO_PUBLIC_API_URL
npx expo start --web     # navigateur, port 8081 (seule origine autorisée par CORS par défaut)
npx tsc --noEmit         # types
npx expo lint            # lint
```

Le backend doit tourner sur `EXPO_PUBLIC_API_URL`. Sur un téléphone, `localhost` désigne le téléphone : mettre l'adresse du serveur.

- `src/app/` : routes Expo Router. `(app)/(tabs)` porte l'`AdaptiveShell` : onglets en bas, barre latérale à partir de 1024 px.
- `src/lib/auth.ts` : access token en mémoire, refresh token dans `expo-secure-store` (`localStorage` sur le web), refresh unique en cours.
- `src/lib/apollo.ts` : `authLink` et `errorLink` écrits à la main, rejeu après un 401.
- `src/hooks/use-check-actions.ts` : coches optimistes de « Ma journée ».
