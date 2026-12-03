
import React, { useState } from "react";

import JournalAddForm from "./components/JournalAddForm";
import SharedJournal from "./components/SharedJournal";

function App() {
  const sessionId = 1;

  // Ενδεικτικά δεδομένα.
  // Στην κανονική εφαρμογή θα έρχονται από το backend.
  const [evidenceList] = useState([
    {
      id: 1,
      name: "Το κλειδί",
      unlocked: true
    },
    {
      id: 2,
      name: "Το κρυφό γράμμα",
      unlocked: false
    }
  ]);

  const [refresh, setRefresh] = useState(0);

  return (
    <div>
      <JournalAddForm
        sessionId={sessionId}
        evidenceList={evidenceList}
        onEntryAdded={() => setRefresh((prev) => prev + 1)}
      />

      <SharedJournal
        key={refresh}
        sessionId={sessionId}
      />
    </div>
  );
}

export default App;
