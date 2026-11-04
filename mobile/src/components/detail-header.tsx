import { router } from 'expo-router';

import { Button, Label, Row } from '@/components/ui';

export function DetailHeader({ title }: { title: string }) {
  return (
    <Row>
      <Button title="‹ Retour" kind="secondary" onPress={() => (router.canGoBack() ? router.back() : router.replace('/'))} />
      <Label variant="heading">{title}</Label>
    </Row>
  );
}
