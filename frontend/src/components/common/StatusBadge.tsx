import type { ReactNode } from 'react';

export type StatusVariant =
  | 'success'
  | 'danger'
  | 'warning'
  | 'neutral'
  | 'navy';

const VARIANT_CLASSES: Record<StatusVariant, string> = {
  success: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
  danger: 'bg-rose-50 text-rose-700 ring-rose-200',
  warning: 'bg-amber-50 text-amber-800 ring-amber-200',
  neutral: 'bg-slate-100 text-slate-700 ring-slate-200',
  navy: 'bg-navy-50 text-navy-800 ring-navy-200',
};

interface StatusBadgeProps {
  variant?: StatusVariant;
  children: ReactNode;
  dot?: boolean;
  className?: string;
}

export function StatusBadge({
  variant = 'neutral',
  children,
  dot = false,
  className = '',
}: StatusBadgeProps) {
  const dotColor =
    variant === 'success'
      ? 'bg-emerald-500'
      : variant === 'danger'
        ? 'bg-rose-500'
        : variant === 'warning'
          ? 'bg-amber-500'
          : variant === 'navy'
            ? 'bg-navy-700'
            : 'bg-slate-400';

  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-md px-2 py-0.5 text-xs font-medium ring-1 ring-inset ${VARIANT_CLASSES[variant]} ${className}`}
    >
      {dot && <span className={`h-1.5 w-1.5 rounded-full ${dotColor}`} />}
      {children}
    </span>
  );
}
