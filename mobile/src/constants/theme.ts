import '@/global.css';

import { Platform } from 'react-native';

export const Colors = {
  light: {
    text: '#14161A',
    background: '#FFFFFF',
    backgroundElement: '#F0F1F4',
    backgroundSelected: '#DDE3F5',
    textSecondary: '#60646C',
    border: '#E0E1E6',
    accent: '#3155D4',
    onAccent: '#FFFFFF',
    danger: '#C62F2F',
    success: '#1F8A4C',
    flame: '#C2570C',
    heat: ['#C9E8D2', '#8FD2A5', '#4DB374', '#1F8A4C'],
  },
  dark: {
    text: '#F4F5F7',
    background: '#0E0F12',
    backgroundElement: '#1E2024',
    backgroundSelected: '#29304A',
    textSecondary: '#B0B4BA',
    border: '#2E3135',
    accent: '#8BA3FF',
    onAccent: '#0E0F12',
    danger: '#FF8A80',
    success: '#57C785',
    flame: '#FFA45C',
    heat: ['#123D25', '#1B6239', '#2C9256', '#57C785'],
  },
} as const;

export const Fonts = Platform.select({
  web: { sans: 'var(--font-display)' },
  default: { sans: undefined },
});

export const Spacing = {
  half: 2,
  one: 4,
  two: 8,
  three: 16,
  four: 24,
  five: 32,
  six: 64,
} as const;

export const MaxContentWidth = 1400;

/** Sous cette largeur : barre d'onglets en bas ; au-dessus : barre latérale (plan §9). */
export const SidebarBreakpoint = 1024;
