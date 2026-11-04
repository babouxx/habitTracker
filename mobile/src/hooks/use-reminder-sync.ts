import * as Notifications from 'expo-notifications';
import { useEffect } from 'react';
import { Platform } from 'react-native';

import type { Task } from '@/lib/types';

const CHANNEL = 'reminders';

Notifications.setNotificationHandler({
  handleNotification: async () => ({
    shouldPlaySound: true,
    shouldSetBadge: false,
    shouldShowBanner: true,
    shouldShowList: true,
  }),
});

async function canNotify() {
  if (Platform.OS === 'android') {
    // Android 13 n'affiche la demande de permission qu'une fois un canal créé.
    await Notifications.setNotificationChannelAsync(CHANNEL, {
      name: 'Rappels',
      importance: Notifications.AndroidImportance.HIGH,
    });
  }
  const current = await Notifications.getPermissionsAsync();
  const { granted } = current.granted ? current : await Notifications.requestPermissionsAsync();
  return granted;
}

async function schedule(reminders: Pick<Task, 'title' | 'remindAt'>[]) {
  if (!(await canNotify())) {
    return;
  }
  await Notifications.cancelAllScheduledNotificationsAsync();
  for (const task of reminders) {
    await Notifications.scheduleNotificationAsync({
      content: { title: 'Rappel', body: task.title },
      trigger: {
        type: Notifications.SchedulableTriggerInputTypes.DATE,
        date: new Date(task.remindAt as string),
        channelId: CHANNEL,
      },
    });
  }
}

/** Le serveur fait foi : à chaque changement, le téléphone repart de la liste complète des rappels à venir. */
export function useReminderSync(reminders: Pick<Task, 'id' | 'title' | 'remindAt'>[] | undefined) {
  const signature = reminders?.map((task) => `${task.id}|${task.title}|${task.remindAt}`).join(';');

  useEffect(() => {
    if (reminders) {
      schedule(reminders);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- la signature résume la liste
  }, [signature]);
}
