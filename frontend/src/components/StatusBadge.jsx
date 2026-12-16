import { Badge } from '@/components/ui/badge';
import { formatCurrencyPaise } from '@/lib/formatters';

function AvailabilityBadge({ availableCopies, totalCopies, archived }) {
  if (archived) {
    return <Badge variant="neutral">Archived</Badge>;
  }
  if (availableCopies > 0) {
    return (
      <Badge variant="success" className="tabular-nums">
        {availableCopies} of {totalCopies} available
      </Badge>
    );
  }
  return <Badge variant="warning">Out of stock</Badge>;
}

function MatchBadge({ matchType }) {
  if (!matchType) return null;
  if (matchType === 'EXACT') {
    return <Badge variant="primary">Exact match</Badge>;
  }
  if (matchType === 'PARTIAL') {
    return <Badge variant="accent">Match</Badge>;
  }
  return <Badge variant="accent">Similar match</Badge>;
}

function LoanStatusBadge({ loan }) {
  if (!loan) return null;
  if (loan.status === 'RETURNED') {
    return <Badge variant="neutral">Returned</Badge>;
  }
  if (loan.overdue) {
    return (
      <Badge variant="destructive" className="tabular-nums">
        Overdue · {loan.overdueDays}d
      </Badge>
    );
  }
  if (loan.dueSoon) {
    return <Badge variant="warning">Due soon</Badge>;
  }
  return <Badge variant="success">Active</Badge>;
}

function FineStatusBadge({ loan }) {
  if (!loan) return null;
  if (loan.finePaise <= 0) {
    return <span className="text-xs text-[#7E8580] tabular-nums">₹0</span>;
  }
  if (loan.status === 'ACTIVE') {
    return (
      <Badge variant="destructive" className="tabular-nums">
        {formatCurrencyPaise(loan.finePaise)} accruing
      </Badge>
    );
  }
  if (loan.fineSettled) {
    return (
      <Badge variant="success" className="tabular-nums">
        {formatCurrencyPaise(loan.finePaise)} settled
      </Badge>
    );
  }
  return (
    <Badge variant="warning" className="tabular-nums">
      {formatCurrencyPaise(loan.finePaise)} unsettled
    </Badge>
  );
}

export { AvailabilityBadge, FineStatusBadge, LoanStatusBadge, MatchBadge, ReservationStatusBadge };

function ReservationStatusBadge({ status, waitingPosition }) {
  if (!status) return null;
  if (status === 'READY') {
    return <Badge variant="success">Ready for pickup</Badge>;
  }
  if (status === 'WAITING') {
    return (
      <Badge variant="warning" className="tabular-nums">
        {waitingPosition ? `Waiting · #${waitingPosition}` : 'Waiting'}
      </Badge>
    );
  }
  if (status === 'FULFILLED') {
    return <Badge variant="primary">Issued</Badge>;
  }
  if (status === 'EXPIRED') {
    return <Badge variant="destructive">Expired</Badge>;
  }
  return <Badge variant="neutral">Cancelled</Badge>;
}
