import { z } from 'zod';

const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;
const UUID_REGEX =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export const couponFrequencyEnum = z.enum([
  'ANNUAL',
  'SEMIANNUAL',
  'QUARTERLY',
  'MONTHLY',
  'ZERO',
]);

export const dayCountConventionEnum = z.enum([
  'ACT_ACT_ISDA',
  'ACT_360',
  'ACT_365_FIXED',
  'THIRTY_360_US',
  'THIRTY_E_360',
]);

export const createBondSchema = z
  .object({
    bondCode: z
      .string()
      .max(64, 'Bond code must be at most 64 characters')
      .optional()
      .or(z.literal('')),
    faceValue: z
      .number({ invalid_type_error: 'Face value is required' })
      .positive('Face value must be strictly positive'),
    couponRate: z
      .number({ invalid_type_error: 'Coupon rate is required' })
      .min(0, 'Coupon rate must be non-negative'),
    couponFrequency: couponFrequencyEnum,
    issueDate: z.string().regex(ISO_DATE_REGEX, 'Valid issue date is required'),
    maturityDate: z
      .string()
      .regex(ISO_DATE_REGEX, 'Valid maturity date is required'),
    settlementDate: z
      .string()
      .regex(ISO_DATE_REGEX, 'Valid settlement date is required'),
    currency: z
      .string()
      .trim()
      .toUpperCase()
      .regex(/^[A-Z]{3}$/, 'Currency must be a 3-letter uppercase ISO code'),
    dayCountConvention: dayCountConventionEnum,
    redemptionValue: z
      .number({ invalid_type_error: 'Redemption value must be a valid number' })
      .positive('Redemption value must be strictly positive')
      .optional(),
    firstCouponDate: z
      .string()
      .regex(ISO_DATE_REGEX, 'Invalid date format')
      .optional()
      .or(z.literal('')),
    penultimateCouponDate: z
      .string()
      .regex(ISO_DATE_REGEX, 'Invalid date format')
      .optional()
      .or(z.literal('')),
  })
  .superRefine((data, ctx) => {
    if (data.couponFrequency === 'ZERO' && data.couponRate > 0) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['couponRate'],
        message: 'Zero-coupon bond must have couponRate = 0',
      });
    }
    if (data.maturityDate <= data.issueDate) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['maturityDate'],
        message: 'Maturity date must be strictly after issue date',
      });
    }
    if (
      data.settlementDate < data.issueDate ||
      data.settlementDate > data.maturityDate
    ) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['settlementDate'],
        message:
          'Settlement date must lie between issue date and maturity date',
      });
    }
    if (data.firstCouponDate) {
      if (
        data.firstCouponDate <= data.issueDate ||
        data.firstCouponDate > data.maturityDate
      ) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['firstCouponDate'],
          message:
            'First coupon date must be after issue date and on/before maturity date',
        });
      }
    }
    if (data.penultimateCouponDate) {
      if (
        data.penultimateCouponDate <= data.issueDate ||
        data.penultimateCouponDate >= data.maturityDate
      ) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['penultimateCouponDate'],
          message:
            'Penultimate coupon date must be strictly between issue date and maturity date',
        });
      }
    }
    if (
      data.firstCouponDate &&
      data.penultimateCouponDate &&
      data.firstCouponDate > data.penultimateCouponDate
    ) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['firstCouponDate'],
        message: 'First coupon date must not follow penultimate coupon date',
      });
    }
  });

export type CreateBondFormValues = z.infer<typeof createBondSchema>;

export function isValidUuid(value: string): boolean {
  return UUID_REGEX.test(value.trim());
}

export function isValidIsoDate(value: string): boolean {
  return ISO_DATE_REGEX.test(value.trim());
}
