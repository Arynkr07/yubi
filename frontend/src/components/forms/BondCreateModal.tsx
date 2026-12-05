import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { X } from 'lucide-react';
import { bondService } from '../../services/bondService';
import { ApiClientError } from '../../services/api';
import type { BondResponse, CreateBondRequest } from '../../types/bond';
import {
  CURRENCY_OPTIONS,
  COUPON_FREQUENCY_LABELS,
  DAY_COUNT_LABELS,
} from '../../utils/constants';
import {
  createBondSchema,
  type CreateBondFormValues,
} from '../../utils/validation';
import { ConfirmDialog } from '../common/ConfirmDialog';
import { ErrorState } from '../common/ErrorState';
import { FormField, INPUT_CLASS } from '../common/FormField';
import { useToast } from '../common/ToastProvider';

interface BondCreateModalProps {
  open: boolean;
  onClose: () => void;
  onCreated: (bond: BondResponse) => void;
}

export function BondCreateModal({
  open,
  onClose,
  onCreated,
}: BondCreateModalProps) {
  const { pushToast } = useToast();
  const [pendingValues, setPendingValues] =
    useState<CreateBondFormValues | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<ApiClientError | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    setValue,
    setError,
    formState: { errors },
  } = useForm<CreateBondFormValues>({
    resolver: zodResolver(createBondSchema),
    defaultValues: {
      bondCode: '',
      faceValue: 1000,
      couponRate: 0.055,
      couponFrequency: 'SEMIANNUAL',
      issueDate: '2025-01-15',
      maturityDate: '2030-01-15',
      settlementDate: '2025-07-15',
      currency: 'USD',
      dayCountConvention: 'THIRTY_360_US',
      redemptionValue: 1000,
      firstCouponDate: '',
      penultimateCouponDate: '',
    },
  });

  const frequency = watch('couponFrequency');

  useEffect(() => {
    if (frequency === 'ZERO') {
      setValue('couponRate', 0);
    }
  }, [frequency, setValue]);

  useEffect(() => {
    if (!open) {
      setSubmitError(null);
      setPendingValues(null);
    }
  }, [open]);

  if (!open) {
    return null;
  }

  const handleConfirmCreate = async () => {
    if (!pendingValues) return;
    setSubmitting(true);
    setSubmitError(null);

    const payload: CreateBondRequest = {
      bondCode: pendingValues.bondCode?.trim() || undefined,
      faceValue: pendingValues.faceValue,
      couponRate: pendingValues.couponRate,
      couponFrequency: pendingValues.couponFrequency,
      issueDate: pendingValues.issueDate,
      maturityDate: pendingValues.maturityDate,
      settlementDate: pendingValues.settlementDate,
      currency: pendingValues.currency.trim().toUpperCase(),
      dayCountConvention: pendingValues.dayCountConvention,
      redemptionValue:
        pendingValues.redemptionValue && !Number.isNaN(pendingValues.redemptionValue)
          ? pendingValues.redemptionValue
          : undefined,
      firstCouponDate: pendingValues.firstCouponDate?.trim() || undefined,
      penultimateCouponDate:
        pendingValues.penultimateCouponDate?.trim() || undefined,
    };

    try {
      const created = await bondService.createBond(payload);
      setPendingValues(null);
      reset();
      pushToast({
        tone: 'success',
        title: 'Bond registered',
        message: `${created.bondCode || created.id} saved to PostgreSQL.`,
      });
      onCreated(created);
      onClose();
    } catch (err) {
      const apiErr =
        err instanceof ApiClientError
          ? err
          : new ApiClientError({
              message: 'Failed to register bond',
              status: 0,
              errorCode: 'CREATE_BOND_ERROR',
            });
      setPendingValues(null);
      setSubmitError(apiErr);

      Object.entries(apiErr.fieldErrors).forEach(([field, msg]) => {
        if (field in payload || field === 'bondCode') {
          setError(field as keyof CreateBondFormValues, {
            type: 'server',
            message: msg,
          });
        }
      });

      pushToast({
        tone: 'error',
        title: 'Registration rejected',
        message: apiErr.message,
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-40 flex items-center justify-center bg-slate-900/45 p-4"
      role="dialog"
      aria-modal="true"
    >
      <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-lg border border-slate-200 bg-white shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
          <div>
            <h2 className="text-base font-semibold text-slate-900">
              Register New Bond Instrument
            </h2>
            <p className="text-xs text-slate-500">
              Validated against backend domain rules and persisted via POST
              /api/v1/bonds.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
            aria-label="Close modal"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <form
          onSubmit={handleSubmit((values) => setPendingValues(values))}
          className="space-y-4 p-5"
        >
          {submitError && (
            <ErrorState
              title="Backend Validation Error"
              message={submitError.message}
              errorCode={submitError.errorCode}
              fieldErrors={submitError.fieldErrors}
            />
          )}

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <FormField
              label="Bond Code / Identifier"
              htmlFor="bondCode"
              error={errors.bondCode?.message}
              hint="Optional label or ISIN (max 64 chars)"
            >
              <input
                id="bondCode"
                type="text"
                placeholder="e.g. YUBI-CORP-2030"
                className={INPUT_CLASS}
                {...register('bondCode')}
              />
            </FormField>

            <FormField
              label="Currency (ISO 3-letter)"
              htmlFor="currency"
              required
              error={errors.currency?.message}
            >
              <input
                id="currency"
                type="text"
                list="bondiq-currencies"
                maxLength={3}
                placeholder="USD"
                className={`${INPUT_CLASS} uppercase`}
                {...register('currency')}
              />
              <datalist id="bondiq-currencies">
                {CURRENCY_OPTIONS.map((c) => (
                  <option key={c} value={c} />
                ))}
              </datalist>
            </FormField>

            <FormField
              label="Face Value"
              htmlFor="faceValue"
              required
              error={errors.faceValue?.message}
            >
              <input
                id="faceValue"
                type="number"
                step="any"
                className={`${INPUT_CLASS} font-mono`}
                {...register('faceValue', { valueAsNumber: true })}
              />
            </FormField>

            <FormField
              label="Redemption Value"
              htmlFor="redemptionValue"
              error={errors.redemptionValue?.message}
              hint="Defaults to face value if blank"
            >
              <input
                id="redemptionValue"
                type="number"
                step="any"
                className={`${INPUT_CLASS} font-mono`}
                {...register('redemptionValue', {
                  setValueAs: (v) =>
                    v === '' || v === null || v === undefined
                      ? undefined
                      : Number(v),
                })}
              />
            </FormField>

            <FormField
              label="Coupon Frequency"
              htmlFor="couponFrequency"
              required
              error={errors.couponFrequency?.message}
            >
              <select
                id="couponFrequency"
                className={INPUT_CLASS}
                {...register('couponFrequency')}
              >
                {Object.entries(COUPON_FREQUENCY_LABELS).map(([val, label]) => (
                  <option key={val} value={val}>
                    {label}
                  </option>
                ))}
              </select>
            </FormField>

            <FormField
              label="Annual Coupon Rate (Decimal)"
              htmlFor="couponRate"
              required
              error={errors.couponRate?.message}
              hint="Decimal form: 0.06 = 6.00% p.a."
            >
              <input
                id="couponRate"
                type="number"
                step="any"
                disabled={frequency === 'ZERO'}
                className={`${INPUT_CLASS} font-mono`}
                {...register('couponRate', { valueAsNumber: true })}
              />
            </FormField>

            <FormField
              label="Day-Count Convention"
              htmlFor="dayCountConvention"
              required
              error={errors.dayCountConvention?.message}
            >
              <select
                id="dayCountConvention"
                className={INPUT_CLASS}
                {...register('dayCountConvention')}
              >
                {Object.entries(DAY_COUNT_LABELS).map(([val, label]) => (
                  <option key={val} value={val}>
                    {label}
                  </option>
                ))}
              </select>
            </FormField>

            <FormField
              label="Issue Date"
              htmlFor="issueDate"
              required
              error={errors.issueDate?.message}
            >
              <input
                id="issueDate"
                type="date"
                className={INPUT_CLASS}
                {...register('issueDate')}
              />
            </FormField>

            <FormField
              label="Settlement Date"
              htmlFor="settlementDate"
              required
              error={errors.settlementDate?.message}
            >
              <input
                id="settlementDate"
                type="date"
                className={INPUT_CLASS}
                {...register('settlementDate')}
              />
            </FormField>

            <FormField
              label="Maturity Date"
              htmlFor="maturityDate"
              required
              error={errors.maturityDate?.message}
            >
              <input
                id="maturityDate"
                type="date"
                className={INPUT_CLASS}
                {...register('maturityDate')}
              />
            </FormField>

            <FormField
              label="First Coupon Date (Optional Stub)"
              htmlFor="firstCouponDate"
              error={errors.firstCouponDate?.message}
            >
              <input
                id="firstCouponDate"
                type="date"
                className={INPUT_CLASS}
                {...register('firstCouponDate')}
              />
            </FormField>

            <FormField
              label="Penultimate Coupon Date (Optional Stub)"
              htmlFor="penultimateCouponDate"
              error={errors.penultimateCouponDate?.message}
            >
              <input
                id="penultimateCouponDate"
                type="date"
                className={INPUT_CLASS}
                {...register('penultimateCouponDate')}
              />
            </FormField>
          </div>

          <div className="flex justify-end gap-2 border-t border-slate-200 pt-4">
            <button
              type="button"
              onClick={onClose}
              className="rounded-md border border-slate-300 bg-white px-4 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              className="rounded-md bg-navy-900 px-4 py-1.5 text-xs font-medium text-white hover:bg-navy-800"
            >
              Review & Register Bond
            </button>
          </div>
        </form>
      </div>

      <ConfirmDialog
        open={Boolean(pendingValues)}
        title="Confirm Bond Registration"
        description={
          pendingValues
            ? `Register ${pendingValues.bondCode || 'new bond'} (${pendingValues.currency.toUpperCase()} ${pendingValues.faceValue}, ${(pendingValues.couponRate * 100).toFixed(3)}% ${pendingValues.couponFrequency}, maturing ${pendingValues.maturityDate}) into the Bond Registry?`
            : ''
        }
        confirmLabel="Register Bond"
        loading={submitting}
        onConfirm={() => void handleConfirmCreate()}
        onCancel={() => setPendingValues(null)}
      />
    </div>
  );
}
