import { Pressable, StyleSheet, View } from 'react-native';

import { Label } from '@/components/ui';
import { Spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/use-theme';

/** Le cœur du produit : toute la ligne est la cible du tap, cocher ne demande jamais de viser une petite case. */
export function CheckableRow({
  title,
  subtitle,
  checked,
  onToggle,
  onOpen,
  badge,
}: {
  title: string;
  subtitle?: string;
  checked: boolean;
  onToggle: () => void;
  onOpen?: () => void;
  badge?: string;
}) {
  const theme = useTheme();
  return (
    <View style={[styles.row, { backgroundColor: theme.backgroundElement }]}>
      <Pressable
        accessibilityRole="checkbox"
        aria-checked={checked}
        accessibilityLabel={title}
        onPress={onToggle}
        style={({ pressed }) => [styles.main, pressed && styles.pressed]}>
        <View
          style={[
            styles.box,
            { borderColor: checked ? theme.success : theme.textSecondary },
            checked && { backgroundColor: theme.success },
          ]}>
          {checked ? <Label variant="small" color={theme.background}>✓</Label> : null}
        </View>
        <View style={styles.text}>
          <Label secondary={checked} style={checked && styles.done} numberOfLines={2}>
            {title}
          </Label>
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
      </Pressable>
      {onOpen ? (
        <Pressable accessibilityRole="button" accessibilityLabel={`Détail de ${title}`} onPress={onOpen} style={styles.open}>
          <Label secondary>›</Label>
        </Pressable>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'stretch', borderRadius: 12 },
  main: { flex: 1, minHeight: 52, flexDirection: 'row', alignItems: 'center', gap: 12, padding: 12 },
  pressed: { opacity: 0.6 },
  box: { width: 24, height: 24, borderRadius: 7, borderWidth: 2, alignItems: 'center', justifyContent: 'center' },
  text: { flex: 1, gap: Spacing.half },
  done: { textDecorationLine: 'line-through' },
  open: { width: 44, alignItems: 'center', justifyContent: 'center' },
});
