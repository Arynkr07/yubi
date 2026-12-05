import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  Calculator,
  Database,
  Layers,
  Plus,
  TrendingUp,
} from 'lucide-react';
import { useBonds } from '../hooks/useBonds';
import { useSessionActivity } from '../hooks/useSessionActivity';
import { ApiClientError } from '../services/api';
import { pricingService } from '../services/pricingService';
import type { SessionActivityItem } from '../types/api';
import type { PriceBondResponse } from '../types/pricing';
import { KNOWN_MARKET_SNAPSHOTS } from '../utils/constants';
import {
  formatCurrency,
  formatDate,
  formatDateTime,
  formatDayCount,
  formatFrequency,
  formatNumber,
  formatPercentFromDecimal,
} from '../utils/formatters';
import { MaturityDistributionChart } from '../components/charts/MaturityDistributionChart';
import { YieldCurveChart } from '../components/charts/YieldCurveChart';
import { ChartContainer } from '../components/common/ChartContainer';
import { DataTable, type DataTableColumn } from '../components/common/DataTable';
import { EmptyState } from '../components/common/EmptyState';
import { ErrorState } from '../components/common/ErrorState';
import { LoadingState } from '../components/common/LoadingState';
import { PageHeader } from '../components/common/PageHeader';
import { StatCard } from '../components/common/StatCard';
import { StatusBadge } from '../components/common/StatusBadge';

interface DashboardProps {
  refreshSignal: number;
}

