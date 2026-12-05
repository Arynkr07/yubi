import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  ArrowRight,
  CalendarClock,
  FileSpreadsheet,
  Plus,
  Search,
} from 'lucide-react';
import { bondService } from '../services/bondService';
import { ApiClientError } from '../services/api';
import { useBonds } from '../hooks/useBonds';
import type {
  BondResponse,
  CashFlowItem,
  CashFlowScheduleResponse,
  CouponFrequency,
} from '../types/bond';
import { COUPON_FREQUENCY_LABELS } from '../utils/constants';
import {
  formatCurrency,
  formatDate,
  formatDateTime,
  formatDayCount,
  formatFrequency,
  formatNumber,
  formatPercentFromDecimal,
} from '../utils/formatters';
import { DataTable, type DataTableColumn } from '../components/common/DataTable';
import { EmptyState } from '../components/common/EmptyState';
import { ErrorState } from '../components/common/ErrorState';
import { LoadingState } from '../components/common/LoadingState';
import { MetricCard } from '../components/common/MetricCard';
import { PageHeader } from '../components/common/PageHeader';
import { StatusBadge } from '../components/common/StatusBadge';
import { BondCreateModal } from '../components/forms/BondCreateModal';

interface BondRegistryProps {
  refreshSignal: number;
}

