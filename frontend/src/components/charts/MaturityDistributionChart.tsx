import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import type { BondResponse } from '../../types/bond';

interface MaturityDistributionChartProps {
  bonds: BondResponse[];
}

export function MaturityDistributionChart({
  bonds,
}: MaturityDistributionChartProps) {
  const byYear = new Map<
    string,
    { year: string; bondCount: number; totalFaceValue: number }
  >();

  for (const bond of bonds) {
    const year = bond.maturityDate.slice(0, 4);
    const existing = byYear.get(year) ?? {
      year,
      bondCount: 0,
      totalFaceValue: 0,
    };
    existing.bondCount += 1;
    existing.totalFaceValue += bond.faceValue;
    byYear.set(year, existing);
  }

  const data = Array.from(byYear.values()).sort((a, b) =>
    a.year.localeCompare(b.year),
  );

  return (
    <ResponsiveContainer width="100%" height="100%">
      <BarChart data={data} margin={{ top: 8, right: 16, left: 0, bottom: 4 }}>
        <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
        <XAxis dataKey="year" tick={{ fontSize: 11, fill: '#475569' }} />
        <YAxis
          allowDecimals={false}
          tick={{ fontSize: 11, fill: '#475569' }}
        />
        <Tooltip
          contentStyle={{
            fontSize: 12,
            borderRadius: 6,
            borderColor: '#cbd5e1',
          }}
          formatter={(value: unknown, name: unknown) => {
            if (name === 'bondCount') {
              return [String(value), 'Registered Bonds'];
            }
            return [String(value), String(name)];
          }}
        />
        <Bar
          dataKey="bondCount"
          fill="#16305c"
          radius={[4, 4, 0, 0]}
          maxBarSize={42}
        />
      </BarChart>
    </ResponsiveContainer>
  );
}
