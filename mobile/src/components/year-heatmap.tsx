import { useState } from 'react';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';

import { useTheme } from '@/hooks/use-theme';
import { addDays, parseIsoDate } from '@/lib/dates';

const MIN_CELL = 11;
const MAX_CELL = 24;
const GAP = 3;

export type HeatValue = { date: string; value: number | null };

function bucket(value: number) {
  if (value < 25) return 0;
  if (value < 50) return 1;
  if (value < 80) return 2;
  return 3;
}

/** Une semaine par colonne, lundi en haut. Grille de View : pas de SVG, donc identique sur natif et web (plan §9). */
function weeksOf(year: number) {
  const first = `${year}-01-01`;
  const mondayOffset = (parseIsoDate(first).getDay() + 6) % 7;
  const weeks: string[][] = [];
  let day = addDays(first, -mondayOffset);
  while (day <= `${year}-12-31`) {
    weeks.push(Array.from({ length: 7 }, (_, index) => addDays(day, index)));
    day = addDays(day, 7);
  }
  return weeks;
}

export function YearHeatmap({
  year,
  values,
  onPressDay,
}: {
  year: number;
  values: HeatValue[];
  onPressDay?: (date: string) => void;
}) {
  const theme = useTheme();
  const [width, setWidth] = useState(0);
  const valueByDate = new Map(values.map((entry) => [entry.date, entry.value]));
  const weeks = weeksOf(year);

  // La grille occupe toute la largeur disponible ; sous la taille minimale, elle défile.
  const fitted = Math.floor((width - (weeks.length - 1) * GAP) / weeks.length);
  const cell = { width: Math.min(MAX_CELL, Math.max(MIN_CELL, fitted)), borderRadius: 3 };
  const cellStyle = { ...cell, height: cell.width };

  return (
    <View onLayout={(event) => setWidth(event.nativeEvent.layout.width)}>
      <ScrollView horizontal showsHorizontalScrollIndicator={false}>
        <View style={styles.grid}>
          {weeks.map((week) => (
            <View key={week[0]} style={styles.week}>
              {week.map((date) => {
                if (!date.startsWith(String(year))) {
                  return <View key={date} style={cellStyle} />;
                }
                const value = valueByDate.get(date);
                // Pas de donnée ou jour neutre : couleur de fond, jamais la couleur d'un score de 0.
                const color = value == null ? theme.backgroundElement : theme.heat[bucket(value)];
                return (
                  <Pressable
                    key={date}
                    accessibilityRole="button"
                    accessibilityLabel={value == null ? `${date}, pas de donnée` : `${date}, score ${Math.round(value)}`}
                    disabled={!onPressDay}
                    onPress={() => onPressDay?.(date)}
                    style={[cellStyle, { backgroundColor: color }]}
                  />
                );
              })}
            </View>
          ))}
        </View>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  grid: { flexDirection: 'row', gap: GAP },
  week: { gap: GAP },
});
