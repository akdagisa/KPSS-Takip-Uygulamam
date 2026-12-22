import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, HashRouter, Route, Routes } from 'react-router-dom'
import { IS_DEMO } from './lib/demo'
import './index.css'
import AuthGate from './components/AuthGate'
import Layout from './components/Layout'
import DashboardPage from './pages/DashboardPage'
import SubjectsPage from './pages/SubjectsPage'
import PlannerPage from './pages/PlannerPage'
import SessionsPage from './pages/SessionsPage'
import ExamsPage from './pages/ExamsPage'
import SettingsPage from './pages/SettingsPage'
import AnalysisPage from './pages/AnalysisPage'
import CalendarPage from './pages/CalendarPage'
import ReportsPage from './pages/ReportsPage'
import CoachPage from './pages/CoachPage'

// Demo tek HTML dosyası olarak yayınlanır: sunucu yönlendirmesi olmadığı için hash tabanlı router.
const Router = IS_DEMO ? HashRouter : BrowserRouter
if (IS_DEMO) await import('./demo/installDemo')

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AuthGate>
    <Router>
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<DashboardPage />} />
          <Route path="subjects" element={<SubjectsPage />} />
          <Route path="planner" element={<PlannerPage />} />
          <Route path="sessions" element={<SessionsPage />} />
          <Route path="exams" element={<ExamsPage />} />
          <Route path="analysis" element={<AnalysisPage />} />
          <Route path="calendar" element={<CalendarPage />} />
          <Route path="reports" element={<ReportsPage />} />
          <Route path="coach" element={<CoachPage />} />
          <Route path="settings" element={<SettingsPage />} />
        </Route>
      </Routes>
    </Router>
    </AuthGate>
  </StrictMode>,
)
