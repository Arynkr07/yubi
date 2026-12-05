import type {
  CouponFrequency,
  CreateBondRequest,
  DayCountConvention,
} from '../../types/bond';
import {
  COUPON_FREQUENCY_LABELS,
  CURRENCY_OPTIONS,
  DAY_COUNT_LABELS,
} from '../../utils/constants';
import { FormField, INPUT_CLASS } from '../common/FormField';

export const DEFAULT_INLINE_BOND: CreateBondRequest = {
  bondCode: 'INLINE-5Y-USD',
  faceValue: 1000,
  couponRate: 0.06,
  couponFrequency: 'SEMIANNUAL',
  issueDate: '2025-01-15',
  maturityDate: '2030-01-15',
  settlementDate: '2025-07-15',
  currency: 'USD',
  dayCountConvention: 'THIRTY_360_US',
  redemptionValue: 1000,
};

interface InlineBondFieldsProps {
  value: CreateBondRequest;
  onChange: (next: CreateBondRequest) => void;
}

export function InlineBondFields({ value, onChange }: InlineBondFieldsProps) {
  const updateField = <K extends keyof CreateBondRequest>(
    key: K,
    fieldVal: CreateBondRequest[K],
  ) => {
    onChange({ ...value, [key]: fieldVal });
  };

  return (
    <div className="grid grid-cols-1 gap-3 rounded-md border border-slate-200 bg-slate-50/70 p-3 sm:grid-cols-2">
      <FormField label="Bond Code" htmlFor="inline-bondCode">
        <input
          id="inline-bondCode"
          type="text"
          value={value.bondCode ?? ''}
          onChange={(e) => updateField('bondCode', e.target.value)}
          className={INPUT_CLASS}
        />
      </FormField>

      <FormField label="Currency" htmlFor="inline-currency" required>
        <input
          id="inline-currency"
          type="text"
          maxLength={3}
          list="inline-currencies"
          value={value.currency}
          onChange={(e) =>
            updateField('currency', e.target.value.toUpperCase())
          }
          className={`${INPUT_CLASS} uppercase`}
        />
        <datalist id="inline-currencies">
          {CURRENCY_OPTIONS.map((c) => (
            <option key={c} value={c} />
          ))}
        </datalist>
      </FormField>

      <FormField label="Face Value" htmlFor="inline-faceValue" required>
        <input
          id="inline-faceValue"
          type="number"
          step="any"
          value={Number.isNaN(value.faceValue) ? '' : value.faceValue}
          onChange={(e) => updateField('faceValue', Number(e.target.value))}
          className={`${INPUT_CLASS} font-mono`}
        />
      </FormField>

      <FormField label="Redemption Value" htmlFor="inline-redemption">
        <input
          id="inline-redemption"
          type="number"
          step="any"
          value={value.redemptionValue ?? ''}
          onChange={(e) =>
            updateField(
              'redemptionValue',
              e.target.value === '' ? undefined : Number(e.target.value),
            )
          }
          className={`${INPUT_CLASS} font-mono`}
        />
      </FormField>

      <FormField label="Coupon Frequency" htmlFor="inline-freq" required>
        <select
          id="inline-freq"
          value={value.couponFrequency}
          onChange={(e) => {
            const nextFreq = e.target.value as CouponFrequency;
            onChange({
              ...value,
              couponFrequency: nextFreq,
              couponRate: nextFreq === 'ZERO' ? 0 : value.couponRate,
            });
          }}
          className={INPUT_CLASS}
        >
          {Object.entries(COUPON_FREQUENCY_LABELS).map(([k, label]) => (
            <option key={k} value={k}>
              {label}
            </option>
          ))}
        </select>
      </FormField>

      <FormField
        label="Coupon Rate (Decimal)"
        htmlFor="inline-couponRate"
        required
      >
        <input
          id="inline-couponRate"
          type="number"
          step="any"
          disabled={value.couponFrequency === 'ZERO'}
          value={Number.isNaN(value.couponRate) ? '' : value.couponRate}
          onChange={(e) => updateField('couponRate', Number(e.target.value))}
          className={`${INPUT_CLASS} font-mono`}
        />
      </FormField>

      <FormField label="Day-Count Convention" htmlFor="inline-dcc" required>
        <select
          id="inline-dcc"
          value={value.dayCountConvention}
          onChange={(e) =>
            updateField(
              'dayCountConvention',
              e.target.value as DayCountConvention,
            )
          }
          className={INPUT_CLASS}
        >
          {Object.entries(DAY_COUNT_LABELS).map(([k, label]) => (
            <option key={k} value={k}>
              {label}
            </option>
          ))}
        </select>
      </FormField>

      <FormField label="Issue Date" htmlFor="inline-issueDate" required>
        <input
          id="inline-issueDate"
          type="date"
          value={value.issueDate}
          onChange={(e) => updateField('issueDate', e.target.value)}
          className={INPUT_CLASS}
        />
      </FormField>

      <FormField label="Settlement Date" htmlFor="inline-settlementDate" required>
        <input
          id="inline-settlementDate"
          type="date"
          value={value.settlementDate}
          onChange={(e) => updateField('settlementDate', e.target.value)}
          className={INPUT_CLASS}
        />
      </FormField>

      <FormField label="Maturity Date" htmlFor="inline-maturityDate" required>
        <input
          id="inline-maturityDate"
          type="date"
          value={value.maturityDate}
          onChange={(e) => updateField('maturityDate', e.target.value)}
          className={INPUT_CLASS}
        />
      </FormField>
    </div>
  );
}
