import { isPuzzleResult } from './PuzzleResult.js';

/**
 * Κοινό "interface" για όλους τους τύπους γρίφων.
 *
 * evaluate(puzzleConfig, answer, context) => 'SOLVED' | 'WRONG' | 'PENDING'
 *   - puzzleConfig: οι ρυθμίσεις του συγκεκριμένου γρίφου (ανά τύπο)
 *   - answer:       η απάντηση του παίκτη
 *   - context:      πρόσθετο περιβάλλον (π.χ. χρήστης, ώρα, υπηρεσίες)
 *   - PENDING: δεν υπάρχει ακόμα απάντηση ή το αποτέλεσμα δεν έχει κριθεί
 *     (π.χ. αναμονή εξωτερικής υπηρεσίας). Η evaluate μπορεί να είναι και async.
 */
export class PuzzleType {
  // eslint-disable-next-line no-unused-vars
  evaluate(puzzleConfig, answer, context) {
    throw new Error(`${this.constructor.name} must implement evaluate()`);
  }
}

/** Ελέγχει ότι ένα αντικείμενο τηρεί το συμβόλαιο PuzzleType. */
export function assertPuzzleType(candidate) {
  if (!candidate || typeof candidate.evaluate !== 'function') {
    throw new TypeError('Puzzle type must implement evaluate(puzzleConfig, answer, context)');
  }
}

/** Εκτελεί την evaluate και επιβεβαιώνει ότι το αποτέλεσμα είναι έγκυρο. */
export async function evaluateSafely(type, puzzleConfig, answer, context) {
  const result = await type.evaluate(puzzleConfig, answer, context);
  if (!isPuzzleResult(result)) {
    throw new TypeError(`Invalid puzzle result: ${String(result)}`);
  }
  return result;
}
