import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Activity, Info } from 'lucide-react';
import { useBonds } from '../hooks/useBonds';
import { analyticsService } from '../services/analyticsService';
import { ApiClientError } from '../services/api';
import type {
  AnalyticsRequest,
  ConvexityResponse,
  DurationResponse,
  SensitivityPoint,
  SensitivityRequest,
  SensitivityResponse,
} from '../types/analytics';
import type { CreateBondRequest } from '../types/bond';
import {
  formatBps,
  formatCurrency,
  formatDate,
  formatNumber,
  formatPercentFromDecimal,
} from '../utils/formatters';
import { recordSessionActivity } from '../utils/sessionActivity';
import { isValidIsoDate } from '../utils/validation';
import { SensitivityChart } from '../components/charts/SensitivityChart';
import { ChartContainer } from '../components/common/ChartContainer';
import { DataTable, type DataTableColumn } from '../components/common/DataTable';
import { EmptyState } from '../components/common/EmptyState';
import { ErrorState } from '../components/common/ErrorState';
import { FormField, INPUT_CLASS } from '../components/common/FormField';
import { LoadingState } from '../components/common/LoadingState';
import { MetricCard } from '../components/common/MetricCard';
import { PageHeader } from '../components/common/PageHeader';
import { StatusBadge } from '../components/common/StatusBadge';
import { useToast } from '../components/common/ToastProvider';
import {
  DEFAULT_INLINE_BOND,
  InlineBondFields,
} from '../components/forms/InlineBondFields';

interface RiskAnalyticsProps {
  refreshSignal: number;
}

const DEFAULT_SHOCKS_INPUT = '-100, -50, -25, 0, 25, 50, 100';

