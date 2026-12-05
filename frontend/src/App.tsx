import { useState } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { ToastProvider } from './components/common/ToastProvider';
import { AppLayout } from './components/layout/AppLayout';
import { BondPricing } from './pages/BondPricing';
import { BondRegistry } from './pages/BondRegistry';
import { BulkPricing } from './pages/BulkPricing';
import { Dashboard } from './pages/Dashboard';
import { RiskAnalytics } from './pages/RiskAnalytics';

export function App() {
  const [refreshSignal, setRefreshSignal] = useState(0);

  return (
    <ToastProvider>
      <BrowserRouter>
        <AppLayout
          onGlobalRefresh={() => setRefreshSignal((prev) => prev + 1)}
        >
          <Routes>
            <Route
              path="/"
              element={<Dashboard refreshSignal={refreshSignal} />}
            />
            <Route
              path="/bonds"
              element={<BondRegistry refreshSignal={refreshSignal} />}
            />
            <Route
              path="/pricing"
              element={<BondPricing refreshSignal={refreshSignal} />}
            />
            <Route
              path="/analytics"
              element={<RiskAnalytics refreshSignal={refreshSignal} />}
            />
            <Route
              path="/bulk-pricing"
              element={<BulkPricing refreshSignal={refreshSignal} />}
            />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </AppLayout>
      </BrowserRouter>
    </ToastProvider>
  );
}

export default App;
