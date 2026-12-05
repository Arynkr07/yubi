import type { ReactNode } from 'react';

interface StatCardProps {
  label: string;
  value: string | number;
  sublabel?: string;
  icon?: ReactNode;
  accent?: 'default' | 'emerald' | 'navy' | 'rose';
}

export function StatCard({
  label,
  value,
  sublabel,
  icon,
  accent = 'default',
}: StatCardProps) {
  const accentText =
    accent === 'emerald'
      ? 'text-emerald-700'
      : accent === 'navy'
        ? 'text-navy-900'
        : accent === 'rose'
          ? 'text-rose-700'
          : 'text-slate-900';

  return (
    <div className="rounded-lg border border-slate-200 bg-white p-4 shadow-xs">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
            {label}
          </p>
          <p
            className={`mt-1.5 truncate font-mono text-2xl font-semibold tabular-nums ${accentText}`}
          >
            {value}
          </p>
          {sublabel && (
            <p className="mt-1 truncate text-xs text-slate-500">{sublabel}</p>
          )}
        </div>
        {icon && (
          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-md border border-slate-200 bg-slate-50 text-navy-800">
            {icon}
          </div>
        )}
      </div>
    </div>
  );
}
