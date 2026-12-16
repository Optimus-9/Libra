export function formatCurrencyPaise(paise) {
  const safePaise = Number.isFinite(Number(paise)) ? Number(paise) : 0;
  const rupees = safePaise / 100;
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: safePaise % 100 === 0 ? 0 : 2,
    maximumFractionDigits: 2,
  }).format(rupees);
}

export function formatIsoDate(dateStr) {
  if (!dateStr) return '—';
  return dateStr;
}

export function formatTimestamp(isoInstant) {
  if (!isoInstant) return '—';
  const date = new Date(isoInstant);
  if (Number.isNaN(date.getTime())) return String(isoInstant);
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}
