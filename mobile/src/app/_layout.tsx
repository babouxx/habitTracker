import { ApolloProvider } from '@apollo/client/react';
import { DarkTheme, DefaultTheme, Stack, ThemeProvider } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { useEffect } from 'react';
import { useColorScheme } from 'react-native';

import { apolloClient } from '@/lib/apollo';
import { restoreSession, useAuthStore } from '@/lib/auth';

SplashScreen.preventAutoHideAsync();

export default function RootLayout() {
  const colorScheme = useColorScheme();
  const status = useAuthStore((state) => state.status);

  useEffect(() => {
    restoreSession();
  }, []);

  useEffect(() => {
    if (status !== 'loading') {
      SplashScreen.hideAsync();
    }
    if (status === 'signedOut') {
      apolloClient.clearStore(); // le compte suivant ne doit rien voir du précédent
    }
  }, [status]);

  if (status === 'loading') {
    return null;
  }

  const signedIn = status === 'signedIn';
  return (
    <ApolloProvider client={apolloClient}>
      <ThemeProvider value={colorScheme === 'dark' ? DarkTheme : DefaultTheme}>
        <Stack screenOptions={{ headerShown: false }}>
          <Stack.Protected guard={signedIn}>
            <Stack.Screen name="(app)" />
          </Stack.Protected>
          <Stack.Protected guard={!signedIn}>
            <Stack.Screen name="login" />
            <Stack.Screen name="register" />
          </Stack.Protected>
        </Stack>
      </ThemeProvider>
    </ApolloProvider>
  );
}
