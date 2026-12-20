import { useEffect, useState } from 'react'

function formatTime(value) {
    if (!value) return ''
    const date = new Date(value)
    if (Number.isNaN(date.getTime())) return String(value)
    return date.toLocaleTimeString('el-GR', { hour: '2-digit', minute: '2-digit' })
}

export default function JournalPanel({
                                         entries = [],
                                         usernames = {},
                                         loading = false,
                                         error = '',
                                         onRefresh,
                                         onCombine,
                                         combining = false,
                                         pollIntervalMs = 0,
                                     }) {
    const [firstId, setFirstId] = useState('')
    const [secondId, setSecondId] = useState('')
    const [combineError, setCombineError] = useState('')
    const [combineStatus, setCombineStatus] = useState('')

    useEffect(() => {
        if (!pollIntervalMs || pollIntervalMs <= 0 || typeof onRefresh !== 'function') {
            return undefined
        }
        const timer = setInterval(() => {
            onRefresh()
        }, pollIntervalMs)
        return () => clearInterval(timer)
    }, [pollIntervalMs, onRefresh])

    async function handleCombineSubmit(e) {
        e.preventDefault()
        setCombineError('')
        setCombineStatus('')

        if (typeof onCombine !== 'function') return
        if (!firstId || !secondId) {
            setCombineError('Επίλεξε δύο στοιχεία για σύνδεση.')
            return
        }
        if (firstId === secondId) {
            setCombineError('Επίλεξε δύο διαφορετικά στοιχεία.')
            return
        }

        try {
            const result = await onCombine([firstId, secondId])
            setCombineStatus(result?.message || 'Ο συνδυασμός καταχωρήθηκε.')
            setFirstId('')
            setSecondId('')
        } catch (err) {
            setCombineError(err?.message || 'Κάτι πήγε στραβά. Δοκίμασε ξανά.')
        }
    }

    return (
        <section aria-labelledby="journal-title">
            <div
                style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    gap: 12,
                }}
            >
                <h2 id="journal-title">Ημερολόγιο ({entries.length})</h2>
                {typeof onRefresh === 'function' && (
                    <button
                        type="button"
                        onClick={onRefresh}
                        disabled={loading || combining}
                    >
                        {loading ? 'Ανανέωση...' : 'Ανανέωση'}
                    </button>
                )}
            </div>

            {loading && <p>Φόρτωση ημερολογίου...</p>}
            {!loading && error && <p role="alert">{error}</p>}
            {!loading && !error && entries.length === 0 && (
                <p>Το ημερολόγιο είναι κενό.</p>
            )}

            {!loading && !error && entries.length > 0 && (
                <ul>
                    {entries.map(entry => {
                        const memberName =
                            entry.addedByUsername ||
                            usernames[entry.addedByUserId] ||
                            'άγνωστο μέλος'
                        const timeLabel = formatTime(entry.createdAt)
                        return (
                            <li key={entry.id ?? entry.evidenceId}>
                                <strong>{entry.evidenceId}</strong>
                                {' — '}
                                <span>{memberName}</span>
                                {timeLabel && (
                                    <>
                                        {' · '}
                                        <time dateTime={entry.createdAt}>{timeLabel}</time>
                                    </>
                                )}
                            </li>
                        )
                    })}
                </ul>
            )}

            {typeof onCombine === 'function' && (
                <form onSubmit={handleCombineSubmit} style={{ marginTop: 12 }}>
                    <h3>Σύνδεση στοιχείων</h3>
                    <label htmlFor="journal-combine-first">Πρώτο στοιχείο</label>{' '}
                    <select
                        id="journal-combine-first"
                        value={firstId}
                        onChange={e => setFirstId(e.target.value)}
                        disabled={combining || entries.length < 2}
                    >
                        <option value="">-- Επιλογή --</option>
                        {entries.map(entry => (
                            <option
                                key={`first-${entry.id ?? entry.evidenceId}`}
                                value={entry.evidenceId}
                            >
                                {entry.evidenceId}
                            </option>
                        ))}
                    </select>

                    <label htmlFor="journal-combine-second" style={{ marginLeft: 8 }}>
                        Δεύτερο στοιχείο
                    </label>{' '}
                    <select
                        id="journal-combine-second"
                        value={secondId}
                        onChange={e => setSecondId(e.target.value)}
                        disabled={combining || entries.length < 2}
                    >
                        <option value="">-- Επιλογή --</option>
                        {entries.map(entry => (
                            <option
                                key={`second-${entry.id ?? entry.evidenceId}`}
                                value={entry.evidenceId}
                            >
                                {entry.evidenceId}
                            </option>
                        ))}
                    </select>

                    <button
                        type="submit"
                        disabled={combining || entries.length < 2}
                        style={{ marginLeft: 8 }}
                    >
                        {combining ? 'Σύνδεση...' : 'Σύνδεση'}
                    </button>

                    {combineError && <p role="alert">{combineError}</p>}
                    {combineStatus && <p role="status">{combineStatus}</p>}
                </form>
            )}
        </section>
    )
}