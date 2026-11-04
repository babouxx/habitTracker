import { Field, Input, Row } from '@/components/ui';

export function DateTimeFields({
  dateLabel,
  date,
  time,
  onChangeDate,
  onChangeTime,
}: {
  dateLabel: string;
  date: string;
  time: string;
  onChangeDate: (date: string) => void;
  onChangeTime: (time: string) => void;
}) {
  return (
    <Row>
      <Field label={`${dateLabel} (AAAA-MM-JJ)`}>
        <Input accessibilityLabel={dateLabel} value={date} onChangeText={onChangeDate} placeholder="2026-12-31" autoCapitalize="none" />
      </Field>
      <Field label="Heure (HH:MM)">
        <Input accessibilityLabel={`Heure de ${dateLabel.toLowerCase()}`} value={time} onChangeText={onChangeTime} placeholder="09:00" />
      </Field>
    </Row>
  );
}
