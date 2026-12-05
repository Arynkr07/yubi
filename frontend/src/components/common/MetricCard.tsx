interface MetricCardProps {
  label: string;
  value: string;
  hint?: string;
  tone?: 'default' | 'positive' | 'negative' | 'primary';
  size?: 'md' | 'lg';
}

export function MetricCard({
  label,
  value,
  hint,
  tone = 'default',
  size = 'md',
}: MetricCardProps) {
  const toneClass =
    tone === 'positive'
      ? 'text-emerald-700'
      : tone === 'negative'
        ? 'text-rose-700'
        : tone === 'primary'
          ? 'text-navy-900'
          : 'text-slate-900';

  return (
    <div className="min-w-0 rounded-lg border border-slate-200 bg-slate-50/60 px-3.5 py-3">
      <p className="text-xs font-medium text-slate-500">{label}</p>
      <p
        title={value}
        className={`mt-1 break-all font-mono font-semibold tabular-nums ${
          size === 'lg' ? 'text-xl' : 'text-base'
        } ${toneClass}`}
      >
        {value}
      </p>
      {hint && (
        <p className="mt-0.5 break-words text-[11px] text-slate-500">{hint}</p>
      )}
    </div>
  );
}
