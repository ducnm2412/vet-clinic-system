// Xếp ca tự động theo tuần, chia công bằng

export const AUTO_SCHEDULE_PER_DAY = 2;
export const AUTO_SCHEDULE_MAX_PER_WEEK = 5;

export interface SchedulePerson {
  id: string;
  name: string;
}

export interface AutoScheduleInput {
  // Bảy ngày trong tuần
  days: string[];
  // Ngày hôm nay, ngày đã qua không xếp
  today: string;
  people: SchedulePerson[];
  // Ca đã có trong tuần
  existing: ReadonlySet<string>;
  // Ca của các tuần trước
  history: ReadonlySet<string>;
  // Ngày nghỉ đã ghi
  unavailable?: ReadonlySet<string>;
  perDay?: number;
  maxPerWeek?: number;
}

export interface AutoScheduleResult {
  // Ca mới đề xuất
  assigned: string[];
  // Ngày thiếu người
  shortfalls: { date: string; missing: number }[];
}

function parse(dateIso: string): Date {
  const [y, m, d] = dateIso.split("-").map(Number);
  return new Date(y, m - 1, d);
}

function previousDay(dateIso: string): string {
  const date = parse(dateIso);
  date.setDate(date.getDate() - 1);
  const p = (n: number) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${p(date.getMonth() + 1)}-${p(date.getDate())}`;
}

function isWeekend(dateIso: string): boolean {
  const day = parse(dateIso).getDay();
  return day === 0 || day === 6;
}

export function autoSchedule(input: AutoScheduleInput): AutoScheduleResult {
  const perDay = input.perDay ?? AUTO_SCHEDULE_PER_DAY;
  const maxPerWeek = input.maxPerWeek ?? AUTO_SCHEDULE_MAX_PER_WEEK;

  // Tổng ca và ca cuối tuần ở các tuần trước
  const historyTotal = new Map<string, number>();
  const historyWeekend = new Map<string, number>();
  for (const key of input.history) {
    const [userId, date] = key.split("|");
    historyTotal.set(userId, (historyTotal.get(userId) ?? 0) + 1);
    if (isWeekend(date)) historyWeekend.set(userId, (historyWeekend.get(userId) ?? 0) + 1);
  }

  // Ai có ca ngày nào
  const working = new Set(input.existing);
  const weekCount = new Map<string, number>();
  for (const p of input.people) {
    weekCount.set(p.id, input.days.filter((d) => working.has(`${p.id}|${d}`)).length);
  }
  const worked = (userId: string, date: string) => working.has(`${userId}|${date}`) || input.history.has(`${userId}|${date}`);

  const assigned: string[] = [];
  const shortfalls: { date: string; missing: number }[] = [];

  for (const day of input.days) {
    if (day < input.today) continue;

    const have = input.people.filter((p) => working.has(`${p.id}|${day}`)).length;
    let need = perDay - have;
    if (need <= 0) continue;

    const eve = previousDay(day);
    const weekend = isWeekend(day);
    const candidates = input.people
      .filter(
        (p) =>
          !working.has(`${p.id}|${day}`) &&
          !input.unavailable?.has(`${p.id}|${day}`) &&
          (weekCount.get(p.id) ?? 0) < maxPerWeek,
      )
      .sort(
        (a, b) =>
          (weekCount.get(a.id) ?? 0) - (weekCount.get(b.id) ?? 0) ||
          (historyTotal.get(a.id) ?? 0) - (historyTotal.get(b.id) ?? 0) ||
          Number(worked(a.id, eve)) - Number(worked(b.id, eve)) ||
          (weekend ? (historyWeekend.get(a.id) ?? 0) - (historyWeekend.get(b.id) ?? 0) : 0) ||
          a.name.localeCompare(b.name, "vi"),
      );

    for (const person of candidates) {
      if (need === 0) break;
      const key = `${person.id}|${day}`;
      working.add(key);
      assigned.push(key);
      weekCount.set(person.id, (weekCount.get(person.id) ?? 0) + 1);
      need -= 1;
    }
    if (need > 0) shortfalls.push({ date: day, missing: need });
  }

  return { assigned, shortfalls };
}
