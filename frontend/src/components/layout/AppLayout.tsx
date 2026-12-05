import { useState, type ReactNode } from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import {
  Activity,
  Calculator,
  Database,
  Layers,
  LayoutDashboard,
  Menu,
  RefreshCw,
  ShieldCheck,
  User,
  X,
} from 'lucide-react';
import { DISPLAY_API_TARGET } from '../../services/api';
import { useApiHealth } from '../../hooks/useApiHealth';
import { StatusBadge } from '../common/StatusBadge';

interface NavItem {
  to: string;
  label: string;
  title: string;
  icon: ReactNode;
}

const NAV_ITEMS: NavItem[] = [
  {
    to: '/',
    label: 'Overview',
    title: 'Executive Overview',
    icon: <LayoutDashboard className="h-4 w-4" />,
  },
  {
    to: '/bonds',
    label: 'Bond Registry',
    title: 'Bond Registry',
    icon: <Database className="h-4 w-4" />,
  },
  {
    to: '/pricing',
    label: 'Bond Pricing',
    title: 'Bond Pricing Workspace',
    icon: <Calculator className="h-4 w-4" />,
  },
  {
    to: '/analytics',
    label: 'Risk Analytics',
    title: 'Risk Analytics',
    icon: <Activity className="h-4 w-4" />,
  },
  {
    to: '/bulk-pricing',
    label: 'Bulk Pricing',
    title: 'Bulk Pricing Workspace',
    icon: <Layers className="h-4 w-4" />,
  },
];

interface AppLayoutProps {
  onGlobalRefresh: () => void;
  refreshing?: boolean;
  children: ReactNode;
}

export function AppLayout({
  onGlobalRefresh,
  refreshing = false,
  children,
}: AppLayoutProps) {
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const location = useLocation();
  const { status, refreshHealth } = useApiHealth();

  const currentNav =
    NAV_ITEMS.find((item) => item.to === location.pathname) ?? NAV_ITEMS[0];

  const handleRefreshAll = () => {
    void refreshHealth();
    onGlobalRefresh();
  };

  return (
    <div className="flex min-h-screen bg-slate-50 text-slate-900">
      {/* Mobile backdrop */}
      {mobileNavOpen && (
        <div
          className="fixed inset-0 z-30 bg-slate-900/40 lg:hidden"
          onClick={() => setMobileNavOpen(false)}
        />
      )}

      {/* Persistent Sidebar */}
      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-60 flex-col border-r border-slate-200 bg-navy-950 text-slate-200 transition-transform duration-200 lg:static lg:translate-x-0 ${
          mobileNavOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex h-14 items-center justify-between border-b border-navy-800 px-4">
          <div className="flex items-center gap-2.5">
            <div className="flex h-8 w-8 items-center justify-center rounded-md bg-emerald-500/15 text-emerald-400 ring-1 ring-emerald-400/30">
              <ShieldCheck className="h-4 w-4" />
            </div>
            <div>
              <span className="text-sm font-semibold tracking-tight text-white">
                BondIQ
              </span>
              <span className="block text-[10px] font-medium uppercase tracking-wider text-slate-400">
                Fixed Income Terminal
              </span>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setMobileNavOpen(false)}
            className="rounded p-1 text-slate-400 hover:bg-navy-800 hover:text-white lg:hidden"
            aria-label="Close navigation"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <nav className="flex-1 space-y-1 px-2.5 py-4" aria-label="Primary">
          {NAV_ITEMS.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.to === '/'}
              onClick={() => setMobileNavOpen(false)}
              className={({ isActive }) =>
                `flex items-center gap-2.5 rounded-md px-3 py-2 text-xs font-medium transition ${
                  isActive
                    ? 'bg-navy-800 text-white ring-1 ring-navy-700'
                    : 'text-slate-300 hover:bg-navy-900 hover:text-white'
                }`
              }
            >
              {item.icon}
              <span>{item.label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-navy-800 p-3 text-[11px] text-slate-400">
          <p className="font-medium text-slate-300">Engine Endpoint</p>
          <p className="mt-0.5 truncate font-mono text-[10px] text-slate-400">
            {DISPLAY_API_TARGET}
          </p>
          <p className="mt-1.5 text-[10px] text-slate-500">
            DECIMAL128 · HALF_EVEN
          </p>
        </div>
      </aside>

      {/* Main Content Shell */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Top Navigation Bar */}
        <header className="sticky top-0 z-20 flex h-14 items-center justify-between border-b border-slate-200 bg-white px-4 sm:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setMobileNavOpen(true)}
              className="rounded-md border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100 lg:hidden"
              aria-label="Open navigation"
            >
              <Menu className="h-4 w-4" />
            </button>
            <div className="flex items-center gap-2 lg:hidden">
              <span className="text-sm font-semibold text-navy-900">
                BondIQ
              </span>
              <span className="text-slate-300">/</span>
            </div>
            <h2 className="text-sm font-semibold text-slate-900">
              {currentNav.title}
            </h2>
          </div>

          <div className="flex items-center gap-2.5 sm:gap-3">
            <StatusBadge
              dot
              variant={
                status === 'connected'
                  ? 'success'
                  : status === 'disconnected'
                    ? 'danger'
                    : 'neutral'
              }
            >
              {status === 'connected'
                ? 'API Connected'
                : status === 'disconnected'
                  ? 'API Offline'
                  : 'Checking API'}
            </StatusBadge>

            <button
              type="button"
              onClick={handleRefreshAll}
              className="inline-flex items-center gap-1.5 rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 transition hover:bg-slate-50"
              title="Refresh data and API status"
            >
              <RefreshCw
                className={`h-3.5 w-3.5 ${refreshing ? 'animate-spin' : ''}`}
              />
              <span className="hidden sm:inline">Refresh</span>
            </button>

            <div
              className="flex h-8 w-8 items-center justify-center rounded-full border border-slate-200 bg-navy-50 text-navy-800"
              title="Institutional Desk Analyst"
            >
              <User className="h-4 w-4" />
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-7xl flex-1 p-4 sm:p-6">
          {children}
        </main>
      </div>
    </div>
  );
}
