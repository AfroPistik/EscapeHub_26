import { Link, Navigate, Route, Routes, useNavigate } from 'react-router-dom'
import { useAuth } from './auth/AuthContext'
import RequireAuth from './auth/RequireAuth'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'
import { MyTeamsPage } from './pages/MyTeamsPage'
import JoinTeamPage from './pages/JoinTeamPage'
import TeamDetailPage from './pages/TeamDetailPage'

function NavBar() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  if (!user) return null
  return (
    <nav style={{ display: 'flex', gap: 16, padding: 12, borderBottom: '1px solid #ddd' }}>
      <strong>EscapeHub</strong>
      <Link to="/teams">Οι ομάδες μου</Link>
      <Link to="/teams/join">Ένταξη με κωδικό</Link>
      <span style={{ marginLeft: 'auto' }}>{user.username}</span>
      <button onClick={async () => { await logout(); navigate('/login') }}>Έξοδος</button>
    </nav>
  )
}

export default function App() {
  return (
    <>
      <NavBar />
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/teams" element={<RequireAuth><MyTeamsPage /></RequireAuth>} />
        <Route path="/teams/join" element={<RequireAuth><JoinTeamPage /></RequireAuth>} />
        <Route path="/teams/:id" element={<RequireAuth><TeamDetailPage /></RequireAuth>} />
        <Route path="*" element={<Navigate to="/teams" replace />} />
      </Routes>
    </>
  )
}