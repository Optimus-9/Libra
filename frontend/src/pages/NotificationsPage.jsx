import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertTriangle, Bell, BookmarkCheck, Clock, EyeOff, RotateCcw } from 'lucide-react';
import { fetchMyNotifications, normalizeApiError } from '@/api/client';
import { formatTimestamp } from '@/lib/formatters';
import { useAuth } from '@/hooks/useAuth';
import { AppShell } from '@/components/AppShell';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';

function readSessionDismissed(userId) {
  if (!userId) return [];
  try {
    const raw = window.sessionStorage.getItem(`libra_dismissed_alerts_${userId}`);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

export default function NotificationsPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [alerts, setAlerts] = useState([]);
  const [dismissedIds, setDismissedIds] = useState(() => readSessionDismissed(user?.id));
  const [showDismissed, setShowDismissed] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    fetchMyNotifications(controller.signal)
      .then((list) => {
        if (controller.signal.aborted) return;
        setError('');
        setAlerts(list || []);
        setLoading(false);
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load notifications.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [reloadKey]);

  function saveDismissed(nextIds) {
    setDismissedIds(nextIds);
    if (user?.id) {
      try {
        window.sessionStorage.setItem(
          `libra_dismissed_alerts_${user.id}`,
          JSON.stringify(nextIds)
        );
      } catch {
        // Session storage unavailable; keep in-memory dismissal cleanly.
      }
    }
  }

  function handleDismiss(id) {
    if (dismissedIds.includes(id)) return;
    saveDismissed([...dismissedIds, id]);
  }

  function handleRestoreAll() {
    saveDismissed([]);
    setShowDismissed(false);
  }

  function renderTypeMeta(type) {
    if (type === 'OVERDUE') {
      return { icon: AlertTriangle, variant: 'destructive', label: 'Overdue' };
    }
    if (type === 'RESERVATION_READY') {
      return { icon: BookmarkCheck, variant: 'success', label: 'Ready to collect' };
    }
    return { icon: Clock, variant: 'warning', label: 'Due Soon' };
  }

  const overdueCount = alerts.filter((a) => a.type === 'OVERDUE').length;
  const readyCount = alerts.filter((a) => a.type === 'RESERVATION_READY').length;
  const dueSoonCount = alerts.filter((a) => a.type === 'DUE_SOON').length;

  const visibleAlerts = showDismissed
    ? alerts
    : alerts.filter((a) => !dismissedIds.includes(a.id));

  const hiddenCount = alerts.filter((a) => dismissedIds.includes(a.id)).length;

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="Alert Feed"
          title="Notification Centre"
          description="Live reminders derived from your active loan due dates, overdue status, and ready pickup holds."
          actions={
            hiddenCount > 0 ? (
              <Button variant="outline" size="sm" onClick={handleRestoreAll}>
                <RotateCcw className="h-3.5 w-3.5" />
                Restore {hiddenCount} dismissed (session)
              </Button>
            ) : null
          }
        />

        <div className="grid gap-4 sm:grid-cols-3">
          <StatCard
            label="Overdue Alerts"
            value={loading ? '—' : overdueCount}
            caption="Loans past return due date"
            icon={AlertTriangle}
          />
          <StatCard
            label="Ready Pickups"
            value={loading ? '—' : readyCount}
            caption="Held copies awaiting desk collection"
            icon={BookmarkCheck}
          />
          <StatCard
            label="Due Within 2 Days"
            value={loading ? '—' : dueSoonCount}
            caption="Upcoming loan return dates"
            icon={Clock}
          />
        </div>

        {error ? (
          <ErrorState
            message={error}
            onRetry={() => {
              setError('');
              setLoading(true);
              setReloadKey((k) => k + 1);
            }}
          />
        ) : loading ? (
          <div className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
            {[1, 2, 3].map((n) => (
              <Skeleton key={n} className="h-16 w-full" />
            ))}
          </div>
        ) : visibleAlerts.length === 0 ? (
          <EmptyState
            icon={Bell}
            title={alerts.length > 0 ? 'All alerts hidden for this session' : 'No urgent library alerts'}
            description={
              alerts.length > 0
                ? 'Dismissed reminders only apply to this browser session and do not resolve underlying loans or holds.'
                : 'Due-soon notices, overdue alerts, and READY reservation pickups will appear automatically when triggered.'
            }
            actionLabel={alerts.length > 0 ? 'Show dismissed alerts' : 'Find books'}
            onAction={() => {
              if (alerts.length > 0) {
                setShowDismissed(true);
              } else {
                navigate('/app/books');
              }
            }}
          />
        ) : (
          <div className="space-y-3">
            {visibleAlerts.map((alert) => {
              const meta = renderTypeMeta(alert.type);
              const Icon = meta.icon;
              return (
                <div
                  key={alert.id}
                  className="flex flex-col justify-between gap-4 rounded-[10px] border border-[#E3E1D9] bg-white p-4 shadow-[0_1px_2px_rgba(32,38,34,0.04)] sm:flex-row sm:items-center"
                >
                  <div className="flex items-start gap-3">
                    <div className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] text-[#263F35]">
                      <Icon className="h-4 w-4" />
                    </div>
                    <div className="space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <Badge variant={meta.variant}>{meta.label}</Badge>
                        <h3 className="text-sm font-semibold text-[#202622]">{alert.title}</h3>
                      </div>
                      <p className="text-xs leading-relaxed text-[#5A625D]">{alert.message}</p>
                      <p className="font-mono text-[11px] text-[#7E8580]">
                        {alert.type === 'RESERVATION_READY'
                          ? `Deadline: ${formatTimestamp(alert.timestamp)}`
                          : `Due date: ${alert.relevantDate}`}
                      </p>
                    </div>
                  </div>

                  <div className="flex shrink-0 flex-wrap items-center gap-2">
                    <Link to={alert.actionRoute || '/app/my-loans'}>
                      <Button size="sm" variant="outline">
                        Open Details
                      </Button>
                    </Link>
                    {!dismissedIds.includes(alert.id) && (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => handleDismiss(alert.id)}
                        title="Dismiss for this browser session"
                      >
                        <EyeOff className="h-3.5 w-3.5" />
                        Dismiss
                      </Button>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </AppShell>
  );
}
