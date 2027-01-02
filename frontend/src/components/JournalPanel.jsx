import { useEffect, useRef, useState } from 'react'

function formatTimestamp(value) {
    if (!value) return ''
    const date = new Date(value)
    if (Number.isNaN(date.getTime())) return String(value)
    return date.toLocaleString('el-GR')
}

// T3: UI πάνελ ημερολογίου — εμφανίζει τις καταχωρήσεις χωρίς δεύτερη ταξινόμηση.
export default function JournalPanel({
                                         entries,
                                         usernames,
                                         evidenceTitles = {},
                                         loading,
                                         error,
                                         onRefresh,
                                         onCombine,
                                         combining = false,
                                     }) {
    const [firstId, setFirstId] = useState('')
    const [secondId, setSecondId] = useState('')
    const [combineError, setCombineError] = useState('')
    const [combineStatus, setCombineStatus] = useState('')

    const mountedRef = useRef(true)
    useEffect(() => {
        mountedRef.current = true
        return () => {
            mountedRef.current = false
        }
    }, [])

    function handleFirstChange(e) {
        const nextValue = e.target.value
        setFirstId(nextValue)
        setCombineError('')
        setCombineStatus('')
        if (nextValue && nextValue === secondId) {
            setSecondId('')
        }
    }

    function handleSecondChange(e) {
        setSecondId(e.target.value)
        setCombineError('')
        setCombineStatus('')
    }

    async function handleCombineSubmit(e) {
        e.preventDefault()
        setCombineError('')
        setCombineStatus('')

        if (!onCombine) return
        if (!firstId || !secondId) {
            setCombineError('Επίλεξε δύο στοιχεία για σύνδεση.')
            return
        }
        if (firstId === secondId) {
            setCombineError('Επίλεξε δύο διαφορετικά στοιχεία.')
            return
        }

        try {
            const statusText = await onCombine([firstId, secondId])
            if (!mountedRef.current) return
            setCombineStatus(statusText || 'Ο συνδυασμός ολοκληρώθηκε.')
            setFirstId('')
            setSecondId('')
        } catch (err) {
            if (!mountedRef.current) return
            setCombineError(err?.message || 'Κάτι πήγε στραβά. Δοκίμασε ξανά.')
        }
    }

    const showInitialLoading = loading && entries.length === 0

    return (
        <section aria-labelledby="journal-title">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
                <h2 id="journal-title">Ημερολόγιο ({entries.length})</h2>
                <button type="button" onClick={onRefresh} disabled={loading || combining}>
                    {loading ? 'Ανανέωση...' : 'Ανανέωση'}
                </button>
            </div>

                 <p>
                          Το ημερολόγιο είναι κοινό για όλη την ομάδα. Προσθέστε εδώ όσα βρίσκετε από τη λίστα «Στοιχεία».
                          Νέα στάδια ανοίγουν μόλις βρεθούν όλα τα στοιχεία που χρειάζονται.
                   </p>

            {showInitialLoading && <p>Φόρτωση ημερολογίου...</p>}
            {error && <p role="alert">{error}</p>}
            {!showInitialLoading && entries.length === 0 && <p>Το ημερολόγιο είναι κενό.</p>}

            {entries.length > 0 && (
                <ol>
                    {entries.map(entry => {
                        const title = evidenceTitles[entry.evidenceId] || entry.evidenceId
                        const memberName = usernames[entry.addedByUserId] || 'άγνωστο μέλος'
                        const timeLabel = formatTimestamp(entry.createdAt)
                        return (
                            <li key={entry.id ?? entry.evidenceId}>
                                <strong>{title}</strong>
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
                </ol>
            )}

            {onCombine && (
                <form onSubmit={handleCombineSubmit} style={{ marginTop: 12 }}>
                    <h3>Σύνδεση στοιχείων</h3>
                    <label htmlFor="journal-combine-first">Πρώτο στοιχείο</label>{' '}
                    <select
                        id="journal-combine-first"
                        value={firstId}
                        onChange={handleFirstChange}
                        disabled={combining || entries.length < 2}
                    >
                        <option value="">-- Επιλογή --</option>
                        {entries.map(entry => (
                            <option key={`first-${entry.id ?? entry.evidenceId}`} value={entry.evidenceId}>
                                {evidenceTitles[entry.evidenceId] || entry.evidenceId}
                            </option>
                        ))}
                    </select>

                    <label htmlFor="journal-combine-second" style={{ marginLeft: 8 }}>
                        Δεύτερο στοιχείο
                    </label>{' '}
                    <select
                        id="journal-combine-second"
                        value={secondId}
                        onChange={handleSecondChange}
                        disabled={combining || entries.length < 2}
                    >
                        <option value="">-- Επιλογή --</option>
                        {entries.map(entry => (
                            <option
                                key={`second-${entry.id ?? entry.evidenceId}`}
                                value={entry.evidenceId}
                                disabled={entry.evidenceId === firstId}
                            >
                                {evidenceTitles[entry.evidenceId] || entry.evidenceId}
                            </option>
                        ))}
                    </select>

                    <button type="submit" disabled={combining || entries.length < 2} style={{ marginLeft: 8 }}>
                        {combining ? 'Σύνδεση...' : 'Σύνδεση'}
                    </button>

                    {combineError && <p role="alert">{combineError}</p>}
                    {combineStatus && <p role="status">{combineStatus}</p>}
                </form>
            )}
        </section>
    )
}