const express = require('express');
const router = express.Router();

// Υποθετικά services / repositories (προσάρμοσέ τα στη δομή του project σου)
const CurrentUserService = require('../services/CurrentUserService');
const SessionRepository = require('../repositories/SessionRepository');
const JournalRepository = require('../repositories/JournalRepository');

/**
 * GET /api/sessions/:id/journal
 * Επιστρέφει όλες τις καταχωρήσεις ημερολογίου ταξινομημένες (π.χ. χρονολογικά)
 */
router.get('/api/sessions/:id/journal', async (req, res) => {
  try {
    const sessionId = req.params.id;
    
    // T2: Λήψη τρέχοντος χρήστη μέσω CurrentUserService
    const currentUser = await CurrentUserService.getCurrentUser(req);
    if (!currentUser) {
      return res.status(401).json({ message: 'Μη εξουσιοδοτημένη πρόσβαση.' });
    }

    // Έλεγχος αν το session/ομάδα υπάρχει
    const session = await SessionRepository.findById(sessionId);
    if (!session) {
      return res.status(404).json({ message: 'Η συνεδρία δεν βρέθηκε.' });
    }

    // T2: Έλεγχος αν ο χρήστης είναι μέλος της ομάδας
    const isTeamMember = await SessionRepository.isUserMember(sessionId, currentUser.id);
    if (!isTeamMember) {
      return res.status(403).json({ 
        message: 'Απαγορεύεται η πρόσβαση. Δεν είστε μέλος αυτής της ομάδας.' 
      });
    }

    // T1: Ανάκτηση καταχωρήσεων ταξινομημένων (π.χ. από τη νεότερη στην παλαιότερη ή αντίστροφα)
    const entries = await JournalRepository.findBySessionIdSorted(sessionId, {
      sortBy: 'createdAt',
      order: 'DESC' // Άλλαξέ το σε 'ASC' αν θέλεις χρονολογική σειρά από την αρχή
    });

    return res.status(200).json(entries);

  } catch (error) {
    console.error('Error fetching journal entries:', error);
    return res.status(500).json({ message: 'Εσωτερικό σφάλμα διακομιστή.' });
  }
});

module.exports = router;
