import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Calculator,
  ChevronDown,
  ChevronUp,
  Plus,
  Sparkles,
  Trash2,
} from 'lucide-react';
import { useBonds } from '../hooks/useBonds';
import { ApiClientError } from '../services/api';
import { pricingService } from '../services/pricingService';
import type { CreateBondRequest } from '../types/bond';
import type {
  CashFlowValuation,
  PriceBondRequest,
  PriceBondResponse,
  PriceType,
  YieldCurvePoint,
  YieldToMaturityRequest,
  YieldToMaturityResponse,
} from '../types/pricing';
import { KNOWN_MARKET_SNAPSHOTS } from '../utils/constants';
import {
  formatCurrency,
  formatDate,
  formatDayCount,
  formatNumber,
  formatPercentFromDecimal,
} from '../utils/formatters';
import { recordSessionActivity } from '../utils/sessionActivity';
import { isValidIsoDate, isValidUuid } from '../utils/validation';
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

interface BondPricingProps {
  refreshSignal: number;
}

type BondSourceMode = 'REGISTERED' | 'INLINE';
type YieldSourceMode = 'FLAT_YIELD' | 'SNAPSHOT' | 'INLINE_CURVE';

export function BondPricing({ refreshSignal }: BondPricingProps) {
  const { pushToast } = useToast();
  const [searchParams] = useSearchParams();
  const { bonds, loading: bondsLoading, reload } = useBonds();

  const [bondMode, setBondMode] = useState<BondSourceMode>('REGISTERED');
  const [selectedBondId, setSelectedBondId] = useState<string>('');
  const [inlineBond, setInlineBond] =
    useState<CreateBondRequest>(DEFAULT_INLINE_BOND);
  const [settlementOverride, setSettlementOverride] = useState('');

  const [yieldSourceMode, setYieldSourceMode] =
    useState<YieldSourceMode>('FLAT_YIELD');
  const [flatYield, setFlatYield] = useState<string>('0.0525');
  const [snapshotId, setSnapshotId] = useState<string>(
    KNOWN_MARKET_SNAPSHOTS[0].id,
  );
  const [curvePoints, setCurvePoints] = useState<YieldCurvePoint[]>([
    { tenorYears: 1, rate: 0.0435 },
    { tenorYears: 2, rate: 0.0445 },
    { tenorYears: 5, rate: 0.0465 },
    { tenorYears: 10, rate: 0.049 },
  ]);

  const [pricingLoading, setPricingLoading] = useState(false);
  const [pricingError, setPricingError] = useState<ApiClientError | null>(null);
  const [pricingResult, setPricingResult] = useState<PriceBondResponse | null>(
    null,
  );

  // YTM Calculator state
  const [ytmPriceType, setYtmPriceType] = useState<PriceType>('CLEAN');
  const [ytmTargetPrice, setYtmTargetPrice] = useState<string>('970.50');
  const [showAdvancedYtm, setShowAdvancedYtm] = useState(false);
  const [ytmInitialGuess, setYtmInitialGuess] = useState('');
  const [ytmTolerance, setYtmTolerance] = useState('');
  const [ytmMaxIterations, setYtmMaxIterations] = useState('');
  const [ytmLoading, setYtmLoading] = useState(false);
  const [ytmError, setYtmError] = useState<ApiClientError | null>(null);
  const [ytmResult, setYtmResult] = useState<YieldToMaturityResponse | null>(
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

  const activeBond = bonds.find((b) => b.id === selectedBondId) ?? null;
  const activeLabel =
    bondMode === 'REGISTERED'
      ? activeBond?.bondCode || activeBond?.id || 'Selected Bond'
      : inlineBond.bondCode || 'Inline Bond';

  const handlePriceSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setPricingError(null);

    if (bondMode === 'REGISTERED' && !selectedBondId) {
      setPricingError(
        new ApiClientError({
          message: 'Select a registered bond before submitting a pricing request.',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }

    if (settlementOverride && !isValidIsoDate(settlementOverride)) {
      setPricingError(
        new ApiClientError({
          message: 'Settlement date override must be a valid YYYY-MM-DD date.',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }

    const payload: PriceBondRequest = {
      ...(bondMode === 'REGISTERED'
        ? { bondId: selectedBondId }
        : { bond: inlineBond }),
      ...(settlementOverride ? { settlementDate: settlementOverride } : {}),
    };

    if (yieldSourceMode === 'FLAT_YIELD') {
      const parsedYield = Number(flatYield);
      if (flatYield.trim() === '' || Number.isNaN(parsedYield)) {
        setPricingError(
          new ApiClientError({
            message: 'Enter a valid numeric annual nominal yield (e.g. 0.0525).',
            status: 400,
            errorCode: 'CLIENT_VALIDATION',
          }),
        );
        return;
      }
      payload.yield = parsedYield;
    } else if (yieldSourceMode === 'SNAPSHOT') {
      if (!isValidUuid(snapshotId)) {
        setPricingError(
          new ApiClientError({
            message: 'Snapshot ID must be a valid UUID.',
            status: 400,
            errorCode: 'CLIENT_VALIDATION',
          }),
        );
        return;
      }
      payload.snapshotId = snapshotId.trim();
    } else {
      if (curvePoints.length === 0) {
        setPricingError(
          new ApiClientError({
            message: 'Add at least one tenor/rate point for inline yield-curve pricing.',
            status: 400,
            errorCode: 'CLIENT_VALIDATION',
          }),
        );
        return;
      }
      payload.yieldCurve = curvePoints;
    }

    setPricingLoading(true);
    try {
      const response = await pricingService.priceBond(payload);
      setPricingResult(response);
      // Sync YTM input smoothly when user prices a bond so round-trip verification is effortless
      setYtmTargetPrice(String(response.cleanPrice));
      setYtmPriceType('CLEAN');

      recordSessionActivity({
        operation: 'PRICE',
        bondLabel: response.bondCode || activeLabel,
        currency: response.currency,
        status: 'SUCCESS',
        yieldSource: response.yieldSource,
        summary: `Clean ${formatNumber(response.cleanPrice, 4)} · Dirty ${formatNumber(response.dirtyPrice, 4)}`,
        curveSnapshot:
          yieldSourceMode !== 'FLAT_YIELD' &&
          response.cashFlowValuations.length > 0
            ? {
                label: response.yieldSource,
                currency: response.currency,
                points: response.cashFlowValuations,
              }
            : undefined,
      });

      pushToast({
        tone: 'success',
        title: 'Valuation complete',
        message: `${response.bondCode || activeLabel}: Clean ${formatCurrency(response.cleanPrice, response.currency, 4)}`,
      });
    } catch (err) {
      const apiErr =
        err instanceof ApiClientError
          ? err
          : new ApiClientError({
              message: 'Pricing request failed',
              status: 0,
              errorCode: 'PRICING_ERROR',
            });
      setPricingError(apiErr);
      recordSessionActivity({
        operation: 'PRICE',
        bondLabel: activeLabel,
        status: 'FAILED',
        summary: `${apiErr.errorCode}: ${apiErr.message}`,
      });
      pushToast({
        tone: 'error',
        title: 'Pricing failed',
        message: apiErr.message,
      });
    } finally {
      setPricingLoading(false);
    }
  };

  const handleYtmSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setYtmError(null);

    const parsedTarget = Number(ytmTargetPrice);
    if (
      ytmTargetPrice.trim() === '' ||
      Number.isNaN(parsedTarget) ||
      parsedTarget <= 0
    ) {
      setYtmError(
        new ApiClientError({
          message: 'Target price must be a strictly positive number.',
          status: 400,
          errorCode: 'CLIENT_VALIDATION',
        }),
      );
      return;
    }

    const payload: YieldToMaturityRequest = {
      ...(bondMode === 'REGISTERED'
        ? { bondId: selectedBondId }
        : { bond: inlineBond }),
      ...(settlementOverride ? { settlementDate: settlementOverride } : {}),
      targetPrice: parsedTarget,
      priceType: ytmPriceType,
      ...(ytmInitialGuess.trim() !== ''
        ? { initialGuess: Number(ytmInitialGuess) }
        : {}),
      ...(ytmTolerance.trim() !== ''
        ? { tolerance: Number(ytmTolerance) }
        : {}),
      ...(ytmMaxIterations.trim() !== ''
        ? { maxIterations: Number(ytmMaxIterations) }
        : {}),
    };

    setYtmLoading(true);
    try {
      const res = await pricingService.solveYieldToMaturity(payload);
      setYtmResult(res);
      recordSessionActivity({
        operation: 'YTM',
        bondLabel: res.bondCode || activeLabel,
        currency: res.currency,
        status: 'SUCCESS',
        summary: `YTM ${formatPercentFromDecimal(res.yieldToMaturity, 4)} (${res.iterations} iter)`,
      });
      pushToast({
        tone: 'success',
        title: 'YTM converged',
        message: `Solved YTM: ${formatPercentFromDecimal(res.yieldToMaturity, 4)} in ${res.iterations} iterations.`,
      });
    } catch (err) {
      const apiErr =
        err instanceof ApiClientError
          ? err
          : new ApiClientError({
              message: 'YTM calculation failed',
              status: 0,
              errorCode: 'YTM_ERROR',
            });
      setYtmError(apiErr);
      recordSessionActivity({
        operation: 'YTM',
        bondLabel: activeLabel,
        status: 'FAILED',
        summary: `${apiErr.errorCode}: ${apiErr.message}`,
      });
      pushToast({
        tone: 'error',
        title: 'YTM solver error',
        message: apiErr.message,
      });
    } finally {
      setYtmLoading(false);
    }
  };

  const valuationColumns: DataTableColumn<CashFlowValuation>[] = [
    {
      key: 'periodNumber',
      header: '#',
      sortValue: (r) => r.periodNumber,
      render: (r) => <span className="font-mono text-slate-500">{r.periodNumber}</span>,
    },
    {
      key: 'paymentDate',
      header: 'Payment Date',
      sortValue: (r) => r.paymentDate,
      render: (r) => <span className="font-mono">{formatDate(r.paymentDate)}</span>,
    },
    {
      key: 'yearFraction',
      header: 't (Years)',
      align: 'right',
      sortValue: (r) => r.yearFraction,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {formatNumber(r.yearFraction, 6)}
        </span>
      ),
    },
    {
      key: 'couponAmount',
      header: 'Coupon',
      align: 'right',
      sortValue: (r) => r.couponAmount,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {formatNumber(r.couponAmount, 4)}
        </span>
      ),
    },
    {
      key: 'principalAmount',
      header: 'Principal',
      align: 'right',
      sortValue: (r) => r.principalAmount,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {formatNumber(r.principalAmount, 2)}
        </span>
      ),
    },
    {
      key: 'totalCashFlow',
      header: 'Total CF',
      align: 'right',
      sortValue: (r) => r.totalCashFlow,
      render: (r) => (
        <span className="font-mono font-medium tabular-nums">
          {formatNumber(r.totalCashFlow, 4)}
        </span>
      ),
    },
    {
      key: 'discountRate',
      header: 'Discount Rate',
      align: 'right',
      sortValue: (r) => r.discountRate,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {formatPercentFromDecimal(r.discountRate, 4)}
        </span>
      ),
    },
    {
      key: 'discountFactor',
      header: 'Discount Factor',
      align: 'right',
      sortValue: (r) => r.discountFactor,
      render: (r) => (
        <span className="font-mono tabular-nums">
          {formatNumber(r.discountFactor, 6)}
        </span>
      ),
    },
    {
      key: 'presentValue',
      header: 'Present Value',
      align: 'right',
      sortValue: (r) => r.presentValue,
      render: (r) => (
        <span className="font-mono font-semibold text-navy-900 tabular-nums">
          {formatNumber(r.presentValue, 6)}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Bond Pricing Workspace"
        description="Deterministic BigDecimal valuation terminal powered by POST /api/v1/pricing/price and safeguarded Newton-Raphson YTM."
        badge={<StatusBadge variant="navy">DECIMAL128</StatusBadge>}
      />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* LEFT COLUMN: Inputs */}
        <div className="space-y-5 lg:col-span-5">
          <form
            onSubmit={handlePriceSubmit}
            className="space-y-4 rounded-lg border border-slate-200 bg-white p-5 shadow-xs"
          >
            <div className="flex items-center justify-between border-b border-slate-200 pb-3">
              <h2 className="text-sm font-semibold text-slate-900">
                1. Instrument & Market Inputs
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
                  Registered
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

            {bondMode === 'REGISTERED' ? (
              bondsLoading ? (
                <LoadingState variant="panel" rows={2} />
              ) : (
                <FormField
                  label="Select Registered Bond"
                  htmlFor="pricing-bond-select"
                  required
                >
                  <select
                    id="pricing-bond-select"
                    value={selectedBondId}
                    onChange={(e) => setSelectedBondId(e.target.value)}
                    className={INPUT_CLASS}
                  >
                    {bonds.length === 0 ? (
                      <option value="">No registered bonds available</option>
                    ) : (
                      bonds.map((b) => (
                        <option key={b.id} value={b.id}>
                          {(b.bondCode || b.id.slice(0, 8)) +
                            ` — ${b.currency} ${b.faceValue} (${(b.couponRate * 100).toFixed(2)}% ${b.couponFrequency}, mat ${b.maturityDate})`}
                        </option>
                      ))
                    )}
                  </select>
                </FormField>
              )
            ) : (
              <InlineBondFields value={inlineBond} onChange={setInlineBond} />
            )}

            <FormField
              label="Settlement Date Override (Optional)"
              htmlFor="pricing-settlement-override"
              hint={
                bondMode === 'REGISTERED' && activeBond
                  ? `Default on bond: ${formatDate(activeBond.settlementDate)}`
                  : 'Leave blank to use bond default settlement date'
              }
            >
              <input
                id="pricing-settlement-override"
                type="date"
                value={settlementOverride}
                onChange={(e) => setSettlementOverride(e.target.value)}
                className={INPUT_CLASS}
              />
            </FormField>

            {/* Market Data Source */}
            <div className="space-y-3 border-t border-slate-200 pt-3">
              <p className="text-xs font-semibold text-slate-800">
                Market Data / Discount Source
              </p>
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
                    onClick={() => setYieldSourceMode(mode)}
                    className={`rounded py-1.5 font-medium transition ${
                      yieldSourceMode === mode
                        ? 'bg-white text-navy-900 shadow-2xs'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>

              {yieldSourceMode === 'FLAT_YIELD' && (
                <FormField
                  label="Annual Nominal Yield (Decimal)"
                  htmlFor="pricing-flat-yield"
                  required
                  hint={
                    flatYield !== '' && !Number.isNaN(Number(flatYield))
                      ? `Equivalent display rate: ${formatPercentFromDecimal(Number(flatYield), 4)}`
                      : 'Example: 0.0525 for 5.25%'
                  }
                >
                  <input
                    id="pricing-flat-yield"
                    type="number"
                    step="any"
                    value={flatYield}
                    onChange={(e) => setFlatYield(e.target.value)}
                    className={`${INPUT_CLASS} font-mono`}
                  />
                </FormField>
              )}

              {yieldSourceMode === 'SNAPSHOT' && (
                <div className="space-y-2.5">
                  <FormField label="Seeded Snapshot Presets">
                    <select
                      aria-label="Snapshot preset"
                      value={
                        KNOWN_MARKET_SNAPSHOTS.some((s) => s.id === snapshotId)
                          ? snapshotId
                          : 'CUSTOM'
                      }
                      onChange={(e) => {
                        if (e.target.value !== 'CUSTOM') {
                          setSnapshotId(e.target.value);
                        }
                      }}
                      className={INPUT_CLASS}
                    >
                      {KNOWN_MARKET_SNAPSHOTS.map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.label}
                        </option>
                      ))}
                      <option value="CUSTOM">Custom Snapshot UUID</option>
                    </select>
                  </FormField>

                  <FormField
                    label="Snapshot UUID"
                    htmlFor="pricing-snapshot-uuid"
                    required
                  >
                    <input
                      id="pricing-snapshot-uuid"
                      type="text"
                      value={snapshotId}
                      onChange={(e) => setSnapshotId(e.target.value)}
                      className={`${INPUT_CLASS} font-mono text-xs`}
                    />
                  </FormField>
                </div>
              )}

              {yieldSourceMode === 'INLINE_CURVE' && (
                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-medium text-slate-700">
                      Tenor / Zero Rate Points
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
                      className="inline-flex items-center gap-1 rounded border border-slate-300 bg-white px-2 py-0.5 text-[11px] font-medium text-slate-700 hover:bg-slate-50"
                    >
                      <Plus className="h-3 w-3" />
                      Add Point
                    </button>
                  </div>
                  <div className="space-y-1.5">
                    {curvePoints.map((pt, idx) => (
                      <div key={idx} className="flex items-center gap-2">
                        <input
                          type="number"
                          step="any"
                          aria-label={`Tenor ${idx + 1}`}
                          value={pt.tenorYears}
                          onChange={(e) => {
                            const val = Number(e.target.value);
                            setCurvePoints((prev) =>
                              prev.map((p, i) =>
                                i === idx ? { ...p, tenorYears: val } : p,
                              ),
                            );
                          }}
                          placeholder="Tenor (Y)"
                          className={`${INPUT_CLASS} font-mono`}
                        />
                        <input
                          type="number"
                          step="any"
                          aria-label={`Rate ${idx + 1}`}
                          value={pt.rate}
                          onChange={(e) => {
                            const val = Number(e.target.value);
                            setCurvePoints((prev) =>
                              prev.map((p, i) =>
                                i === idx ? { ...p, rate: val } : p,
                              ),
                            );
                          }}
                          placeholder="Rate (dec)"
                          className={`${INPUT_CLASS} font-mono`}
                        />
                        <button
                          type="button"
                          onClick={() =>
                            setCurvePoints((prev) =>
                              prev.filter((_, i) => i !== idx),
                            )
                          }
                          disabled={curvePoints.length <= 1}
                          className="rounded p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600 disabled:opacity-40"
                          aria-label="Remove curve point"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>

            {pricingError && (
              <ErrorState
                title="Pricing Validation / Engine Error"
                message={pricingError.message}
                errorCode={pricingError.errorCode}
                fieldErrors={pricingError.fieldErrors}
              />
            )}

            <button
              type="submit"
              disabled={pricingLoading}
              className="flex w-full items-center justify-center gap-2 rounded-md bg-navy-900 px-4 py-2 text-xs font-semibold text-white shadow-xs transition hover:bg-navy-800 disabled:opacity-50"
            >
              <Calculator className="h-4 w-4" />
              {pricingLoading ? 'Pricing via Engine...' : 'Calculate Bond Price'}
            </button>
          </form>

          {/* YTM CALCULATOR PANEL */}
          <form
            onSubmit={handleYtmSubmit}
            className="space-y-4 rounded-lg border border-slate-200 bg-white p-5 shadow-xs"
          >
            <div className="flex items-center justify-between border-b border-slate-200 pb-3">
              <div>
                <h2 className="text-sm font-semibold text-slate-900">
                  Yield to Maturity (YTM) Solver
                </h2>
                <p className="text-[11px] text-slate-500">
                  Safeguarded Newton-Raphson · POST /api/v1/pricing/yield-to-maturity
                </p>
              </div>
              <Sparkles className="h-4 w-4 text-emerald-600" />
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <FormField label="Target Price Type" htmlFor="ytm-price-type">
                <select
                  id="ytm-price-type"
                  value={ytmPriceType}
                  onChange={(e) => setYtmPriceType(e.target.value as PriceType)}
                  className={INPUT_CLASS}
                >
                  <option value="CLEAN">CLEAN Price</option>
                  <option value="DIRTY">DIRTY Price</option>
                </select>
              </FormField>

              <FormField
                label="Observed Target Price"
                htmlFor="ytm-target-price"
                required
              >
                <input
                  id="ytm-target-price"
                  type="number"
                  step="any"
                  value={ytmTargetPrice}
                  onChange={(e) => setYtmTargetPrice(e.target.value)}
                  className={`${INPUT_CLASS} font-mono`}
                />
              </FormField>
            </div>

            <button
              type="button"
              onClick={() => setShowAdvancedYtm((v) => !v)}
              className="inline-flex items-center gap-1 text-xs font-medium text-navy-800 hover:underline"
            >
              {showAdvancedYtm ? (
                <ChevronUp className="h-3.5 w-3.5" />
              ) : (
                <ChevronDown className="h-3.5 w-3.5" />
              )}
              Solver Controls (Initial Guess, Tolerance, Iterations)
            </button>

            {showAdvancedYtm && (
              <div className="grid grid-cols-1 gap-3 rounded-md border border-slate-200 bg-slate-50 p-3 sm:grid-cols-3">
                <FormField label="Initial Guess" htmlFor="ytm-guess">
                  <input
                    id="ytm-guess"
                    type="number"
                    step="any"
                    placeholder="0.05"
                    value={ytmInitialGuess}
                    onChange={(e) => setYtmInitialGuess(e.target.value)}
                    className={`${INPUT_CLASS} font-mono`}
                  />
                </FormField>
                <FormField label="Tolerance" htmlFor="ytm-tol">
                  <input
                    id="ytm-tol"
                    type="number"
                    step="any"
                    placeholder="1e-10"
                    value={ytmTolerance}
                    onChange={(e) => setYtmTolerance(e.target.value)}
                    className={`${INPUT_CLASS} font-mono`}
                  />
                </FormField>
                <FormField label="Max Iterations" htmlFor="ytm-max-iter">
                  <input
                    id="ytm-max-iter"
                    type="number"
                    min={5}
                    max={500}
                    placeholder="100"
                    value={ytmMaxIterations}
                    onChange={(e) => setYtmMaxIterations(e.target.value)}
                    className={`${INPUT_CLASS} font-mono`}
                  />
                </FormField>
              </div>
            )}

            {ytmError && (
              <ErrorState
                title="YTM Solver Failed"
                message={ytmError.message}
                errorCode={ytmError.errorCode}
                fieldErrors={ytmError.fieldErrors}
              />
            )}

            <button
              type="submit"
              disabled={ytmLoading}
              className="flex w-full items-center justify-center gap-2 rounded-md border border-navy-800 bg-white px-4 py-2 text-xs font-semibold text-navy-900 transition hover:bg-navy-50 disabled:opacity-50"
            >
              {ytmLoading ? 'Solving YTM...' : 'Solve Yield to Maturity'}
            </button>
          </form>
        </div>

        {/* RIGHT COLUMN: Results */}
        <div className="space-y-5 lg:col-span-7">
          <div className="rounded-lg border border-slate-200 bg-white p-5 shadow-xs">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-3">
              <div>
                <h2 className="text-sm font-semibold text-slate-900">
                  2. Valuation Output
                </h2>
                <p className="text-xs text-slate-500">
                  All clean/dirty/accrued metrics computed exclusively by the Java
                  BigDecimal pricing kernel.
                </p>
              </div>
              {pricingResult && (
                <StatusBadge variant="success" dot>
                  {pricingResult.yieldSource}
                </StatusBadge>
              )}
            </div>

            {pricingLoading ? (
              <div className="mt-4">
                <LoadingState variant="cards" rows={4} />
              </div>
            ) : !pricingResult ? (
              <div className="mt-4">
                <EmptyState
                  title="Awaiting Valuation Request"
                  description="Select a bond instrument, choose a flat yield or curve source, and click Calculate Bond Price."
                />
              </div>
            ) : (
              <div className="mt-4 space-y-5">
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">
                  <MetricCard
                    size="lg"
                    tone="primary"
                    label="Clean Price"
                    value={formatCurrency(
                      pricingResult.cleanPrice,
                      pricingResult.currency,
                      6,
                    )}
                    hint={`Per 100 face: ${formatNumber(pricingResult.pricePer100, 6)}`}
                  />
                  <MetricCard
                    size="lg"
                    tone="positive"
                    label="Dirty Price"
                    value={formatCurrency(
                      pricingResult.dirtyPrice,
                      pricingResult.currency,
                      6,
                    )}
                    hint={`Per 100 face: ${formatNumber(pricingResult.dirtyPricePer100, 6)}`}
                  />
                  <MetricCard
                    size="lg"
                    label="Accrued Interest"
                    value={formatCurrency(
                      pricingResult.accruedInterest,
                      pricingResult.currency,
                      6,
                    )}
                    hint={formatDayCount(pricingResult.dayCountConvention)}
                  />
                  <MetricCard
                    label="Price per 100 Face"
                    value={formatNumber(pricingResult.pricePer100, 6)}
                  />
                  <MetricCard
                    label="Settlement Date"
                    value={formatDate(pricingResult.settlementDate)}
                  />
                  <MetricCard
                    label="Yield Used"
                    value={
                      pricingResult.yieldApplied !== null
                        ? `${formatPercentFromDecimal(pricingResult.yieldApplied, 4)} (${pricingResult.yieldApplied})`
                        : 'Interpolated Curve'
                    }
                  />
                </div>

                {/* Calculation Summary */}
                <div className="rounded-md border border-slate-200 bg-slate-50/70 p-4">
                  <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-600">
                    Calculation Summary
                  </h3>
                  <dl className="mt-2.5 grid grid-cols-1 gap-2 text-xs sm:grid-cols-2">
                    <div className="flex justify-between border-b border-slate-200/70 py-1">
                      <dt className="text-slate-500">Instrument</dt>
                      <dd className="font-mono font-medium text-slate-900">
                        {pricingResult.bondCode || pricingResult.bondId || 'Inline'}
                      </dd>
                    </div>
                    <div className="flex justify-between border-b border-slate-200/70 py-1">
                      <dt className="text-slate-500">Day-Count Basis</dt>
                      <dd className="font-medium text-slate-900">
                        {formatDayCount(pricingResult.dayCountConvention)}
                      </dd>
                    </div>
                    <div className="flex justify-between border-b border-slate-200/70 py-1">
                      <dt className="text-slate-500">Yield Source</dt>
                      <dd className="font-mono text-slate-900">
                        {pricingResult.yieldSource}
                      </dd>
                    </div>
                    <div className="flex justify-between border-b border-slate-200/70 py-1">
                      <dt className="text-slate-500">Future Cash Flows</dt>
                      <dd className="font-mono font-medium text-slate-900">
                        {pricingResult.cashFlowValuations.length} periods
                      </dd>
                    </div>
                    <div className="flex justify-between py-1 sm:col-span-2">
                      <dt className="text-slate-500">
                        Price Identity (Clean + Accrued = Dirty)
                      </dt>
                      <dd className="font-mono font-medium text-emerald-700">
                        {formatNumber(pricingResult.cleanPrice, 6)} +{' '}
                        {formatNumber(pricingResult.accruedInterest, 6)} ={' '}
                        {formatNumber(pricingResult.dirtyPrice, 6)}
                      </dd>
                    </div>
                  </dl>
                </div>
              </div>
            )}
          </div>

          {/* YTM Output Card */}
          <div className="rounded-lg border border-slate-200 bg-white p-5 shadow-xs">
            <div className="flex items-center justify-between border-b border-slate-200 pb-3">
              <h2 className="text-sm font-semibold text-slate-900">
                YTM Solver Output
              </h2>
              {ytmResult && (
                <StatusBadge
                  variant={ytmResult.converged ? 'success' : 'danger'}
                  dot
                >
                  {ytmResult.converged
                    ? `Converged (${ytmResult.iterations} iter)`
                    : 'Not Converged'}
                </StatusBadge>
              )}
            </div>

            {ytmLoading ? (
              <div className="mt-4">
                <LoadingState variant="panel" />
              </div>
            ) : !ytmResult ? (
              <p className="mt-4 text-xs text-slate-500">
                Enter an observed CLEAN or DIRTY price on the left panel to solve
                its Yield to Maturity.
              </p>
            ) : (
              <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3">
                <MetricCard
                  size="lg"
                  tone="positive"
                  label="Solved YTM"
                  value={formatPercentFromDecimal(ytmResult.yieldToMaturity, 6)}
                  hint={`Decimal: ${ytmResult.yieldToMaturity}`}
                />
                <MetricCard
                  label={`Target (${ytmResult.targetPriceType})`}
                  value={formatCurrency(
                    ytmResult.targetPrice,
                    ytmResult.currency,
                    6,
                  )}
                />
                <MetricCard
                  label="Implied Clean Price"
                  value={formatCurrency(
                    ytmResult.impliedCleanPrice,
                    ytmResult.currency,
                    6,
                  )}
                />
                <MetricCard
                  label="Implied Dirty Price"
                  value={formatCurrency(
                    ytmResult.impliedDirtyPrice,
                    ytmResult.currency,
                    6,
                  )}
                />
                <MetricCard
                  label="Accrued Interest"
                  value={formatCurrency(
                    ytmResult.accruedInterest,
                    ytmResult.currency,
                    6,
                  )}
                />
                <MetricCard
                  label="Residual Price Error"
                  value={formatNumber(ytmResult.residualPriceError, 6)}
                />
              </div>
            )}
          </div>
        </div>
      </div>

      {/* BELOW: Cash-Flow Valuation Breakdown Table */}
      <section className="space-y-3 rounded-lg border border-slate-200 bg-white p-5 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-sm font-semibold text-slate-900">
              3. Discounted Cash-Flow Breakdown
            </h2>
            <p className="text-xs text-slate-500">
              Per-period year fractions, discount rates, discount factors, and
              present values returned by the pricing engine.
            </p>
          </div>
          {pricingResult && (
            <span className="font-mono text-xs text-slate-600">
              {pricingResult.cashFlowValuations.length} future cash flows
            </span>
          )}
        </div>

        {!pricingResult ? (
          <EmptyState
            title="No discounted cash flows yet"
            description="Run a valuation above to inspect per-period discount factors and present values."
          />
        ) : (
          <DataTable
            data={pricingResult.cashFlowValuations}
            columns={valuationColumns}
            rowKey={(r) => String(r.periodNumber)}
            defaultSortKey="periodNumber"
            maxHeightClass="max-h-96"
          />
        )}
      </section>
    </div>
  );
}
