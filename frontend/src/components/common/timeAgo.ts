// Thời gian tương đối cho thông báo: "Vừa xong", "5 phút trước", "2 giờ trước", "Hôm qua", sau đó là ngày dd/MM/yyyy.
export function timeAgo(iso: string, now: Date = new Date()): string {
  const then = new Date(iso);
  const minutes = Math.floor((now.getTime() - then.getTime()) / 60000);
  if (minutes < 1) return 'Vừa xong';
  if (minutes < 60) return `${minutes} phút trước`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours} giờ trước`;
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
  const yesterday = startOfToday - 24 * 60 * 60 * 1000;
  if (then.getTime() >= yesterday) return 'Hôm qua';
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${pad(then.getDate())}/${pad(then.getMonth() + 1)}/${then.getFullYear()}`;
}
