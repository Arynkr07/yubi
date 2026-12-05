import { useEffect, useMemo, useState } from 'react';
import { Download, Layers, Plus, Search, Trash2 } from 'lucide-react';
import { useBonds } from '../hooks/useBonds';
import { ApiClientError, BULK_MAX_BATCH_SIZE } from '../services/api';
import { bulkPricingService } from '../services/bulkPricingService';
import type { BondResponse } from '../types/bond';
import type { BulkPriceItemResult, BulkPriceResponse } from '../types/bulk';
import type { PriceBondRequest, YieldCurvePoint } from '../types/pricing';
import { KNOWN_MARKET_SNAPSHOTS } from '../utils/constants';
import {
  formatNumber,
  formatPercentFromDecimal,
} from '../utils/formatters';
import { recordSessionActivity } from '../utils/sessionActivity';
import { isValidIsoDate, isValidUuid } from '../utils/validation';
import { ConfirmDialog } from '../components/common/ConfirmDialog';
import { DataTable, type DataTableColumn } from '../components/common/DataTable';
import { EmptyState } from '../components/common/EmptyState';
import { ErrorState } from '../components/common/ErrorState';
import { FormField, INPUT_CLASS } from '../components/common/FormField';
import { LoadingState } from '../components/common/LoadingState';
import { MetricCard } from '../components/common/MetricCard';
import { PageHeader } from '../components/common/PageHeader';
import { StatusBadge } from '../components/common/StatusBadge';
import { useToast } from '../components/common/ToastProvider';

interface BulkPricingProps {
  refreshSignal: number;
}

type YieldMode = 'FLAT_YIELD' | 'SNAPSHOT' | 'INLINE_CURVE';

