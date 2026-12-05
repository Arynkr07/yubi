import {
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import type { SensitivityPoint } from '../../types/analytics';

interface SensitivityChartProps {
  baseCleanPrice: number;
  baseDirtyPrice: number;
  currency: string;
  scenarios: SensitivityPoint[];
}

export function SensitivityChart({
  baseCleanPrice,
  baseDirtyPrice,
  currency,
  scenarios,
}: SensitivityChartProps) {
  const sorted = [...scenarios].sort((a, b) => a.shockBps - b.shockBps);
  const data = sorted.map((point) => ({
    shockLabel: `${point.shockBps > 0 ? '+' : ''}${point.shockBps} bps`,
    shockBps: point.shockBps,
    cleanPrice: point.cleanPrice,
    dirtyPrice: point.dirtyPrice,
    baseCleanPrice,
    baseDirtyPrice,
  }));

  return (
    <ResponsiveContainer width="100%" height="100%">
      <LineChart data={data} margin={{ top: 10, right: 20, left: 6, bottom: 4 }}>
        <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
        <XAxis
          dataKey="shockLabel"
          tick={{ fontSize: 11, fill: '#475569' }}
        />
        <YAxis
          tick={{ fontSize: 11, fill: '#475569' }}
          domain={['auto', 'auto']}
          tickFormatter={(v: number) => v.toFixed(2)}
        />
        <Tooltip
          contentStyle={{
            fontSize: 12,
            borderRadius: 6,
            borderColor: '#cbd5e1',
          }}
          formatter={(value: unknown, name: unknown) => [
            `${currency} ${Number(value).toFixed(4)}`,
            name === 'cleanPrice'
              ? 'Shocked Clean Price'
              : name === 'dirtyPrice'
                ? 'Shocked Dirty Price'
                : 'Base Clean Price',
          ]}
        />
        <Legend wrapperStyle={{ fontSize: 12 }} />
        <ReferenceLine
          y={baseCleanPrice}
          stroke="#94a3b8"
          strokeDasharray="4 4"
          label={{
            value: `Base Clean (${baseCleanPrice.toFixed(2)})`,
            position: 'insideTopRight',
            fill: '#64748b',
            fontSize: 11,
          }}
        />
        <Line
          type="monotone"
          dataKey="cleanPrice"
          name="cleanPrice"
          stroke="#16305c"
          strokeWidth={2.5}
          dot={{ r: 4, fill: '#16305c' }}
        />
        <Line
          type="monotone"
          dataKey="dirtyPrice"
          name="dirtyPrice"
          stroke="#059669"
          strokeWidth={2}
          dot={{ r: 3.5, fill: '#059669' }}
        />
      </LineChart>
    </ResponsiveContainer>
  );
}
