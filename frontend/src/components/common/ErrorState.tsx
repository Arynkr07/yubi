import { AlertTriangle, RefreshCw } from 'lucide-react';

interface ErrorStateProps {
  title?: string;
  message: string;
  errorCode?: string;
  fieldErrors?: Record<string, string>;
  onRetry?: () => void;
}

export function ErrorState({
  title = 'Unable to load data',
  message,
  errorCode,
  fieldErrors,
  onRetry,
}: ErrorStateProps) {
  const fieldEntries = fieldErrors ? Object.entries(fieldErrors) : [];

  return (
    <div
      role="alert"
      className="rounded-lg border border-rose-200 bg-rose-50/70 p-4 text-rose-900"
    >
      <div className="flex items-start gap-3">
        <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-rose-600" />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <h3 className="text-sm font-semibold">{title}</h3>
            {errorCode && (
              <span className="rounded bg-rose-100 px-1.5 py-0.5 font-mono text-[11px] font-medium text-rose-800">
                {errorCode}
              </span>
            )}
          </div>
          <p className="mt-1 text-xs leading-relaxed text-rose-800">
            {message}
          </p>
          {fieldEntries.length > 0 && (
            <ul className="mt-2 list-disc space-y-0.5 pl-4 text-xs text-rose-800">
              {fieldEntries.map(([field, err]) => (
                <li key={field}>
                  <span className="font-mono font-medium">{field}</span>: {err}
                </li>
              ))}
            </ul>
          )}
          {onRetry && (
            <button
              type="button"
              onClick={onRetry}
              className="mt-3 inline-flex items-center gap-1.5 rounded-md border border-rose-300 bg-white px-3 py-1.5 text-xs font-medium text-rose-800 transition hover:bg-rose-50"
            >
              <RefreshCw className="h-3.5 w-3.5" />
              Retry
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
