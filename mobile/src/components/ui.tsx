import { Children, ReactNode } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TextInputProps,
  TextProps,
  View,
  ViewStyle,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { Fonts, MaxContentWidth, Spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/use-theme';
import { errorMessage } from '@/lib/apollo';

type TextVariant = 'title' | 'heading' | 'body' | 'small';

export function Label({
  variant = 'body',
  secondary,
  color,
  style,
  ...props
}: TextProps & { variant?: TextVariant; secondary?: boolean; color?: string }) {
  const theme = useTheme();
  return (
    <Text
      {...props}
      style={[
        styles[variant],
        { color: color ?? (secondary ? theme.textSecondary : theme.text), fontFamily: Fonts?.sans },
        style,
      ]}
    />
  );
}

/** Colonne centrée, largeur bornée : même écran sur téléphone et sur grand écran. */
export function Screen({ children, scroll = true }: { children: ReactNode; scroll?: boolean }) {
  const theme = useTheme();
  const content = <View style={styles.content}>{children}</View>;
  return (
    <SafeAreaView edges={['top']} style={[styles.screen, { backgroundColor: theme.background }]}>
      {scroll ? <ScrollView keyboardShouldPersistTaps="handled">{content}</ScrollView> : content}
    </SafeAreaView>
  );
}

export function Button({
  title,
  onPress,
  kind = 'primary',
  disabled,
}: {
  title: string;
  onPress: () => void;
  kind?: 'primary' | 'secondary' | 'danger';
  disabled?: boolean;
}) {
  const theme = useTheme();
  const primary = kind === 'primary';
  return (
    <Pressable
      accessibilityRole="button"
      aria-disabled={!!disabled}
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [
        styles.button,
        { backgroundColor: primary ? theme.accent : theme.backgroundElement },
        (pressed || disabled) && styles.dimmed,
      ]}>
      <Label color={primary ? theme.onAccent : kind === 'danger' ? theme.danger : theme.text}>{title}</Label>
    </Pressable>
  );
}

export function Input({ style, ...props }: TextInputProps) {
  const theme = useTheme();
  return (
    <TextInput
      placeholderTextColor={theme.textSecondary}
      {...props}
      style={[styles.input, { backgroundColor: theme.backgroundElement, color: theme.text }, style]}
    />
  );
}

export function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <View style={styles.field}>
      <Label variant="small" secondary>
        {label}
      </Label>
      {children}
    </View>
  );
}

export function Chip({ label, selected, onPress }: { label: string; selected: boolean; onPress: () => void }) {
  const theme = useTheme();
  return (
    <Pressable
      accessibilityRole="button"
      aria-selected={selected}
      onPress={onPress}
      style={[styles.chip, { backgroundColor: selected ? theme.backgroundSelected : theme.backgroundElement }]}>
      <Label variant="small" color={selected ? theme.accent : theme.text}>
        {label}
      </Label>
    </Pressable>
  );
}

export function Row({ children, style }: { children: ReactNode; style?: ViewStyle }) {
  return <View style={[styles.row, style]}>{children}</View>;
}

export function Spaced({ children }: { children: ReactNode }) {
  return <View style={styles.spaced}>{children}</View>;
}

/** Colonnes côte à côte tant que la largeur le permet, empilées sinon : aucune mesure d'écran à faire. */
export function Columns({ children }: { children: ReactNode }) {
  return (
    <View style={styles.flow}>
      {Children.toArray(children).map((child, index) => (
        <View key={index} style={styles.column}>
          {child}
        </View>
      ))}
    </View>
  );
}

/** Même principe pour une liste : autant de cartes par ligne que la largeur en accepte. */
export function Grid({ children }: { children: ReactNode }) {
  return (
    <View style={styles.flow}>
      {Children.toArray(children).map((child, index) => (
        <View key={index} style={styles.card}>
          {child}
        </View>
      ))}
    </View>
  );
}

export function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <View style={styles.spacedSmall}>
      <Label variant="heading">{title}</Label>
      {children}
    </View>
  );
}

export function ErrorText({ children }: { children: ReactNode }) {
  const theme = useTheme();
  return <Label color={theme.danger}>{children}</Label>;
}

/** Chargement et erreur communs à tous les écrans ; garde les données du cache pendant un refetch. */
export function QueryState({
  loading,
  error,
  hasData,
  onRetry,
}: {
  loading: boolean;
  error?: unknown;
  hasData: boolean;
  onRetry: () => void;
}) {
  if (hasData) {
    return null;
  }
  if (loading) {
    return <ActivityIndicator style={styles.spinner} />;
  }
  return (
    <View style={styles.field}>
      <ErrorText>{errorMessage(error)}</ErrorText>
      <Button title="Réessayer" kind="secondary" onPress={onRetry} />
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1 },
  content: {
    width: '100%',
    maxWidth: MaxContentWidth,
    alignSelf: 'center',
    padding: Spacing.three,
    gap: Spacing.three,
  },
  title: { fontSize: 28, lineHeight: 34, fontWeight: '700' },
  heading: { fontSize: 18, lineHeight: 24, fontWeight: '600' },
  body: { fontSize: 16, lineHeight: 22 },
  small: { fontSize: 13, lineHeight: 18 },
  button: {
    minHeight: 44,
    paddingHorizontal: Spacing.three,
    borderRadius: 10,
    alignItems: 'center',
    justifyContent: 'center',
  },
  dimmed: { opacity: 0.6 },
  input: { minHeight: 44, paddingHorizontal: 12, borderRadius: 10, fontSize: 16 },
  field: { gap: Spacing.one, flexGrow: 1 },
  spaced: { gap: Spacing.three },
  spacedSmall: { gap: Spacing.two },
  flow: { flexDirection: 'row', flexWrap: 'wrap', gap: Spacing.three },
  column: { flexGrow: 1, flexShrink: 1, flexBasis: 420, minWidth: 0 },
  card: { flexGrow: 1, flexShrink: 1, flexBasis: 340, minWidth: 0 },
  chip: { minHeight: 36, paddingHorizontal: 12, borderRadius: 18, justifyContent: 'center' },
  row: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: Spacing.two },
  spinner: { marginTop: Spacing.five },
});