export function BondRegistry({ refreshSignal }: BondRegistryProps) {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const { bonds, loading, error, reload } = useBonds();

  const [search, setSearch] = useState('');
  const [currencyFilter, setCurrencyFilter] = useState('ALL');
  const [frequencyFilter, setFrequencyFilter] = useState<'ALL' | CouponFrequency>('ALL');
  const [createOpen, setCreateOpen] = useState(
    () => searchParams.get('new') === '1',
  );

  const [selectedBondId, setSelectedBondId] = useState<string | null>(null);
  const [detailBond, setDetailBond] = useState<BondResponse | null>(null);
  const [schedule, setSchedule] = useState<CashFlowScheduleResponse | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState<ApiClientError | null>(null);

  useEffect(() => {
    if (refreshSignal > 0) {
      void reload();
    }
  }, [refreshSignal, reload]);

  useEffect(() => {
    if (searchParams.get('new') === '1') {
      setCreateOpen(true);
      setSearchParams({}, { replace: true });
    }
  }, [searchParams, setSearchParams]);

  const currencies = useMemo(() => {
    return Array.from(new Set(bonds.map((b) => b.currency))).sort();
  }, [bonds]);

  const filteredBonds = useMemo(() => {
    const query = search.trim().toLowerCase();
    return bonds.filter((bond) => {
      if (currencyFilter !== 'ALL' && bond.currency !== currencyFilter) {
        return false;
      }
      if (
        frequencyFilter !== 'ALL' &&
        bond.couponFrequency !== frequencyFilter
      ) {
        return false;
      }
      if (!query) return true;
      return (
        (bond.bondCode ?? '').toLowerCase().includes(query) ||
        bond.id.toLowerCase().includes(query) ||
        bond.currency.toLowerCase().includes(query)
      );
    });
  }, [bonds, currencyFilter, frequencyFilter, search]);

  const loadBondDetails = async (bondId: string) => {
    setSelectedBondId(bondId);
    setDetailLoading(true);
    setDetailError(null);
    try {
      const [bondRes, scheduleRes] = await Promise.all([
        bondService.getBond(bondId),
        bondService.getBondCashFlows(bondId),
      ]);
      setDetailBond(bondRes);
      setSchedule(scheduleRes);
    } catch (err) {
      setDetailError(
        err instanceof ApiClientError
          ? err
          : new ApiClientError({
              message: 'Failed to load bond details and cash flows',
              status: 0,
              errorCode: 'DETAIL_LOAD_ERROR',
            }),
      );
    } finally {
      setDetailLoading(false);
    }
  };

  useEffect(() => {
    if (!selectedBondId && bonds.length > 0) {
      void loadBondDetails(bonds[0].id);
    }
  }, [bonds, selectedBondId]);

  const bondColumns: DataTableColumn<BondResponse>[] = [
    {
      key: 'bondCode',
      header: 'Identifier',
      sortValue: (row) => row.bondCode ?? row.id,
      render: (row) => (
        <div>
          <p className="font-semibold text-slate-900">
            {row.bondCode || 'Unnamed Bond'}
          </p>
          <p className="font-mono text-[10px] text-slate-500">
            {row.id.slice(0, 13)}…
          </p>
        </div>
      ),
    },
    {
      key: 'currency',
      header: 'CCY',
      sortValue: (row) => row.currency,
      render: (row) => <StatusBadge variant="navy">{row.currency}</StatusBadge>,
    },
    {
      key: 'faceValue',
      header: 'Face Value',
      align: 'right',
      sortValue: (row) => row.faceValue,
      render: (row) => (
        <span className="font-mono tabular-nums">
          {formatNumber(row.faceValue, 2)}
        </span>
      ),
    },
    {
      key: 'couponRate',
      header: 'Coupon',
      align: 'right',
      sortValue: (row) => row.couponRate,
      render: (row) => (
        <span className="font-mono tabular-nums">
          {formatPercentFromDecimal(row.couponRate, 3)}
        </span>
      ),
    },
    {
      key: 'couponFrequency',
      header: 'Frequency',
      sortValue: (row) => row.couponFrequency,
      render: (row) => formatFrequency(row.couponFrequency),
    },
    {
      key: 'dayCountConvention',
      header: 'Day Count',
      sortValue: (row) => row.dayCountConvention,
      render: (row) => formatDayCount(row.dayCountConvention),
    },
    {
      key: 'maturityDate',
      header: 'Maturity',
      sortValue: (row) => row.maturityDate,
      render: (row) => (
        <span className="font-mono tabular-nums">
          {formatDate(row.maturityDate)}
        </span>
      ),
    },
  ];

  const cashFlowColumns: DataTableColumn<CashFlowItem>[] = [
    {
      key: 'periodNumber',
      header: '#',
      sortValue: (row) => row.periodNumber,
      render: (row) => (
        <span className="font-mono text-slate-500">{row.periodNumber}</span>
      ),
    },
    {
      key: 'accrualStartDate',
      header: 'Accrual Start',
      sortValue: (row) => row.accrualStartDate,
      render: (row) => (
        <span className="font-mono">{formatDate(row.accrualStartDate)}</span>
      ),
    },
    {
      key: 'accrualEndDate',
      header: 'Accrual End',
      sortValue: (row) => row.accrualEndDate,
      render: (row) => (
        <span className="font-mono">{formatDate(row.accrualEndDate)}</span>
      ),
    },
    {
      key: 'paymentDate',
      header: 'Payment Date',
      sortValue: (row) => row.paymentDate,
      render: (row) => (
        <span className="font-mono font-medium text-slate-900">
          {formatDate(row.paymentDate)}
        </span>
      ),
    },
    {
      key: 'couponAmount',
      header: 'Coupon',
      align: 'right',
      sortValue: (row) => row.couponAmount,
      render: (row) => (
        <span className="font-mono tabular-nums">
          {formatNumber(row.couponAmount, 4)}
        </span>
      ),
    },
    {
      key: 'principalAmount',
      header: 'Principal',
      align: 'right',
      sortValue: (row) => row.principalAmount,
      render: (row) => (
        <span className="font-mono tabular-nums">
          {formatNumber(row.principalAmount, 2)}
        </span>
      ),
    },
    {
      key: 'totalAmount',
      header: 'Total Cash Flow',
      align: 'right',
      sortValue: (row) => row.totalAmount,
      render: (row) => (
        <span className="font-mono font-semibold text-navy-900 tabular-nums">
          {formatNumber(row.totalAmount, 4)}
        </span>
      ),
    },
    {
      key: 'irregularPeriod',
      header: 'Period Type',
      render: (row) =>
        row.irregularPeriod ? (
          <StatusBadge variant="warning">Stub</StatusBadge>
        ) : (
          <StatusBadge variant="neutral">Regular</StatusBadge>
        ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Bond Registry"
        description="Inspect persisted fixed-income instruments, register new bonds, and generate deterministic cash-flow schedules."
        badge={<StatusBadge variant="navy">{bonds.length} Instruments</StatusBadge>}
        actions={
          <button
            type="button"
            onClick={() => setCreateOpen(true)}
            className="inline-flex items-center gap-1.5 rounded-md bg-navy-900 px-3.5 py-2 text-xs font-medium text-white shadow-xs transition hover:bg-navy-800"
          >
            <Plus className="h-3.5 w-3.5" />
            Register Bond
          </button>
        }
      />

      {/* Search and Filters */}
      <div className="flex flex-col gap-3 rounded-lg border border-slate-200 bg-white p-3.5 sm:flex-row sm:items-center">
        <div className="relative flex-1">
          <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-slate-400" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by bond code, UUID, or currency..."
            className="w-full rounded-md border border-slate-300 py-1.5 pr-3 pl-9 text-sm text-slate-900 focus:border-navy-700 focus:outline-none focus:ring-2 focus:ring-navy-700/15"
          />
        </div>
        <div className="flex flex-wrap gap-2">
          <select
            aria-label="Filter by currency"
            value={currencyFilter}
            onChange={(e) => setCurrencyFilter(e.target.value)}
            className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 focus:border-navy-700 focus:outline-none"
          >
            <option value="ALL">All Currencies</option>
            {currencies.map((ccy) => (
              <option key={ccy} value={ccy}>
                {ccy}
              </option>
            ))}
          </select>

          <select
            aria-label="Filter by coupon frequency"
            value={frequencyFilter}
            onChange={(e) =>
              setFrequencyFilter(e.target.value as 'ALL' | CouponFrequency)
            }
            className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 focus:border-navy-700 focus:outline-none"
          >
            <option value="ALL">All Frequencies</option>
            {Object.entries(COUPON_FREQUENCY_LABELS).map(([k, label]) => (
              <option key={k} value={k}>
                {label}
              </option>
            ))}
          </select>
        </div>
      </div>

      {loading ? (
        <LoadingState rows={6} variant="table" />
      ) : error ? (
        <ErrorState
          title="Unable to load Bond Registry"
          message={error.message}
          errorCode={error.errorCode}
          onRetry={() => void reload()}
        />
      ) : filteredBonds.length === 0 ? (
        <EmptyState
          title="No matching bonds found"
          description={
            bonds.length === 0
              ? 'No bonds are currently registered in PostgreSQL. Create your first bond instrument to begin pricing.'
              : 'No registered bonds matched your current search or filter criteria.'
          }
          action={
            bonds.length === 0 ? (
              <button
                type="button"
                onClick={() => setCreateOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-md bg-navy-900 px-3.5 py-2 text-xs font-medium text-white hover:bg-navy-800"
              >
                <Plus className="h-3.5 w-3.5" />
                Register Bond
              </button>
            ) : (
              <button
                type="button"
                onClick={() => {
                  setSearch('');
                  setCurrencyFilter('ALL');
                  setFrequencyFilter('ALL');
                }}
                className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                Clear Filters
              </button>
            )
          }
        />
      ) : (
        <DataTable
          data={filteredBonds}
          columns={bondColumns}
          rowKey={(row) => row.id}
          selectedRowKey={selectedBondId}
          onRowClick={(row) => void loadBondDetails(row.id)}
          defaultSortKey="maturityDate"
        />
      )}

      {/* Bond Details & Cash-Flow Schedule Drawer/Panel */}
      {selectedBondId && (
        <section className="space-y-4 rounded-lg border border-slate-200 bg-white p-5 shadow-xs">
          {detailLoading ? (
            <LoadingState variant="panel" />
          ) : detailError ? (
            <ErrorState
              title="Failed to load bond details"
              message={detailError.message}
              errorCode={detailError.errorCode}
              onRetry={() => void loadBondDetails(selectedBondId)}
            />
          ) : detailBond ? (
            <>
              <div className="flex flex-col gap-3 border-b border-slate-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-base font-semibold text-slate-900">
                      {detailBond.bondCode || 'Unnamed Bond'}
                    </h2>
                    <StatusBadge variant="navy">
                      {detailBond.currency}
                    </StatusBadge>
                    <StatusBadge variant="neutral">
                      {formatFrequency(detailBond.couponFrequency)}
                    </StatusBadge>
                    <StatusBadge variant="neutral">
                      {formatDayCount(detailBond.dayCountConvention)}
                    </StatusBadge>
                  </div>
                  <p className="mt-1 font-mono text-xs text-slate-500">
                    ID: {detailBond.id} · Created{' '}
                    {formatDateTime(detailBond.createdAt)}
                  </p>
                </div>

                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={() =>
                      navigate(`/pricing?bondId=${detailBond.id}`)
                    }
                    className="inline-flex items-center gap-1.5 rounded-md bg-navy-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-navy-800"
                  >
                    Price Bond
                    <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      navigate(`/analytics?bondId=${detailBond.id}`)
                    }
                    className="inline-flex items-center gap-1.5 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                  >
                    Risk Analytics
                  </button>
                </div>
              </div>

              {/* Specification Grid */}
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
                <MetricCard
                  label="Face Value"
                  value={formatCurrency(
                    detailBond.faceValue,
                    detailBond.currency,
                  )}
                />
                <MetricCard
                  label="Redemption Value"
                  value={formatCurrency(
                    detailBond.redemptionValue,
                    detailBond.currency,
                  )}
                />
                <MetricCard
                  label="Coupon Rate"
                  value={formatPercentFromDecimal(detailBond.couponRate, 4)}
                />
                <MetricCard
                  label="Issue Date"
                  value={formatDate(detailBond.issueDate)}
                />
                <MetricCard
                  label="Settlement Date"
                  value={formatDate(detailBond.settlementDate)}
                />
                <MetricCard
                  label="Maturity Date"
                  value={formatDate(detailBond.maturityDate)}
                />
              </div>

              {(detailBond.firstCouponDate ||
                detailBond.penultimateCouponDate) && (
                <div className="flex flex-wrap gap-4 rounded-md border border-amber-200 bg-amber-50/70 px-3.5 py-2 text-xs text-amber-900">
                  <span className="inline-flex items-center gap-1.5 font-medium">
                    <CalendarClock className="h-3.5 w-3.5" />
                    Explicit Stub Dates:
                  </span>
                  {detailBond.firstCouponDate && (
                    <span>
                      First Coupon:{' '}
                      <strong className="font-mono">
                        {formatDate(detailBond.firstCouponDate)}
                      </strong>
                    </span>
                  )}
                  {detailBond.penultimateCouponDate && (
                    <span>
                      Penultimate Coupon:{' '}
                      <strong className="font-mono">
                        {formatDate(detailBond.penultimateCouponDate)}
                      </strong>
                    </span>
                  )}
                </div>
              )}

              {/* Cash Flow Schedule */}
              {schedule && (
                <div className="space-y-3 pt-2">
                  <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                    <div className="flex items-center gap-2">
                      <FileSpreadsheet className="h-4 w-4 text-navy-800" />
                      <h3 className="text-sm font-semibold text-slate-900">
                        Generated Cash-Flow Schedule
                      </h3>
                    </div>
                    <div className="flex flex-wrap gap-3 text-xs text-slate-600">
                      <span>
                        Periods:{' '}
                        <strong className="font-mono text-slate-900">
                          {schedule.totalPeriods}
                        </strong>
                      </span>
                      <span>
                        Total Coupons:{' '}
                        <strong className="font-mono text-slate-900">
                          {formatCurrency(
                            schedule.totalCoupons,
                            schedule.currency,
                            2,
                          )}
                        </strong>
                      </span>
                      <span>
                        Total Principal:{' '}
                        <strong className="font-mono text-slate-900">
                          {formatCurrency(
                            schedule.totalPrincipal,
                            schedule.currency,
                            2,
                          )}
                        </strong>
                      </span>
                      <span>
                        Total Cash Flows:{' '}
                        <strong className="font-mono text-emerald-700">
                          {formatCurrency(
                            schedule.totalCashFlows,
                            schedule.currency,
                            2,
                          )}
                        </strong>
                      </span>
                    </div>
                  </div>

                  <DataTable
                    data={schedule.cashFlows}
                    columns={cashFlowColumns}
                    rowKey={(row) => String(row.periodNumber)}
                    defaultSortKey="periodNumber"
                    maxHeightClass="max-h-80"
                  />
                </div>
              )}
            </>
          ) : null}
        </section>
      )}

      <BondCreateModal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onCreated={(created) => {
          void reload();
          void loadBondDetails(created.id);
        }}
      />
    </div>
  );
}
