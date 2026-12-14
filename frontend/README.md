# EscapeHub frontend

React + Vite (React Router, Vitest). Οι περισσότερες σελίδες είναι `.jsx`, η `MyTeamsPage` είναι `.tsx`.

## Εκτέλεση
Δες τον «Οδηγό εκτέλεσης» της ομάδας. Σύντομα, από τον φάκελο `frontend`:

```
npm install
$env:API_TARGET="http://localhost:8080"; npm run dev   # Windows PowerShell, με πραγματικό backend
npm test
npm run build
```

Χωρίς `API_TARGET` το frontend μιλά με τον mock server (`npm run mock`, θύρα 4010).

## Δομή
- `src/api/`: κλήσεις προς το backend (`client.js` είναι ο κοινός wrapper· ένα αρχείο ανά ομάδα endpoints, π.χ. `teamsApi.js`)
- `src/pages/`: οι σελίδες
- `src/components/`: κοινά κομμάτια (`NavBar`, `Footer`, `Layout`)
- `src/panels/registry.jsx`: μητρώο οθονών

## Πώς προσθέτεις νέα οθόνη (panel)
1. Φτιάξε τη σελίδα στο `src/pages/`, π.χ. `CalendarPage.jsx`.
2. Αν χρειάζεται δεδομένα, φτιάξε αρχείο στο `src/api/` που χρησιμοποιεί τον `api` από το `client.js` (δες το `teamsApi.js`). **Μην χρησιμοποιείς απευθείας το `fetch`**: ο wrapper στέλνει το session cookie (`JSESSIONID`, ADR 001) και μετατρέπει τα σφάλματα σε φιλικά ελληνικά μηνύματα (`err.message`).
3. Πρόσθεσε μία γραμμή στο `src/panels/registry.jsx`:

```jsx
{ id: 'calendar', path: '/teams/:id/calendar', title: 'Ημερολόγιο', element: <CalendarPage />, nav: false },
```

Με `nav: true` εμφανίζεται και στο επάνω μενού. Όλες οι οθόνες του μητρώου απαιτούν σύνδεση.
4. Φτιάξε test δίπλα στη σελίδα (`*.test.jsx`) και τρέξε `npm test` και `npm run build`.

## Σφάλματα
Τα μηνύματα ορίζονται στο `src/api/errors.js` (κωδικός σφάλματος → ελληνικό μήνυμα). Αν προσθέσεις νέο κωδικό στο backend, πρόσθεσε εκεί και το μήνυμά του.

## Footer
Το footer δείχνει την έκδοση (από το `package.json`) και το commit hash (από το git). Μπορούν να οριστούν και με τις μεταβλητές `APP_VERSION` και `COMMIT_HASH` κατά το build.