export function RiskAnalytics({ refreshSignal }: RiskAnalyticsProps) {
  const { pushToast } = useToast();
  const [searchParams] = useSearchParams();
  const { bonds, reload } = useBonds();

  const [bondMode, setBondMode] = useState<'REGISTERED' | 'INLINE'>(
    'REGISTERED',
  );
  const [selectedBondId, setSelectedBondId] = useState('');
  const [inlineBond, setInlineBond] =
    useState<CreateBondRequest>(DEFAULT_INLINE_BOND);
  const [yieldInput, setYieldInput] = useState('0.0525');
  const [settlementOverride, setSettlementOverride] = useState('');
  const [shocksInput, setShocksInput] = useState(DEFAULT_SHOCKS_INPUT);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<ApiClientError | null>(null);
  const [duration, setDuration] = useState<DurationResponse | null>(null);
  const [convexity, setConvexity] = useState<ConvexityResponse | null>(null);
  const [sensitivity, setSensitivity] = useState<SensitivityResponse | null>(
    null,
  );

  useEffect(() => {
    if (refreshSignal > 0) {
      void reload();
    }
  }, [refreshSignal, reload]);

  useEffect(() => {
    const paramId = searchParams.get('bondId');
    if (paramId && bonds.some((b) => b.id === paramId)) {
      setBondMode('REGISTERED');
      setSelectedBondId(paramId);
    } else if (!selectedBondId && bonds.length > 0) {
      setSelectedBondId(bonds[0].id);
    }
  }, [bonds, searchParams, selectedBondId]);

  const parseShockList = (): number[] | null => {
    const tokens = shocksInput
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    if (tokens.length === 0) return null;
    const nums = tokens.map((t) => Number(t));
    if (nums.some((n) => !Number.isInteger(n))) {
      return null;
    }
    return nums;
  };

  const handleAnalyze = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    if (bondMode === 'REGISTERED' && !selectedBondId) {
      setError(
        new ApiClientError({
          message: 'Select a registered bond to run risk analytics.',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }

    const parsedYield = Number(yieldInput);
    if (yieldInput.trim() === '' || Number.isNaN(parsedYield)) {
      setError(
        new ApiClientError({
          message: 'Enter a valid numeric annual yield (e.g. 0.0525).',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }

    if (settlementOverride && !isValidIsoDate(settlementOverride)) {
      setError(
        new ApiClientError({
          message: 'Settlement override must follow YYYY-MM-DD format.',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }

    const shocks = parseShockList();
    if (!shocks || shocks.length > 100) {
      setError(
        new ApiClientError({
          message:
            'Provide 1 to 100 comma-separated integer basis-point shocks (e.g. -100, -50, 0, 50, 100).',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }

    const basePayload: AnalyticsRequest = {
      ...(bondMode === 'REGISTERED'
        ? { bondId: selectedBondId }
        : { bond: inlineBond }),
      ...(settlementOverride ? { settlementDate: settlementOverride } : {}),
      yield: parsedYield,
    };

    const sensPayload: SensitivityRequest = {
      ...basePayload,
      shockBpsList: shocks,
    };

    setLoading(true);
    try {
      const [durRes, convRes, sensRes] = await Promise.all([
        analyticsService.calculateDuration(basePayload),
        analyticsService.calculateConvexity(basePayload),
        analyticsService.calculateSensitivity(sensPayload),
      ]);
      setDuration(durRes);
      setConvexity(convRes);
      setSensitivity(sensRes);

      recordSessionActivity({
        operation: 'DURATION',
        bondLabel: durRes.bondCode || durRes.bondId || 'Inline Bond',
        currency: durRes.currency,
        status: 'SUCCESS',
        summary: `ModDur ${formatNumber(durRes.modifiedDuration, 4)} · Conv ${formatNumber(convRes.convexity, 4)}`,
      });
      pushToast({
        tone: 'success',
        title: 'Risk analytics updated',
        message: `Duration, convexity, and ${sensRes.scenarios.length} sensitivity scenarios computed.`,
      });
    } catch (err) {
      const apiErr =
        err instanceof ApiClientError
          ? err
          : new ApiClientError({
              message: 'Failed to execute risk analytics',
              status: 0,
              errorCode: 'ANALYTICS_ERROR',
            });
      setError(apiErr);
      pushToast({
        tone: 'error',
        title: 'Analytics request failed',
        message: apiErr.message,
      });
    } finally {
      setLoading(false);
    }
  };

  const scenarioColumns: DataTableColumn<SensitivityPoint>[] = [
    {
      key: 'shockBps',
      header: 'Shock (bps)',
      sortValue: (r) => r.shockBps,
      render: (r) => (
        <StatusBadge
          variant={
            r.shockBps < 0
              ? 'success'
              : r.shockBps > 0
                ? 'danger'
                : 'neutral'
          }
        >
          {formatBps(r.shockBps)}
        </StatusBadge>
      ),
    },
    {
      key: 'shockedYield',
      header: 'Shocked Yield',
      align: 'right',
      sortValue: (r) => r.shockedYield,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {formatPercentFromDecimal(r.shockedYield, 4)}
        </span>
      ),
    },
    {
      key: 'cleanPrice',
      header: 'Clean Price',
      align: 'right',
      sortValue: (r) => r.cleanPrice,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {formatNumber(r.cleanPrice, 4)}
        </span>
      ),
    },
    {
      key: 'dirtyPrice',
      header: 'Dirty Price',
      align: 'right',
      sortValue: (r) => r.dirtyPrice,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {formatNumber(r.dirtyPrice, 4)}
        </span>
      ),
    },
    {
      key: 'priceChange',
      header: 'Exact ΔP',
      align: 'right',
      sortValue: (r) => r.priceChange,
      render: (r) => (
        <span
          className={`font-mono font-semibold tabular-nums ${
            r.priceChange > 0
              ? 'text-emerald-700'
              : r.priceChange < 0
                ? 'text-rose-700'
                : 'text-slate-600'
          }`}
        >
          {r.priceChange > 0 ? '+' : ''}
          {formatNumber(r.priceChange, 4)}
        </span>
      ),
    },
    {
      key: 'percentageChange',
      header: '% Change',
      align: 'right',
      sortValue: (r) => r.percentageChange,
      render: (r) => (
        <span
          className={`font-mono tabular-nums ${
            r.percentageChange > 0
              ? 'text-emerald-700'
              : r.percentageChange < 0
                ? 'text-rose-700'
                : 'text-slate-600'
          }`}
        >
          {r.percentageChange > 0 ? '+' : ''}
          {formatNumber(r.percentageChange, 4)}%
        </span>
      ),
    },
    {
      key: 'taylorApproximatedChange',
      header: 'Taylor ΔP',
      align: 'right',
      sortValue: (r) => r.taylorApproximatedChange,
      render: (r) => (
        <span className="font-mono text-slate-600 tabular-nums">
          {r.taylorApproximatedChange > 0 ? '+' : ''}
          {formatNumber(r.taylorApproximatedChange, 4)}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Risk Analytics"
        description="Analytical Macaulay & Modified duration, PV01, convexity, and full-revaluation yield sensitivity scenarios."
        badge={<StatusBadge variant="navy">Analytical & Full Reval</StatusBadge>}
      />

      {/* Parameters Form */}
      <form
        onSubmit={handleAnalyze}
        className="space-y-4 rounded-lg border border-slate-200 bg-white p-5 shadow-xs"
      >
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-3">
          <h2 className="text-sm font-semibold text-slate-900">
            Analytics Parameters
          </h2>
          <div className="inline-flex rounded-md border border-slate-200 bg-slate-100 p-0.5 text-xs">
            <button
              type="button"
              onClick={() => setBondMode('REGISTERED')}
              className={`rounded px-2.5 py-1 font-medium transition ${
                bondMode === 'REGISTERED'
                  ? 'bg-white text-navy-900 shadow-2xs'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              Registered Bond
            </button>
            <button
              type="button"
              onClick={() => setBondMode('INLINE')}
              className={`rounded px-2.5 py-1 font-medium transition ${
                bondMode === 'INLINE'
                  ? 'bg-white text-navy-900 shadow-2xs'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              Inline Spec
            </button>
          </div>
        </div>

        {bondMode === 'INLINE' && (
          <InlineBondFields value={inlineBond} onChange={setInlineBond} />
        )}

        <div className="grid grid-cols-1 gap-4 md:grid-cols-4">
          {bondMode === 'REGISTERED' && (
            <div className="md:col-span-2">
              <FormField label="Registered Bond" htmlFor="analytics-bond" required>
                <select
                  id="analytics-bond"
                  value={selectedBondId}
                  onChange={(e) => setSelectedBondId(e.target.value)}
                  className={INPUT_CLASS}
                >
                  {bonds.map((b) => (
                    <option key={b.id} value={b.id}>
                      {(b.bondCode || b.id.slice(0, 8)) +
                        ` — ${b.currency} (${(b.couponRate * 100).toFixed(2)}% ${b.couponFrequency}, mat ${b.maturityDate})`}
                    </option>
                  ))}
                </select>
              </FormField>
            </div>
          )}

          <FormField
            label="Base Yield (Decimal)"
            htmlFor="analytics-yield"
            required
            hint={
              yieldInput !== '' && !Number.isNaN(Number(yieldInput))
                ? formatPercentFromDecimal(Number(yieldInput), 4)
                : undefined
            }
          >
            <input
              id="analytics-yield"
              type="number"
              step="any"
              value={yieldInput}
              onChange={(e) => setYieldInput(e.target.value)}
              className={`${INPUT_CLASS} font-mono`}
            />
          </FormField>

          <FormField
            label="Settlement Override"
            htmlFor="analytics-settlement"
            hint="Optional YYYY-MM-DD"
          >
            <input
              id="analytics-settlement"
              type="date"
              value={settlementOverride}
              onChange={(e) => setSettlementOverride(e.target.value)}
              className={INPUT_CLASS}
            />
          </FormField>
        </div>

        <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
          <div className="flex-1">
            <FormField
              label="Basis-Point Shocks (comma-separated integers)"
              htmlFor="analytics-shocks"
            >
              <input
                id="analytics-shocks"
                type="text"
                value={shocksInput}
                onChange={(e) => setShocksInput(e.target.value)}
                className={`${INPUT_CLASS} font-mono`}
              />
            </FormField>
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setShocksInput(DEFAULT_SHOCKS_INPUT)}
              className="rounded-md border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              Reset Shocks
            </button>
            <button
              type="submit"
              disabled={loading}
              className="inline-flex items-center gap-2 rounded-md bg-navy-900 px-4 py-2 text-xs font-semibold text-white hover:bg-navy-800 disabled:opacity-50"
            >
              <Activity className="h-4 w-4" />
              {loading ? 'Calculating...' : 'Run Risk Analysis'}
            </button>
          </div>
        </div>

        {error && (
          <ErrorState
            title="Risk Analytics Error"
            message={error.message}
            errorCode={error.errorCode}
            fieldErrors={error.fieldErrors}
          />
        )}
      </form>

      {loading ? (
        <LoadingState variant="cards" rows={4} />
      ) : !duration || !convexity || !sensitivity ? (
        <EmptyState
          title="No risk metrics computed yet"
          description="Select an instrument, specify a base yield and shock ladder, and click Run Risk Analysis."
        />
      ) : (
        <>
          {/* Duration & Convexity Cards */}
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <section className="rounded-lg border border-slate-200 bg-white p-5 shadow-xs lg:col-span-7">
              <div className="flex items-center justify-between border-b border-slate-200 pb-3">
                <h2 className="text-sm font-semibold text-slate-900">
                  Duration & Dollar Sensitivity
                </h2>
                <span className="font-mono text-xs text-slate-500">
                  Settlement {formatDate(duration.settlementDate)} · Yield{' '}
                  {formatPercentFromDecimal(duration.yield, 4)}
                </span>
              </div>
              <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-3">
                <MetricCard
                  size="lg"
                  tone="primary"
                  label="Macaulay Duration"
                  value={`${formatNumber(duration.macaulayDuration, 6)} yrs`}
                  hint="PV-weighted cash-flow horizon"
                />
                <MetricCard
                  size="lg"
                  tone="primary"
                  label="Modified Duration"
                  value={formatNumber(duration.modifiedDuration, 6)}
                  hint="First-order yield sensitivity"
                />
                <MetricCard
                  size="lg"
                  tone="positive"
                  label="PV01 (1 bp value)"
                  value={formatCurrency(duration.pv01, duration.currency, 6)}
                  hint="Price move per 0.01% yield shift"
                />
              </div>
              <div className="mt-3 grid grid-cols-2 gap-3">
                <MetricCard
                  label="Base Clean Price"
                  value={formatCurrency(
                    duration.cleanPrice,
                    duration.currency,
                    6,
                  )}
                />
                <MetricCard
                  label="Base Dirty Price"
                  value={formatCurrency(
                    duration.dirtyPrice,
                    duration.currency,
                    6,
                  )}
                />
              </div>
            </section>

            <section className="flex flex-col justify-between rounded-lg border border-slate-200 bg-white p-5 shadow-xs lg:col-span-5">
              <div>
                <div className="flex items-center justify-between border-b border-slate-200 pb-3">
                  <h2 className="text-sm font-semibold text-slate-900">
                    Convexity Profile
                  </h2>
                  <StatusBadge variant="navy">{convexity.currency}</StatusBadge>
                </div>
                <div className="mt-4 grid grid-cols-2 gap-3">
                  <MetricCard
                    size="lg"
                    tone="primary"
                    label="Analytical Convexity"
                    value={formatNumber(convexity.convexity, 6)}
                  />
                  <MetricCard
                    size="lg"
                    label="Modified Duration"
                    value={formatNumber(convexity.modifiedDuration, 6)}
                  />
                </div>
              </div>

              <div className="mt-4 flex items-start gap-2.5 rounded-md border border-slate-200 bg-slate-50 p-3.5 text-xs leading-relaxed text-slate-600">
                <Info className="mt-0.5 h-4 w-4 shrink-0 text-navy-700" />
                <p>
                  A positive convexity of{' '}
                  <strong className="font-mono text-slate-900">
                    {formatNumber(convexity.convexity, 4)}
                  </strong>{' '}
                  quantifies the second-order curvature of the price-yield curve:
                  when yields fall, prices appreciate more than linear modified
                  duration ({formatNumber(convexity.modifiedDuration, 4)}) alone
                  predicts, and when yields rise, prices decline less.
                </p>
              </div>
            </section>
          </div>

          {/* Sensitivity Chart + Table */}
          <div className="grid grid-cols-1 gap-6 xl:grid-cols-12">
            <div className="xl:col-span-6">
              <ChartContainer
                title="Yield Shock Sensitivity Curve"
                subtitle={`Full-revaluation shocked Clean & Dirty prices (${sensitivity.currency}) vs base clean price (${formatNumber(sensitivity.baseCleanPrice, 4)})`}
                heightClass="h-80"
              >
                <SensitivityChart
                  baseCleanPrice={sensitivity.baseCleanPrice}
                  baseDirtyPrice={sensitivity.baseDirtyPrice}
                  currency={sensitivity.currency}
                  scenarios={sensitivity.scenarios}
                />
              </ChartContainer>
            </div>

            <div className="space-y-3 rounded-lg border border-slate-200 bg-white p-4 shadow-xs xl:col-span-6">
              <div>
                <h2 className="text-sm font-semibold text-slate-900">
                  Basis-Point Scenario Table
                </h2>
                <p className="mt-0.5 text-xs text-slate-500">
                  Exact full-revaluation price changes vs 2nd-order Taylor
                  approximation returned by POST /api/v1/analytics/sensitivity.
                </p>
              </div>
              <DataTable
                data={sensitivity.scenarios}
                columns={scenarioColumns}
                rowKey={(r) => String(r.shockBps)}
                defaultSortKey="shockBps"
                maxHeightClass="max-h-80"
              />
            </div>
          </div>
        </>
      )}
    </div>
  );
}
