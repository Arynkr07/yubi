import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import type { CashFlowValuation } from '../../types/pricing';

interface YieldCurveChartProps {
  points: CashFlowValuation[];
}

export function YieldCurveChart({ points }: YieldCurveChartProps) {
  const data = points.map((p) => ({
    tenorYears: p.yearFraction,
    ratePct: Number((p.discountRate * 100).toFixed(4)),
    discountFactor: p.discountFactor,
    paymentDate: p.paymentDate,
  }));

  return (
    <ResponsiveContainer width="100%" height="100%">
      <LineChart data={data} margin={{ top: 8, right: 16, left: 0, bottom: 4 }}>
        <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
        <XAxis
          dataKey="tenorYears"
          tick={{ fontSize: 11, fill: '#475569' }}
          tickFormatter={(v: number) => `${v.toFixed(1)}Y`}
        />
        <YAxis
          tick={{ fontSize: 11, fill: '#475569' }}
          domain={['auto', 'auto']}
          tickFormatter={(v: number) => `${v.toFixed(2)}%`}
        />
        <Tooltip
          contentStyle={{
            fontSize: 12,
            borderRadius: 6,
            borderColor: '#cbd5e1',
          }}
          formatter={(value: unknown, name: unknown) => {
            if (name === 'ratePct') {
              return [`${Number(value).toFixed(4)}%`, 'Interpolated Zero Rate'];
            }
            return [String(value), String(name)];
          }}
          labelFormatter={(label: unknown) =>
            `Tenor: ${Number(label).toFixed(4)} years`
          }
        />
        <Line
          type="monotone"
          dataKey="ratePct"
          stroke="#16305c"
          strokeWidth={2}
          dot={{ r: 3.5, fill: '#059669', strokeWidth: 1, stroke: '#ffffff' }}
          activeDot={{ r: 5 }}
        />
      </LineChart>
    </ResponsiveContainer>
  );
}
