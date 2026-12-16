import { BarChart3 } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { EmptyState } from '@/components/EmptyState';

function formatShortIsoDate(isoDate) {
  if (!isoDate || isoDate.length < 10) return isoDate || '';
  return isoDate.slice(5);
}

const TOOLTIP_STYLE = {
  backgroundColor: '#FFFFFF',
  borderColor: '#E3E1D9',
  borderRadius: '8px',
  fontSize: '12px',
};

function BorrowingTrendChart({ data }) {
  const chartData = (data || []).map((item) => ({
    ...item,
    shortDate: formatShortIsoDate(item.date),
  }));

  if (chartData.length === 0) {
    return (
      <EmptyState
        icon={BarChart3}
        title="No borrowing activity yet"
        description="Daily checkout counts for the past 7 calendar days will appear once loans are recorded."
      />
    );
  }

  return (
    <div className="h-64 w-full sm:h-72">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={chartData} margin={{ top: 8, right: 12, left: -16, bottom: 8 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="#E3E1D9" vertical={false} />
          <XAxis
            dataKey="shortDate"
            tick={{ fill: '#5A625D', fontSize: 11 }}
            axisLine={{ stroke: '#E3E1D9' }}
            tickLine={false}
          />
          <YAxis
            tick={{ fill: '#5A625D', fontSize: 11 }}
            axisLine={false}
            tickLine={false}
            allowDecimals={false}
          />
          <Tooltip
            contentStyle={TOOLTIP_STYLE}
            labelFormatter={(label, payload) => payload?.[0]?.payload?.date || label}
            formatter={(value) => [value, 'Loans Issued']}
          />
          <Bar dataKey="count" name="Loans Issued" fill="#263F35" radius={[4, 4, 0, 0]} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

function CategoryDemandChart({ data }) {
  const chartData = data || [];

  if (chartData.length === 0) {
    return (
      <EmptyState
        icon={BarChart3}
        title="No category demand recorded"
        description="Category borrowing distribution populates once books have been checked out."
      />
    );
  }

  return (
    <div className="h-64 w-full sm:h-72">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={chartData} margin={{ top: 8, right: 12, left: -16, bottom: 20 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="#E3E1D9" vertical={false} />
          <XAxis
            dataKey="category"
            height={46}
            tick={{ fill: '#5A625D', fontSize: 11 }}
            axisLine={{ stroke: '#E3E1D9' }}
            tickLine={false}
            interval={0}
            angle={-15}
            textAnchor="end"
          />
          <YAxis
            tick={{ fill: '#5A625D', fontSize: 11 }}
            axisLine={false}
            tickLine={false}
            allowDecimals={false}
          />
          <Tooltip contentStyle={TOOLTIP_STYLE} formatter={(value) => [value, 'Total Loans']} />
          <Bar dataKey="count" name="Total Loans" fill="#B68D57" radius={[4, 4, 0, 0]} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

export { BorrowingTrendChart, CategoryDemandChart };