export function Dashboard({ refreshSignal }: DashboardProps) {
  const navigate = useNavigate();
  const { bonds, loading, error, reload } = useBonds();
  const sessionActivity = useSessionActivity();

  const [selectedSnapshotIdx, setSelectedSnapshotIdx] = useState(0);
  const [curveLoading, setCurveLoading] = useState(false);
  const [curveError, setCurveError] = useState<ApiClientError | null>(null);
  const [curvePricing, setCurvePricing] = useState<PriceBondResponse | null>(
    null,
  );

  const loadYieldCurveFromBackend = useCallback(async () => {
    const preset = KNOWN_MARKET_SNAPSHOTS[selectedSnapshotIdx];
    const matchingBond =
      bonds.find((b) => b.id === preset.sampleBondId) ??
      bonds.find((b) => b.currency === preset.currency && b.couponFrequency !== 'ZERO');

    if (!matchingBond) {
      setCurvePricing(null);
      setCurveError(null);
      return;
    }

    setCurveLoading(true);
    setCurveError(null);
    try {
      const response = await pricingService.priceBond({
        bondId: matchingBond.id,
        snapshotId: preset.id,
      });
      setCurvePricing(response);
    } catch (err) {
      setCurvePricing(null);
      setCurveError(
        err instanceof ApiClientError
          ? err
          : new ApiClientError({
              message: 'Unable to query market-data snapshot curve',
              status: 0,
              errorCode: 'CURVE_LOAD_ERROR',
            }),
      );
    } finally {
      setCurveLoading(false);
    }
  }, [bonds, selectedSnapshotIdx]);

  useEffect(() => {
    if (refreshSignal > 0) {
      void reload();
    }
  }, [refreshSignal, reload]);

  useEffect(() => {
    if (bonds.length > 0) {
      void loadYieldCurveFromBackend();
    } else {
      setCurvePricing(null);
    }
  }, [bonds, loadYieldCurveFromBackend]);

  const latestBond = useMemo(() => {
    if (bonds.length === 0) return null;
    return [...bonds].sort((a, b) =>
      b.createdAt.localeCompare(a.createdAt),
    )[0];
  }, [bonds]);

  const distinctCurrencies = useMemo(() => {
    return Array.from(new Set(bonds.map((b) => b.currency))).sort();
  }, [bonds]);

  const latestSessionCurve = useMemo(() => {
    return sessionActivity.find((item) => Boolean(item.curveSnapshot))
      ?.curveSnapshot;
  }, [sessionActivity]);

  const displayedCurvePoints =
    curvePricing?.cashFlowValuations ?? latestSessionCurve?.points ?? [];
  const displayedCurveLabel = curvePricing
    ? `${curvePricing.yieldSource} via ${curvePricing.bondCode || 'bond'}`
    : latestSessionCurve?.label;

  const activityColumns: DataTableColumn<SessionActivityItem>[] = [
    {
      key: 'timestamp',
      header: 'Timestamp',
      sortValue: (r) => r.timestamp,
      render: (r) => (
        <span className="font-mono text-[11px] text-slate-500">
          {formatDateTime(r.timestamp)}
        </span>
      ),
    },
    {
      key: 'operation',
      header: 'Operation',
      sortValue: (r) => r.operation,
      render: (r) => <StatusBadge variant="navy">{r.operation}</StatusBadge>,
    },
    {
      key: 'bondLabel',
      header: 'Instrument',
      sortValue: (r) => r.bondLabel,
      render: (r) => (
        <span className="font-medium text-slate-900">{r.bondLabel}</span>
      ),
    },
    {
      key: 'summary',
      header: 'Result Summary',
      render: (r) => <span className="font-mono text-xs">{r.summary}</span>,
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
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Executive Overview"
        description="Live portfolio summary and deterministic fixed-income pricing metrics backed directly by the Bond Pricing Engine."
        actions={
          <>
            <button
              type="button"
              onClick={() => navigate('/bonds?new=1')}
              className="inline-flex items-center gap-1.5 rounded-md border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              <Plus className="h-3.5 w-3.5" />
              Register Bond
            </button>
            <button
              type="button"
              onClick={() => navigate('/pricing')}
              className="inline-flex items-center gap-1.5 rounded-md bg-navy-900 px-3.5 py-2 text-xs font-medium text-white hover:bg-navy-800"
            >
              <Calculator className="h-3.5 w-3.5" />
              Open Pricing Workspace
            </button>
          </>
        }
      />

      {loading ? (
        <LoadingState variant="cards" rows={4} />
      ) : error ? (
        <ErrorState
          title="Unable to connect to Bond Pricing Engine"
          message={error.message}
          errorCode={error.errorCode}
          onRetry={() => void reload()}
        />
      ) : (
        <>
          {/* KPI Summary Row (Derived purely from fetched records & session calls) */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard
              label="Registered Bonds"
              value={bonds.length}
              sublabel={
                distinctCurrencies.length > 0
                  ? `Currencies: ${distinctCurrencies.join(', ')}`
                  : 'No instruments registered'
              }
              accent="navy"
              icon={<Database className="h-4 w-4" />}
            />
            <StatCard
              label="Latest Registered Bond"
              value={latestBond?.bondCode || (latestBond ? latestBond.id.slice(0, 8) : '—')}
              sublabel={
                latestBond
                  ? `Matures ${formatDate(latestBond.maturityDate)} · ${formatPercentFromDecimal(latestBond.couponRate, 2)}`
                  : 'Register a bond to inspect'
              }
              icon={<TrendingUp className="h-4 w-4" />}
            />
            <StatCard
              label="Session Valuations"
              value={sessionActivity.length}
              sublabel={
                sessionActivity.length > 0
                  ? `Last: ${sessionActivity[0].operation} (${sessionActivity[0].status})`
                  : 'No pricing calls run in this session'
              }
              accent="emerald"
              icon={<Calculator className="h-4 w-4" />}
            />
            <StatCard
              label="Active Snapshot Curve"
              value={
                curvePricing
                  ? `${curvePricing.cashFlowValuations.length} pts`
                  : 'Unavailable'
              }
              sublabel={
                curvePricing
                  ? `${curvePricing.currency} interpolated clean ${formatNumber(curvePricing.cleanPrice, 2)}`
                  : 'No snapshot curve loaded'
              }
              icon={<Layers className="h-4 w-4" />}
            />
          </div>

          {/* Charts Row */}
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <div className="lg:col-span-7">
              <ChartContainer
                title="Yield Curve Interpolation (Backend Snapshot)"
                subtitle={
                  displayedCurveLabel
                    ? `Real cash-flow discount rates returned by backend (${displayedCurveLabel})`
                    : 'Interpolated spot/zero rates returned from backend snapshot valuation'
                }
                actions={
                  <div className="inline-flex rounded-md border border-slate-200 bg-slate-100 p-0.5 text-xs">
                    {KNOWN_MARKET_SNAPSHOTS.map((snap, idx) => (
                      <button
                        key={snap.id}
                        type="button"
                        onClick={() => setSelectedSnapshotIdx(idx)}
                        className={`rounded px-2.5 py-1 font-medium transition ${
                          selectedSnapshotIdx === idx
                            ? 'bg-white text-navy-900 shadow-2xs'
                            : 'text-slate-600 hover:text-slate-900'
                        }`}
                      >
                        {snap.currency} Curve
                      </button>
                    ))}
                  </div>
                }
              >
                {curveLoading ? (
                  <LoadingState variant="panel" />
                ) : curveError ? (
                  <ErrorState
                    title="Snapshot Curve Unavailable"
                    message={curveError.message}
                    errorCode={curveError.errorCode}
                    onRetry={() => void loadYieldCurveFromBackend()}
                  />
                ) : displayedCurvePoints.length === 0 ? (
                  <EmptyState
                    title="No yield curve data loaded"
                    description="No matching bond or snapshot curve was returned by the backend. Run a snapshot or inline-curve pricing valuation in Bond Pricing."
                  />
                ) : (
                  <YieldCurveChart points={displayedCurvePoints} />
                )}
              </ChartContainer>
            </div>

            <div className="lg:col-span-5">
              <ChartContainer
                title="Bond Maturity Overview"
                subtitle="Distribution of registered bonds grouped by maturity year"
              >
                {bonds.length === 0 ? (
                  <EmptyState
                    title="No maturity data"
                    description="Register at least one bond to display the maturity distribution."
                  />
                ) : (
                  <MaturityDistributionChart bonds={bonds} />
                )}
              </ChartContainer>
            </div>
          </div>

          {/* Latest Bond Details + Recent Pricing Activity */}
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <section className="rounded-lg border border-slate-200 bg-white p-5 shadow-xs lg:col-span-5">
              <div className="flex items-center justify-between border-b border-slate-200 pb-3">
                <h2 className="text-sm font-semibold text-slate-900">
                  Latest Bond Information
                </h2>
                {latestBond && (
                  <button
                    type="button"
                    onClick={() => navigate(`/pricing?bondId=${latestBond.id}`)}
                    className="inline-flex items-center gap-1 text-xs font-medium text-navy-800 hover:underline"
                  >
                    Price Now <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                )}
              </div>

              {!latestBond ? (
                <div className="mt-4">
                  <EmptyState
                    title="No bonds registered"
                    description="Create a bond in the Bond Registry to view instrument metadata here."
                  />
                </div>
              ) : (
                <dl className="mt-4 space-y-2.5 text-xs">
                  <div className="flex justify-between border-b border-slate-100 pb-1.5">
                    <dt className="text-slate-500">Identifier</dt>
                    <dd className="font-semibold text-slate-900">
                      {latestBond.bondCode || latestBond.id}
                    </dd>
                  </div>
                  <div className="flex justify-between border-b border-slate-100 pb-1.5">
                    <dt className="text-slate-500">Face / Redemption</dt>
                    <dd className="font-mono text-slate-900">
                      {formatCurrency(
                        latestBond.faceValue,
                        latestBond.currency,
                      )}{' '}
                      /{' '}
                      {formatCurrency(
                        latestBond.redemptionValue,
                        latestBond.currency,
                      )}
                    </dd>
                  </div>
                  <div className="flex justify-between border-b border-slate-100 pb-1.5">
                    <dt className="text-slate-500">Coupon & Frequency</dt>
                    <dd className="font-medium text-slate-900">
                      {formatPercentFromDecimal(latestBond.couponRate, 3)} ·{' '}
                      {formatFrequency(latestBond.couponFrequency)}
                    </dd>
                  </div>
                  <div className="flex justify-between border-b border-slate-100 pb-1.5">
                    <dt className="text-slate-500">Day-Count Convention</dt>
                    <dd className="font-medium text-slate-900">
                      {formatDayCount(latestBond.dayCountConvention)}
                    </dd>
                  </div>
                  <div className="flex justify-between border-b border-slate-100 pb-1.5">
                    <dt className="text-slate-500">Issue → Maturity</dt>
                    <dd className="font-mono text-slate-900">
                      {formatDate(latestBond.issueDate)} →{' '}
                      {formatDate(latestBond.maturityDate)}
                    </dd>
                  </div>
                  <div className="flex justify-between">
                    <dt className="text-slate-500">Default Settlement</dt>
                    <dd className="font-mono text-slate-900">
                      {formatDate(latestBond.settlementDate)}
                    </dd>
                  </div>
                </dl>
              )}
            </section>

            <section className="space-y-3 rounded-lg border border-slate-200 bg-white p-5 shadow-xs lg:col-span-7">
              <div className="flex items-center justify-between">
                <div>
                  <h2 className="text-sm font-semibold text-slate-900">
                    Recent Pricing Activity
                  </h2>
                  <p className="text-xs text-slate-500">
                    Live log of valuations, YTM solves, analytics, and bulk batches
                    executed during this session.
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => navigate('/bulk-pricing')}
                  className="inline-flex items-center gap-1 text-xs font-medium text-navy-800 hover:underline"
                >
                  Bulk Pricing <ArrowRight className="h-3.5 w-3.5" />
                </button>
              </div>

              {sessionActivity.length === 0 ? (
                <EmptyState
                  title="No pricing activity recorded in this session"
                  description="The backend does not expose a history query endpoint; execute a pricing, YTM, or bulk batch call to inspect live results here."
                  action={
                    <button
                      type="button"
                      onClick={() => navigate('/pricing')}
                      className="rounded-md bg-navy-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-navy-800"
                    >
                      Run First Valuation
                    </button>
                  }
                />
              ) : (
                <DataTable
                  data={sessionActivity}
                  columns={activityColumns}
                  rowKey={(r) => r.id}
                  maxHeightClass="max-h-64"
                />
              )}
            </section>
          </div>
        </>
      )}
    </div>
  );
}
