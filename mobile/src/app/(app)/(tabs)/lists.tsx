import { useMutation, useQuery } from '@apollo/client/react';
import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { Button, Chip, ErrorText, Field, Input, Label, QueryState, Row, Screen } from '@/components/ui';
import { errorMessage } from '@/lib/apollo';
import { CATEGORIES, CREATE_CATEGORY, CREATE_TAG, TASKS } from '@/lib/operations';
import type { Category, Tag, Task } from '@/lib/types';

const PALETTE = ['#3155D4', '#1F8A4C', '#C2570C', '#C62F2F', '#7A3FC4', '#0E7C86'];

export default function ListsScreen() {
  const { data, loading, error, refetch } = useQuery<{ categories: Category[]; tags: Tag[] }>(CATEGORIES, {
    fetchPolicy: 'cache-and-network',
  });
  const { data: taskData, refetch: refetchTasks } = useQuery<{ tasks: { edges: { node: Task }[] } }>(TASKS, {
    fetchPolicy: 'cache-and-network',
  });
  const [createCategory] = useMutation(CREATE_CATEGORY, { refetchQueries: ['Categories'] });
  const [createTag] = useMutation(CREATE_TAG, { refetchQueries: ['Categories'] });
  const [name, setName] = useState('');
  const [kind, setKind] = useState<'category' | 'tag'>('category');
  const [formError, setFormError] = useState<string | null>(null);

  useFocusEffect(
    useCallback(() => {
      refetch();
      refetchTasks();
    }, [refetch, refetchTasks]),
  );

  async function submit() {
    const trimmed = name.trim();
    if (!trimmed) {
      return;
    }
    const count = (data?.categories.length ?? 0) + (data?.tags.length ?? 0);
    const input = { name: trimmed, color: PALETTE[count % PALETTE.length] };
    setFormError(null);
    try {
      await (kind === 'category' ? createCategory({ variables: { input } }) : createTag({ variables: { input } }));
      setName('');
    } catch (cause) {
      setFormError(errorMessage(cause));
    }
  }

  const tasks = taskData?.tasks.edges.map((edge) => edge.node) ?? [];

  return (
    <Screen>
      <Label variant="title">Listes</Label>
      <Field label="Nouvelle entrée">
        <Input value={name} onChangeText={setName} onSubmitEditing={submit} placeholder="Nom" />
      </Field>
      <Row>
        <Chip label="Catégorie" selected={kind === 'category'} onPress={() => setKind('category')} />
        <Chip label="Tag" selected={kind === 'tag'} onPress={() => setKind('tag')} />
        <Button title="Ajouter" kind="secondary" onPress={submit} disabled={!name.trim()} />
      </Row>
      {formError ? <ErrorText>{formError}</ErrorText> : null}

      <QueryState loading={loading} error={error} hasData={!!data} onRetry={refetch} />

      {data?.categories.map((category) => {
        const inCategory = tasks.filter((task) => task.category?.id === category.id);
        return (
          <View key={category.id} style={styles.section}>
            <Row>
              <View style={[styles.dot, { backgroundColor: category.color }]} />
              <Label variant="heading">{category.name}</Label>
              <Label secondary>{inCategory.length}</Label>
            </Row>
            {inCategory.map((task) => (
              <Button key={task.id} title={task.title} kind="secondary" onPress={() => router.push(`/task/${task.id}`)} />
            ))}
          </View>
        );
      })}

      {data && data.tags.length > 0 ? (
        <Field label="Tags">
          <Row>
            {data.tags.map((tag) => (
              <Label key={tag.id} variant="small" color={tag.color}>
                #{tag.name}
              </Label>
            ))}
          </Row>
        </Field>
      ) : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  section: { gap: 8 },
  dot: { width: 12, height: 12, borderRadius: 6 },
});
