import { Navigate, Route, Routes } from 'react-router-dom'
import RequireAuth from './auth/RequireAuth'
import Layout from './components/Layout'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'
import { panels } from './panels/registry'

export default function App() {
    return (
        <Layout>
            <Routes>
                <Route path="/login" element={<LoginPage />} />
                <Route path="/register" element={<RegisterPage />} />
                {panels.map(panel => (
                    <Route
                        key={panel.id}
                        path={panel.path}
                        element={<RequireAuth>{panel.element}</RequireAuth>}
                    />
                ))}
                <Route path="*" element={<Navigate to="/teams" replace />} />
            </Routes>
        </Layout>
    )
}