export function BulkPricing({ refreshSignal }: BulkPricingProps) {
  const { pushToast } = useToast();
  const { bonds, loading: bondsLoading, error: bondsError, reload } = useBonds();

  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [perBondYields, setPerBondYields] = useState<Record<string, string>>(
    {},
  );
  const [searchBonds, setSearchBonds] = useState('');

  const [yieldMode, setYieldMode] = useState<YieldMode>('FLAT_YIELD');
  const [defaultYield, setDefaultYield] = useState('0.0525');
  const [snapshotId, setSnapshotId] = useState(KNOWN_MARKET_SNAPSHOTS[0].id);
  const [curvePoints, setCurvePoints] = useState<YieldCurvePoint[]>([
    { tenorYears: 1, rate: 0.0435 },
    { tenorYears: 5, rate: 0.0465 },
    { tenorYears: 10, rate: 0.049 },
  ]);
  const [settlementOverride, setSettlementOverride] = useState('');
  const [persistResults, setPersistResults] = useState(false);

  const [confirmOpen, setConfirmOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<ApiClientError | null>(null);
  const [bulkResult, setBulkResult] = useState<BulkPriceResponse | null>(null);

  const [statusFilter, setStatusFilter] = useState<'ALL' | 'SUCCESS' | 'FAILED'>(
    'ALL',
  );
  const [resultSearch, setResultSearch] = useState('');

  useEffect(() => {
    if (refreshSignal > 0) {
      void reload();
    }
  }, [refreshSignal, reload]);

  const filteredBonds = useMemo(() => {
    const q = searchBonds.trim().toLowerCase();
    if (!q) return bonds;
    return bonds.filter(
      (b) =>
        (b.bondCode ?? '').toLowerCase().includes(q) ||
        b.id.toLowerCase().includes(q) ||
        b.currency.toLowerCase().includes(q),
    );
  }, [bonds, searchBonds]);

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id],
    );
  };

  const selectAllFiltered = () => {
    const filteredIds = filteredBonds.map((b) => b.id);
    setSelectedIds((prev) => Array.from(new Set([...prev, ...filteredIds])));
  };

  const buildRequestItems = (): PriceBondRequest[] => {
    return selectedIds.map((bondId) => {
      const item: PriceBondRequest = {
        bondId,
        ...(settlementOverride ? { settlementDate: settlementOverride } : {}),
      };

      if (yieldMode === 'FLAT_YIELD') {
        const custom = perBondYields[bondId];
        const raw = custom !== undefined && custom.trim() !== '' ? custom : defaultYield;
        item.yield = Number(raw);
      } else if (yieldMode === 'SNAPSHOT') {
        item.snapshotId = snapshotId.trim();
      } else {
        item.yieldCurve = curvePoints;
      }
      return item;
    });
  };

  const validateBeforeConfirm = () => {
    setSubmitError(null);
    if (selectedIds.length === 0) {
      setSubmitError(
        new ApiClientError({
          message: 'Select at least one registered bond to price.',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }
    if (selectedIds.length > BULK_MAX_BATCH_SIZE) {
      setSubmitError(
        new ApiClientError({
          message: `Batch size (${selectedIds.length}) exceeds backend limit of ${BULK_MAX_BATCH_SIZE} instruments.`,
          status: 400,
          errorCode: 'BULK_BATCH_LIMIT_EXCEEDED',
        }),
      );
      return;
    }
    if (settlementOverride && !isValidIsoDate(settlementOverride)) {
      setSubmitError(
        new ApiClientError({
          message: 'Settlement date override must use YYYY-MM-DD format.',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }
    if (yieldMode === 'FLAT_YIELD') {
      const baseNum = Number(defaultYield);
      if (defaultYield.trim() === '' || Number.isNaN(baseNum)) {
        setSubmitError(
          new ApiClientError({
            message: 'Default yield must be a valid decimal number.',
            status: 400,
            errorCode: 'CLIENT_VALIDATION',
          }),
        );
        return;
      }
    } else if (yieldMode === 'SNAPSHOT' && !isValidUuid(snapshotId)) {
      setSubmitError(
        new ApiClientError({
          message: 'Snapshot ID must be a valid UUID.',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }
    setConfirmOpen(true);
  };

  const executeBulkPricing = async () => {
    setSubmitting(true);
    setSubmitError(null);
    try {
      const items = buildRequestItems();
      const response = await bulkPricingService.priceBulk({
        items,
        persistResults,
      });
      setBulkResult(response);
      setConfirmOpen(false);

      recordSessionActivity({
        operation: 'BULK',
        bondLabel: `${response.totalItems} instruments`,
        status: response.failureCount === 0 ? 'SUCCESS' : 'FAILED',
        summary: `${response.successCount} succeeded · ${response.failureCount} failed · ${response.executionTimeMs} ms`,
      });

      pushToast({
        tone: response.failureCount > 0 ? 'info' : 'success',
        title: 'Bulk valuation finished',
        message: `${response.successCount} succeeded, ${response.failureCount} failed in ${response.executionTimeMs} ms.`,
      });
    } catch (err) {
      const apiErr =
        err instanceof ApiClientError
          ? err
          : new ApiClientError({
              message: 'Bulk pricing request failed',
              status: 0,
              errorCode: 'BULK_ERROR',
            });
      setConfirmOpen(false);
      setSubmitError(apiErr);
      pushToast({
        tone: 'error',
        title: 'Bulk batch rejected',
        message: apiErr.message,
      });
    } finally {
      setSubmitting(false);
    }
  };

  const filteredResults = useMemo(() => {
    if (!bulkResult) return [];
    const q = resultSearch.trim().toLowerCase();
    return bulkResult.results.filter((item) => {
      if (statusFilter !== 'ALL' && item.status !== statusFilter) {
        return false;
      }
      if (!q) return true;
      return (
        (item.bondCode ?? '').toLowerCase().includes(q) ||
        (item.bondId ?? '').toLowerCase().includes(q) ||
        (item.errorCode ?? '').toLowerCase().includes(q) ||
        (item.errorMessage ?? '').toLowerCase().includes(q)
      );
    });
  }, [bulkResult, resultSearch, statusFilter]);

  const exportCsv = () => {
    if (!bulkResult) return;
    const escapeCsv = (val: string | number | null | undefined) => {
      if (val === null || val === undefined) return '';
      const str = String(val);
      return /[",\n]/.test(str) ? `"${str.replace(/"/g, '""')}"` : str;
    };

    const headers = [
      'index',
      'bondId',
      'bondCode',
      'status',
      'currency',
      'settlementDate',
      'yieldSource',
      'yieldApplied',
      'cleanPrice',
      'dirtyPrice',
      'accruedInterest',
      'pricePer100',
      'errorCode',
      'errorMessage',
    ];

    const rows = bulkResult.results.map((r) => [
      r.index,
      r.bondId,
      r.bondCode,
      r.status,
      r.pricing?.currency ?? '',
      r.pricing?.settlementDate ?? '',
      r.pricing?.yieldSource ?? '',
      r.pricing?.yieldApplied ?? '',
      r.pricing?.cleanPrice ?? '',
      r.pricing?.dirtyPrice ?? '',
      r.pricing?.accruedInterest ?? '',
      r.pricing?.pricePer100 ?? '',
      r.errorCode ?? '',
      r.errorMessage ?? '',
    ]);

    const csv = [
      headers.join(','),
      ...rows.map((row) => row.map(escapeCsv).join(',')),
    ].join('\n');

    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `bondiq-bulk-pricing-${new Date().toISOString().slice(0, 19).replace(/:/g, '-')}.csv`;
    link.click();
    URL.revokeObjectURL(url);
  };

  const selectionColumns: DataTableColumn<BondResponse>[] = [
    {
      key: 'select',
      header: 'Pick',
      render: (row) => (
        <input
          type="checkbox"
          checked={selectedIds.includes(row.id)}
          onChange={() => toggleSelect(row.id)}
          onClick={(e) => e.stopPropagation()}
          aria-label={`Select ${row.bondCode || row.id}`}
          className="h-4 w-4 rounded border-slate-300 text-navy-900 focus:ring-navy-700"
        />
      ),
    },
    {
      key: 'bondCode',
      header: 'Bond',
      sortValue: (r) => r.bondCode ?? r.id,
      render: (r) => (
        <div>
          <p className="font-semibold text-slate-900">
            {r.bondCode || r.id.slice(0, 8)}
          </p>
          <p className="font-mono text-[10px] text-slate-500">
            {r.currency} · {formatPercentFromDecimal(r.couponRate, 2)} ·{' '}
            {formatNumber(r.faceValue, 0)}
          </p>
        </div>
      ),
    },
    {
      key: 'maturityDate',
      header: 'Maturity',
      sortValue: (r) => r.maturityDate,
      render: (r) => <span className="font-mono">{r.maturityDate}</span>,
    },
    {
      key: 'yieldOverride',
      header: 'Yield Override (Optional)',
      render: (r) => (
        <input
          type="number"
          step="any"
          disabled={yieldMode !== 'FLAT_YIELD'}
          placeholder={yieldMode === 'FLAT_YIELD' ? defaultYield : 'Curve'}
          value={perBondYields[r.id] ?? ''}
          onClick={(e) => e.stopPropagation()}
          onChange={(e) =>
            setPerBondYields((prev) => ({ ...prev, [r.id]: e.target.value }))
          }
          className="w-24 rounded border border-slate-300 px-2 py-1 font-mono text-xs disabled:bg-slate-100"
        />
      ),
    },
  ];

  const resultColumns: DataTableColumn<BulkPriceItemResult>[] = [
    {
      key: 'index',
      header: '#',
      sortValue: (r) => r.index,
      render: (r) => <span className="font-mono text-slate-500">{r.index}</span>,
    },
    {
      key: 'bondCode',
      header: 'Instrument',
      sortValue: (r) => r.bondCode ?? r.bondId ?? '',
      render: (r) => (
        <div>
          <p className="font-semibold text-slate-900">
            {r.bondCode || 'N/A'}
          </p>
          <p className="font-mono text-[10px] text-slate-500">
            {r.bondId || 'Inline'}
          </p>
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      sortValue: (r) => r.status,
      render: (r) => (
        <StatusBadge
          variant={r.status === 'SUCCESS' ? 'success' : 'danger'}
          dot
        >
          {r.status}
        </StatusBadge>
      ),
    },
    {
      key: 'cleanPrice',
      header: 'Clean Price',
      align: 'right',
      sortValue: (r) => r.pricing?.cleanPrice ?? null,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {r.pricing ? formatNumber(r.pricing.cleanPrice, 6) : '—'}
        </span>
      ),
    },
    {
      key: 'dirtyPrice',
      header: 'Dirty Price',
      align: 'right',
      sortValue: (r) => r.pricing?.dirtyPrice ?? null,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {r.pricing ? formatNumber(r.pricing.dirtyPrice, 6) : '—'}
        </span>
      ),
    },
    {
      key: 'accruedInterest',
      header: 'Accrued',
      align: 'right',
      sortValue: (r) => r.pricing?.accruedInterest ?? null,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {r.pricing ? formatNumber(r.pricing.accruedInterest, 6) : '—'}
        </span>
      ),
    },
    {
      key: 'pricePer100',
      header: 'Per 100',
      align: 'right',
      sortValue: (r) => r.pricing?.pricePer100 ?? null,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {r.pricing ? formatNumber(r.pricing.pricePer100, 4) : '—'}
        </span>
      ),
    },
    {
      key: 'error',
      header: 'Failure Details',
      sortValue: (r) => r.errorCode ?? '',
      render: (r) =>
        r.status === 'FAILED' ? (
          <div className="max-w-xs whitespace-normal text-rose-700">
            <span className="font-mono text-[11px] font-semibold">
              {r.errorCode}
            </span>
            {r.errorMessage && (
              <p className="text-[11px] text-rose-600">{r.errorMessage}</p>
            )}
          </div>
        ) : (
          <span className="text-slate-400">—</span>
        ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Bulk Pricing Workspace"
        description="Concurrent portfolio valuation via bounded Java ExecutorService (POST /api/v1/pricing/bulk) with structured per-item failure reporting."
        badge={
          <StatusBadge
            variant={
              selectedIds.length > BULK_MAX_BATCH_SIZE ? 'danger' : 'navy'
            }
          >
            Selected: {selectedIds.length} / {BULK_MAX_BATCH_SIZE}
          </StatusBadge>
        }
      />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Bond Selection */}
        <div className="space-y-3 rounded-lg border border-slate-200 bg-white p-4 shadow-xs lg:col-span-7">
          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
            <h2 className="text-sm font-semibold text-slate-900">
              1. Select Instruments
            </h2>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={selectAllFiltered}
                className="rounded border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                Select All ({filteredBonds.length})
              </button>
              <button
                type="button"
                onClick={() => setSelectedIds([])}
                className="rounded border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                Clear
              </button>
            </div>
          </div>

          <div className="relative">
            <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={searchBonds}
              onChange={(e) => setSearchBonds(e.target.value)}
              placeholder="Filter bonds by code, currency, or UUID..."
              className="w-full rounded-md border border-slate-300 py-1.5 pr-3 pl-9 text-sm text-slate-900 focus:border-navy-700 focus:outline-none"
            />
          </div>

          {bondsLoading ? (
            <LoadingState variant="table" rows={4} />
          ) : bondsError ? (
            <ErrorState
              message={bondsError.message}
              errorCode={bondsError.errorCode}
              onRetry={() => void reload()}
            />
          ) : (
            <DataTable
              data={filteredBonds}
              columns={selectionColumns}
              rowKey={(r) => r.id}
              onRowClick={(r) => toggleSelect(r.id)}
              maxHeightClass="max-h-80"
            />
          )}
        </div>

        {/* Batch Configuration */}
        <div className="space-y-4 rounded-lg border border-slate-200 bg-white p-5 shadow-xs lg:col-span-5">
          <h2 className="border-b border-slate-200 pb-3 text-sm font-semibold text-slate-900">
            2. Batch Pricing Configuration
          </h2>

          <div className="grid grid-cols-3 gap-1.5 rounded-md border border-slate-200 bg-slate-100 p-1 text-xs">
            {(
              [
                ['FLAT_YIELD', 'Flat Yield'],
                ['SNAPSHOT', 'Snapshot'],
                ['INLINE_CURVE', 'Inline Curve'],
              ] as const
            ).map(([mode, label]) => (
              <button
                key={mode}
                type="button"
                onClick={() => setYieldMode(mode)}
                className={`rounded py-1.5 font-medium transition ${
                  yieldMode === mode
                    ? 'bg-white text-navy-900 shadow-2xs'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          {yieldMode === 'FLAT_YIELD' && (
            <FormField
              label="Default Yield (Decimal)"
              htmlFor="bulk-default-yield"
              hint="Applied to selected bonds without a row-level yield override."
            >
              <input
                id="bulk-default-yield"
                type="number"
                step="any"
                value={defaultYield}
                onChange={(e) => setDefaultYield(e.target.value)}
                className={`${INPUT_CLASS} font-mono`}
              />
            </FormField>
          )}

          {yieldMode === 'SNAPSHOT' && (
            <FormField label="Market Snapshot UUID" htmlFor="bulk-snapshot">
              <select
                id="bulk-snapshot"
                value={snapshotId}
                onChange={(e) => setSnapshotId(e.target.value)}
                className={INPUT_CLASS}
              >
                {KNOWN_MARKET_SNAPSHOTS.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.label}
                  </option>
                ))}
              </select>
            </FormField>
          )}

          {yieldMode === 'INLINE_CURVE' && (
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium text-slate-700">
                  Curve Points
                </span>
                <button
                  type="button"
                  onClick={() =>
                    setCurvePoints((prev) => [
                      ...prev,
                      {
                        tenorYears:
                          prev.length > 0
                            ? prev[prev.length - 1].tenorYears + 1
                            : 1,
                        rate: 0.05,
                      },
                    ])
                  }
                  className="inline-flex items-center gap-1 rounded border border-slate-300 px-2 py-0.5 text-[11px] font-medium"
                >
                  <Plus className="h-3 w-3" /> Add
                </button>
              </div>
              {curvePoints.map((pt, idx) => (
                <div key={idx} className="flex items-center gap-2">
                  <input
                    type="number"
                    step="any"
                    value={pt.tenorYears}
                    onChange={(e) => {
                      const val = Number(e.target.value);
                      setCurvePoints((prev) =>
                        prev.map((p, i) =>
                          i === idx ? { ...p, tenorYears: val } : p,
                        ),
                      );
                    }}
                    className={`${INPUT_CLASS} font-mono`}
                  />
                  <input
                    type="number"
                    step="any"
                    value={pt.rate}
                    onChange={(e) => {
                      const val = Number(e.target.value);
                      setCurvePoints((prev) =>
                        prev.map((p, i) =>
                          i === idx ? { ...p, rate: val } : p,
                        ),
                      );
                    }}
                    className={`${INPUT_CLASS} font-mono`}
                  />
                  <button
                    type="button"
                    disabled={curvePoints.length <= 1}
                    onClick={() =>
                      setCurvePoints((prev) =>
                        prev.filter((_, i) => i !== idx),
                      )
                    }
                    className="p-1 text-slate-400 hover:text-rose-600 disabled:opacity-40"
                    aria-label="Delete point"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              ))}
            </div>
          )}

          <FormField
            label="Settlement Date Override (Optional)"
            htmlFor="bulk-settlement"
          >
            <input
              id="bulk-settlement"
              type="date"
              value={settlementOverride}
              onChange={(e) => setSettlementOverride(e.target.value)}
              className={INPUT_CLASS}
            />
          </FormField>

          <label className="flex items-center gap-2 text-xs text-slate-700">
            <input
              type="checkbox"
              checked={persistResults}
              onChange={(e) => setPersistResults(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-navy-900"
            />
            Persist individual pricing results (`persistResults`)
          </label>

          {submitError && (
            <ErrorState
              title="Bulk Pricing Validation Error"
              message={submitError.message}
              errorCode={submitError.errorCode}
            />
          )}

          <button
            type="button"
            onClick={validateBeforeConfirm}
            disabled={submitting}
            className="flex w-full items-center justify-center gap-2 rounded-md bg-navy-900 px-4 py-2 text-xs font-semibold text-white hover:bg-navy-800 disabled:opacity-50"
          >
            <Layers className="h-4 w-4" />
            Submit Bulk Pricing ({selectedIds.length} instruments)
          </button>
        </div>
      </div>

      {/* Bulk Results */}
      <section className="space-y-4 rounded-lg border border-slate-200 bg-white p-5 shadow-xs">
        <div className="flex flex-col gap-3 border-b border-slate-200 pb-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">
              3. Concurrent Valuation Results
            </h2>
            <p className="text-xs text-slate-500">
              Per-instrument outcomes preserving original batch ordering and
              structured failure diagnostics.
            </p>
          </div>
          {bulkResult && (
            <button
              type="button"
              onClick={exportCsv}
              className="inline-flex items-center gap-1.5 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              <Download className="h-3.5 w-3.5" />
              Export CSV
            </button>
          )}
        </div>

        {!bulkResult ? (
          <EmptyState
            title="No bulk run executed yet"
            description="Select registered bonds above, configure a yield source, and submit a concurrent batch."
          />
        ) : (
          <>
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">
              <MetricCard
                label="Total Submitted"
                value={String(bulkResult.totalItems)}
              />
              <MetricCard
                tone="positive"
                label="Succeeded"
                value={String(bulkResult.successCount)}
              />
              <MetricCard
                tone={bulkResult.failureCount > 0 ? 'negative' : 'default'}
                label="Failed"
                value={String(bulkResult.failureCount)}
              />
              <MetricCard
                label="Concurrency"
                value={`${bulkResult.concurrencyLevel} threads`}
              />
              <MetricCard
                label="Execution Time"
                value={`${bulkResult.executionTimeMs} ms`}
              />
            </div>

            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
              <div className="inline-flex rounded-md border border-slate-200 bg-slate-100 p-0.5 text-xs">
                {(['ALL', 'SUCCESS', 'FAILED'] as const).map((tab) => (
                  <button
                    key={tab}
                    type="button"
                    onClick={() => setStatusFilter(tab)}
                    className={`rounded px-3 py-1 font-medium transition ${
                      statusFilter === tab
                        ? 'bg-white text-navy-900 shadow-2xs'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    {tab}
                  </button>
                ))}
              </div>
              <input
                type="text"
                value={resultSearch}
                onChange={(e) => setResultSearch(e.target.value)}
                placeholder="Filter results by bond code or error..."
                className="w-full rounded-md border border-slate-300 px-3 py-1.5 text-xs sm:w-72"
              />
            </div>

            <DataTable
              data={filteredResults}
              columns={resultColumns}
              rowKey={(r) => String(r.index)}
              defaultSortKey="index"
              maxHeightClass="max-h-96"
            />
          </>
        )}
      </section>

      <ConfirmDialog
        open={confirmOpen}
        title="Confirm Concurrent Bulk Valuation"
        description={`Submit ${selectedIds.length} instrument(s) to POST /api/v1/pricing/bulk using ${yieldMode === 'FLAT_YIELD' ? `flat yield (default ${defaultYield})` : yieldMode === 'SNAPSHOT' ? `snapshot ${snapshotId}` : 'inline yield curve'}?`}
        confirmLabel="Execute Batch"
        loading={submitting}
        onConfirm={() => void executeBulkPricing()}
        onCancel={() => setConfirmOpen(false)}
      />
    </div>
  );
}
