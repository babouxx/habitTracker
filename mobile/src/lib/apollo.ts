import { ApolloClient, ApolloLink, HttpLink, InMemoryCache } from '@apollo/client';
import { CombinedGraphQLErrors, ServerError } from '@apollo/client/errors';
import { SetContextLink } from '@apollo/client/link/context';
import { ErrorLink } from '@apollo/client/link/error';
import { from, switchMap } from 'rxjs';

import { refreshSession, useAuthStore } from '@/lib/auth';
import { API_URL } from '@/lib/config';

const httpLink = new HttpLink({ uri: `${API_URL}/graphql` });

const authLink = new SetContextLink((previous) => {
  const { accessToken } = useAuthStore.getState();
  return {
    headers: { ...previous.headers, ...(accessToken ? { authorization: `Bearer ${accessToken}` } : {}) },
  };
});

/** Placé avant authLink : la requête rejouée repasse par lui et repart avec le nouveau token. */
const errorLink = new ErrorLink(({ error, operation, forward }) => {
  if (ServerError.is(error) && error.statusCode === 401) {
    return from(refreshSession()).pipe(switchMap(() => forward(operation)));
  }
});

export const apolloClient = new ApolloClient({
  link: ApolloLink.from([errorLink, authLink, httpLink]),
  cache: new InMemoryCache({
    typePolicies: {
      TodayView: { keyFields: false },
      Query: {
        fields: {
          tasks: { keyArgs: false, merge: (_existing, incoming) => incoming },
        },
      },
    },
  }),
});

export function errorMessage(error: unknown) {
  if (CombinedGraphQLErrors.is(error) && error.errors.length > 0) {
    return error.errors[0].message;
  }
  return 'Serveur injoignable. Vérifie ta connexion.';
}
