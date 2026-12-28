import { MyTeamsPage } from '../pages/MyTeamsPage'
import JoinTeamPage from '../pages/JoinTeamPage'
import TeamDetailPage from '../pages/TeamDetailPage'
import MissionPage from '../pages/MissionPage'
import MissionsCatalogPage from '../pages/MissionsCatalogPage'

/**
 * Μητρώο οθονών (panels). Κάθε αντικείμενο:
 *  - id:      μοναδικό όνομα (π.χ. 'teams')
 *  - path:    διαδρομή (π.χ. '/teams' ή '/teams/:id')
 *  - title:   τίτλος στο μενού
 *  - element: η σελίδα, π.χ. <MyTeamsPage />
 *  - nav:     true = εμφανίζεται στο επάνω μενού
 * Όλες οι οθόνες απαιτούν σύνδεση (RequireAuth). Οι σελίδες login/register είναι στο App.jsx.
 */
export const panels = [
    { id: 'teams', path: '/teams', title: 'Οι ομάδες μου', element: <MyTeamsPage />, nav: true },
    // Το React Router δίνει προτεραιότητα στο στατικό /teams/join έναντι του /teams/:id.
    { id: 'team-join', path: '/teams/join', title: 'Ένταξη με κωδικό', element: <JoinTeamPage />, nav: true },
    { id: 'team-detail', path: '/teams/:id', title: 'Ομάδα', element: <TeamDetailPage /> },
    { id: 'missions', path: '/missions', title: 'Αποστολές', element: <MissionsCatalogPage />, nav: true },
    { id: 'mission', path: '/sessions/:id', title: 'Αποστολή', element: <MissionPage />, nav: false },
]

export const navPanels = panels.filter(panel => panel.nav)