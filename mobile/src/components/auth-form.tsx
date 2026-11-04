import { Link } from 'expo-router';
import { useState } from 'react';

import { Button, ErrorText, Field, Input, Label, Screen } from '@/components/ui';
import { AuthError } from '@/lib/auth';

export function AuthForm({
  title,
  submitLabel,
  onSubmit,
  switchHref,
  switchLabel,
}: {
  title: string;
  submitLabel: string;
  onSubmit: (email: string, password: string) => Promise<void>;
  switchHref: '/login' | '/register';
  switchLabel: string;
}) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit() {
    setBusy(true);
    setError(null);
    try {
      await onSubmit(email.trim(), password);
    } catch (cause) {
      setError(cause instanceof AuthError ? cause.message : 'Serveur injoignable. Vérifie ta connexion.');
      setBusy(false);
    }
  }

  return (
    <Screen>
      <Label variant="title">{title}</Label>
      <Field label="E-mail">
        <Input
          autoCapitalize="none"
          autoComplete="email"
          keyboardType="email-address"
          value={email}
          onChangeText={setEmail}
        />
      </Field>
      <Field label="Mot de passe">
        <Input secureTextEntry value={password} onChangeText={setPassword} onSubmitEditing={submit} />
      </Field>
      {error ? <ErrorText>{error}</ErrorText> : null}
      <Button title={submitLabel} onPress={submit} disabled={busy || !email || !password} />
      <Link href={switchHref} replace>
        <Label secondary>{switchLabel}</Label>
      </Link>
    </Screen>
  );
}
