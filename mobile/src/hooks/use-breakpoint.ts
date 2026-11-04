import { useWindowDimensions } from 'react-native';

import { SidebarBreakpoint } from '@/constants/theme';

export function useBreakpoint() {
  const { width } = useWindowDimensions();
  return { isWide: width >= SidebarBreakpoint };
}
