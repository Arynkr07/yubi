import type { ReactNode } from 'react';

interface ChartContainerProps {
  title: string;
  subtitle?: string;
  actions?: ReactNode;
  children: ReactNode;
  heightClass?: string;
}

export function ChartContainer({
  title,
  subtitle,
  actions,
  children,
  heightClass = 'h-72',
}: ChartContainerProps) {
  return (
    <section className="rounded-lg border border-slate-200 bg-white p-4 shadow-xs">
      <div className="mb-4 flex flex-col gap-2 sm:flex-row sm:items-start sm:justify-between">
        <div>
          <h2 className="text-sm font-semibold text-slate-900">{title}</h2>
          {subtitle && (
            <p className="mt-0.5 text-xs text-slate-500">{subtitle}</p>
          )}
        </div>
        {actions && <div className="flex items-center gap-2">{actions}</div>}
      </div>
      <div className={`w-full ${heightClass}`}>{children}</div>
    </section>
  );
}
