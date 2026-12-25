export function calc(age, hours, limit) {
  const left = 75 - age, saved = Math.max(0, hours - limit / 60);
  return {
    lostYears: Math.round(hours * left / 1.6) / 10,
    daysPerYear: Math.round(hours * 365 / 24),
    savedYears: Math.round(saved * left / 1.6) / 10,
    savedDays: Math.round(saved * 365 / 24),
  };
}
