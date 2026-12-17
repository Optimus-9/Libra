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
import { useTheme } from '@/hooks/useTheme';
import { EmptyState } from '@/components/EmptyState';

function formatShortIsoDate(isoDate) {
  if (!isoDate || isoDate.length < 10) return isoDate || '';
  return isoDate.slice(5);
}

function getChartPalette(isDark) {
  return isDark
    ? {
        grid: '#333734',
        axis: '#4D534F',
        tick: '#B5BBB7',
        primaryBar: '#5AA483',
        accentBar: '#D9AF71',
        tooltipStyle: {
          backgroundColor: '#242725',
          borderColor: '#4D534F',
          borderRadius: '8px',
          color: '#EDEFEA',
          fontSize: '12px',
        },
        itemStyle: { color: '#EDEFEA' },
      }
    : {
        grid: '#E3E1D9',
        axis: '#E3E1D9',
        tick: '#5A625D',
        primaryBar: '#263F35',
        accentBar: '#B68D57',
        tooltipStyle: {
          backgroundColor: '#FFFFFF',
          borderColor: '#E3E1D9',
          borderRadius: '8px',
          color: '#202622',
          fontSize: '12px',
        },
        itemStyle: { color: '#202622' },
      };
}

function BorrowingTrendChart({ data }) {
  const { isDark } = useTheme();
  const palette = getChartPalette(isDark);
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
          <CartesianGrid strokeDasharray="3 3" stroke={palette.grid} vertical={false} />
          <XAxis
            dataKey="shortDate"
            tick={{ fill: palette.tick, fontSize: 11 }}
            axisLine={{ stroke: palette.axis }}
            tickLine={false}
          />
          <YAxis
            tick={{ fill: palette.tick, fontSize: 11 }}
            axisLine={false}
            tickLine={false}
            allowDecimals={false}
          />
          <Tooltip
            contentStyle={palette.tooltipStyle}
            itemStyle={palette.itemStyle}
            labelFormatter={(label, payload) => payload?.[0]?.payload?.date || label}
            formatter={(value) => [value, 'Loans Issued']}
          />
          <Bar
            dataKey="count"
            name="Loans Issued"
            fill={palette.primaryBar}
            radius={[4, 4, 0, 0]}
          />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

function CategoryDemandChart({ data }) {
  const { isDark } = useTheme();
  const palette = getChartPalette(isDark);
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
          <CartesianGrid strokeDasharray="3 3" stroke={palette.grid} vertical={false} />
          <XAxis
            dataKey="category"
            height={46}
            tick={{ fill: palette.tick, fontSize: 11 }}
            axisLine={{ stroke: palette.axis }}
            tickLine={false}
            interval={0}
            angle={-15}
            textAnchor="end"
          />
          <YAxis
            tick={{ fill: palette.tick, fontSize: 11 }}
            axisLine={false}
            tickLine={false}
            allowDecimals={false}
          />
          <Tooltip
            contentStyle={palette.tooltipStyle}
            itemStyle={palette.itemStyle}
            formatter={(value) => [value, 'Total Loans']}
          />
          <Bar
            dataKey="count"
            name="Total Loans"
            fill={palette.accentBar}
            radius={[4, 4, 0, 0]}
          />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

export { BorrowingTrendChart, CategoryDemandChart };
