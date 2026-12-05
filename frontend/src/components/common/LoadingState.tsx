interface LoadingStateProps {
  rows?: number;
  variant?: 'cards' | 'table' | 'panel';
  label?: string;
}

export function LoadingState({
  rows = 5,
  variant = 'table',
  label = 'Loading data...',
}: LoadingStateProps) {
  if (variant === 'cards') {
    return (
      <div
        className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4"
        aria-label={label}
      >
        {Array.from({ length: rows }).map((_, idx) => (
          <div
            key={idx}
            className="animate-pulse rounded-lg border border-slate-200 bg-white p-4"
          >
            <div className="h-3 w-24 rounded bg-slate-200" />
            <div className="mt-3 h-7 w-20 rounded bg-slate-200" />
            <div className="mt-2 h-3 w-32 rounded bg-slate-100" />
          </div>
        ))}
      </div>
    );
  }

  if (variant === 'panel') {
    return (
      <div
        className="animate-pulse space-y-3 rounded-lg border border-slate-200 bg-white p-5"
        aria-label={label}
      >
        <div className="h-4 w-40 rounded bg-slate-200" />
        <div className="h-32 w-full rounded bg-slate-100" />
      </div>
    );
  }

  return (
    <div
      className="animate-pulse overflow-hidden rounded-lg border border-slate-200 bg-white"
      aria-label={label}
    >
      <div className="border-b border-slate-200 bg-slate-50 px-4 py-3">
        <div className="h-4 w-48 rounded bg-slate-200" />
      </div>
      <div className="divide-y divide-slate-100">
        {Array.from({ length: rows }).map((_, idx) => (
          <div key={idx} className="flex items-center gap-4 px-4 py-3">
            <div className="h-3.5 w-28 rounded bg-slate-200" />
            <div className="h-3.5 w-20 rounded bg-slate-100" />
            <div className="h-3.5 w-24 rounded bg-slate-200" />
            <div className="ml-auto h-3.5 w-16 rounded bg-slate-100" />
          </div>
        ))}
      </div>
    </div>
  );
}
