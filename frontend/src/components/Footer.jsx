// Οι τιμές μπαίνουν από το vite.config.js (define). Στα tests μπορεί να λείπουν.
const version = typeof __APP_VERSION__ !== 'undefined' ? __APP_VERSION__ : 'dev'
const commit = typeof __COMMIT_HASH__ !== 'undefined' ? __COMMIT_HASH__ : 'unknown'

export default function Footer() {
    return (
        <footer style={{ padding: 12, borderTop: '1px solid #ddd', fontSize: 12, color: '#666' }}>
            EscapeHub · έκδοση {version} · commit {commit}
        </footer>
    )
}