import { NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { navPanels } from '../panels/registry'

export default function NavBar() {
    const { user, logout } = useAuth()
    const navigate = useNavigate()
    if (!user) return null
    return (
        <nav style={{ display: 'flex', gap: 16, padding: 12, borderBottom: '1px solid #ddd' }}>
            <strong>EscapeHub</strong>
            {navPanels.map(panel => (
                <NavLink key={panel.id} to={panel.path} end>{panel.title}</NavLink>
            ))}
            <span style={{ marginLeft: 'auto' }}>{user.username}</span>
            <button onClick={async () => { await logout(); navigate('/login') }}>Έξοδος</button>
        </nav>
    )
}