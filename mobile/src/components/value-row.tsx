import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';

import { Input, Label } from '@/components/ui';
import { Spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/use-theme';
import { parseNumber } from '@/lib/labels';

/** Pendant de CheckableRow pour une habitude chiffrée : la valeur se saisit directement sur la ligne. */
export function ValueRow({
  title,
  subtitle,
  value,
  unit,
  reached,
  badge,
  onSubmit,
  onOpen,
}: {
  title: string;
  subtitle?: string;
  value?: number | null;
  unit?: string | null;
  reached: boolean;
  badge?: string;
  onSubmit: (value: number | null) => void;
  onOpen?: () => void;
}) {
  const theme = useTheme();
  const current = value == null ? '' : String(value);
  const [draft, setDraft] = useState(current);
  const [syncedWith, setSyncedWith] = useState(current);

  // Une valeur arrivée du serveur remplace le brouillon, sans écraser une frappe en cours.
  if (current !== syncedWith) {
    setSyncedWith(current);
    setDraft(current);
  }

  function submit() {
    if (draft !== current) {
      onSubmit(parseNumber(draft));
    }
  }

  return (
    <View style={[styles.row, { backgroundColor: theme.backgroundElement }]}>
      <View style={[styles.mark, { backgroundColor: reached ? theme.success : theme.textSecondary }]} />
      <View style={styles.text}>
        <Label numberOfLines={2}>{title}</Label>
        {subtitle ? (
          <Label variant="small" secondary>
            {subtitle}
          </Label>
        ) : null}
      </View>
      {badge ? (
        <Label variant="small" color={theme.flame}>
          {badge}
        </Label>
      ) : null}
      <Input
        accessibilityLabel={`Valeur de ${title}`}
        keyboardType="decimal-pad"
        placeholder="0"
        value={draft}
        onChangeText={setDraft}
        onSubmitEditing={submit}
        onBlur={submit}
        style={[styles.input, { backgroundColor: theme.background }]}
      />
      {unit ? (
        <Label variant="small" secondary>
          {unit}
        </Label>
      ) : null}
      {onOpen ? (
        <Pressable accessibilityRole="button" accessibilityLabel={`Détail de ${title}`} onPress={onOpen} style={styles.open}>
          <Label secondary>›</Label>
        </Pressable>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  row: { minHeight: 52, flexDirection: 'row', alignItems: 'center', gap: 10, padding: 12, borderRadius: 12 },
  mark: { width: 10, height: 10, borderRadius: 5 },
  text: { flex: 1, gap: Spacing.half },
  input: { width: 76, minHeight: 36, textAlign: 'right' },
  open: { width: 28, minHeight: 36, alignItems: 'center', justifyContent: 'center' },
});
