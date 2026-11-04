import { useQuery } from '@apollo/client/react';

import { Button, Field, Label, Screen } from '@/components/ui';
import { logout } from '@/lib/auth';
import { API_URL } from '@/lib/config';
import { ME } from '@/lib/operations';

export default function SettingsScreen() {
  const { data } = useQuery<{ me: { email: string; timezone: string } }>(ME);

  return (
    <Screen>
      <Label variant="title">Réglages</Label>
      <Field label="Compte">
        <Label>{data?.me.email ?? '…'}</Label>
      </Field>
      <Field label="Fuseau horaire">
        <Label>{data?.me.timezone ?? '…'}</Label>
      </Field>
      <Field label="Serveur">
        <Label>{API_URL}</Label>
      </Field>
      <Button title="Se déconnecter" kind="danger" onPress={logout} />
    </Screen>
  );
}
