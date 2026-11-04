import { TabList, TabSlot, TabTrigger, TabTriggerSlotProps, Tabs } from 'expo-router/ui';
import { Pressable, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { Label } from '@/components/ui';
import { Spacing } from '@/constants/theme';
import { useBreakpoint } from '@/hooks/use-breakpoint';
import { useTheme } from '@/hooks/use-theme';

const TABS = [
  { name: 'index', href: '/', label: 'Ma journée', icon: '☀' },
  { name: 'tasks', href: '/tasks', label: 'Tâches', icon: '☑' },
  { name: 'habits', href: '/habits', label: 'Habitudes', icon: '↻' },
  { name: 'lists', href: '/lists', label: 'Listes', icon: '▤' },
  { name: 'stats', href: '/stats', label: 'Stats', icon: '▦' },
  { name: 'settings', href: '/settings', label: 'Réglages', icon: '⚙' },
] as const;

type TabButtonProps = TabTriggerSlotProps & { label: string; icon: string; wide: boolean };

function TabButton({ label, icon, wide, isFocused, ...props }: TabButtonProps) {
  const theme = useTheme();
  const color = isFocused ? theme.accent : theme.textSecondary;
  return (
    <Pressable
      {...props}
      accessibilityRole="tab"
      accessibilityLabel={label}
      aria-selected={!!isFocused}
      style={[
        wide ? styles.sideButton : styles.bottomButton,
        wide && isFocused && { backgroundColor: theme.backgroundSelected },
      ]}>
      <Label color={color}>{icon}</Label>
      <Label variant="small" color={color} numberOfLines={1} style={!wide && styles.bottomLabel}>
        {label}
      </Label>
    </Pressable>
  );
}

/** Mêmes routes partout : seule la chrome change selon la largeur (plan §9). */
export default function AdaptiveShell() {
  const { isWide } = useBreakpoint();
  const theme = useTheme();
  const insets = useSafeAreaInsets();

  const nav = (
    <View
      style={
        isWide
          ? [styles.sidebar, { backgroundColor: theme.backgroundElement, paddingTop: insets.top + Spacing.three }]
          : [
              styles.bottomBar,
              { backgroundColor: theme.background, borderTopColor: theme.border, paddingBottom: insets.bottom },
            ]
      }>
      {isWide ? (
        <Label variant="heading" style={styles.brand}>
          HabitTracker
        </Label>
      ) : null}
      {TABS.map((tab) => (
        <TabTrigger key={tab.name} name={tab.name} asChild>
          <TabButton label={tab.label} icon={tab.icon} wide={isWide} />
        </TabTrigger>
      ))}
    </View>
  );

  return (
    <Tabs style={isWide ? styles.wideShell : styles.narrowShell}>
      {isWide ? nav : null}
      <View style={styles.slot}>
        <TabSlot />
      </View>
      {isWide ? null : nav}
      <TabList style={styles.hidden}>
        {TABS.map((tab) => (
          <TabTrigger key={tab.name} name={tab.name} href={tab.href} />
        ))}
      </TabList>
    </Tabs>
  );
}

const styles = StyleSheet.create({
  wideShell: { flex: 1, flexDirection: 'row' },
  narrowShell: { flex: 1 },
  slot: { flex: 1 },
  hidden: { display: 'none' },
  sidebar: { width: 220, paddingHorizontal: Spacing.two, gap: Spacing.one },
  brand: { paddingHorizontal: 12, paddingBottom: Spacing.three },
  sideButton: {
    minHeight: 44,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    paddingHorizontal: 12,
    borderRadius: 10,
  },
  bottomBar: { flexDirection: 'row', borderTopWidth: StyleSheet.hairlineWidth },
  bottomButton: { flex: 1, minHeight: 56, alignItems: 'center', justifyContent: 'center' },
  bottomLabel: { fontSize: 10, lineHeight: 13 },
});
