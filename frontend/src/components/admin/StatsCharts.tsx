import '../../styles/stats-charts.css';
import type { ReactNode } from 'react';

export interface ChartSlice {
  label: string;
  value: number;
  color: string;
}

/** Biểu đồ tròn dạng donut vẽ bằng SVG, không cần thư viện ngoài. Tâm hiển thị tổng. */
export function DonutChart({ title, slices, centerLabel = 'Tổng', footer }: { title: string; slices: ChartSlice[]; centerLabel?: string; footer?: ReactNode }) {
  const total = slices.reduce((sum, s) => sum + s.value, 0);
  const radius = 54;
  const circumference = 2 * Math.PI * radius;
  let offset = 0;
  return (
    <div className="stats-chart-card">
      <div className="stats-chart-title">{title}</div>
      <div className="stats-donut-wrap">
        <svg viewBox="0 0 140 140" role="img" aria-label={title} className="stats-donut">
          <circle cx="70" cy="70" r={radius} fill="none" stroke="#eef1f6" strokeWidth="18" />
          {total > 0 && slices.filter((s) => s.value > 0).map((s) => {
            const length = (s.value / total) * circumference;
            const circle = (
              <circle
                key={s.label}
                cx="70" cy="70" r={radius} fill="none" stroke={s.color} strokeWidth="18"
                strokeDasharray={`${length} ${circumference - length}`}
                strokeDashoffset={-offset}
                transform="rotate(-90 70 70)"
              >
                <title>{`${s.label}: ${s.value}`}</title>
              </circle>
            );
            offset += length;
            return circle;
          })}
          <text x="70" y="68" textAnchor="middle" className="stats-donut-total">{total}</text>
          <text x="70" y="86" textAnchor="middle" className="stats-donut-caption">{centerLabel}</text>
        </svg>
        <ul className="stats-legend">
          {slices.map((s) => (
            <li key={s.label}>
              <span className="stats-dot" style={{ background: s.color }} />
              <span className="stats-legend-label">{s.label}</span>
              <strong>{s.value}</strong>
              <span className="stats-legend-pct">{total > 0 ? `${Math.round((s.value / total) * 100)}%` : '0%'}</span>
            </li>
          ))}
        </ul>
      </div>
      {footer ? <div className="stats-chart-footer">{footer}</div> : null}
    </div>
  );
}

/** Biểu đồ cột ngang: độ dài thanh tỉ lệ với giá trị lớn nhất. */
export function BarChart({ title, slices, footer }: { title: string; slices: ChartSlice[]; footer?: ReactNode }) {
  const max = Math.max(1, ...slices.map((s) => s.value));
  return (
    <div className="stats-chart-card">
      <div className="stats-chart-title">{title}</div>
      <div className="stats-bars">
        {slices.map((s) => (
          <div key={s.label} className="stats-bar-row">
            <span className="stats-bar-label">{s.label}</span>
            <div className="stats-bar-track">
              <div className="stats-bar-fill" style={{ width: `${(s.value / max) * 100}%`, background: s.color }} />
            </div>
            <strong className="stats-bar-value">{s.value}</strong>
          </div>
        ))}
      </div>
      {footer ? <div className="stats-chart-footer">{footer}</div> : null}
    </div>
  );
}
