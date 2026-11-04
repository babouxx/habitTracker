import { useQuery } from '@apollo/client/react';
import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';

import { Button, Label, QueryState, Row, Screen } from '@/components/ui';
import { YearHeatmap } from '@/components/year-heatmap';
import { HEATMAP } from '@/lib/operations';
import type { HeatmapDay } from '@/lib/types';

export default function StatsScreen() {
  const [year, setYear] = useState(new Date().getFullYear());
  const { data, loading, error, refetch } = useQuery<{ heatmap: HeatmapDay[] }>(HEATMAP, {
    variables: { year },
    fetchPolicy: 'cache-and-network',
  });

  useFocusEffect(
    useCallback(() => {
      refetch();
    }, [refetch]),
  );

  const scored = data?.heatmap.filter((day) => day.globalScore != null) ?? [];
  const average = scored.length === 0
    ? null
    : scored.reduce((sum, day) => sum + (day.globalScore ?? 0), 0) / scored.length;

  return (
    <Screen>
      <Label variant="title">Stats</Label>
      <Row>
        <Button title="‹" kind="secondary" onPress={() => setYear(year - 1)} />
        <Label variant="heading">{year}</Label>
        <Button title="›" kind="secondary" onPress={() => setYear(year + 1)} />
      </Row>
      <QueryState loading={loading} error={error} hasData={!!data} onRetry={refetch} />
      {data ? (
        <>
          <YearHeatmap
            year={year}
            values={data.heatmap.map((day) => ({ date: day.date, value: day.globalScore }))}
            onPressDay={(date) => router.push(`/day/${date}`)}
          />
          <Label secondary>
            {average == null
              ? 'Pas encore de jour noté cette année.'
              : `Moyenne ${Math.round(average)} % sur ${scored.length} jour(s) noté(s).`}
          </Label>
        </>
      ) : null}
    </Screen>
  );
}
