import { assertPuzzleType, evaluateSafely } from './PuzzleType.js';

/**
 * Registry τύπων γρίφων. Νέος τύπος = ένα register(), χωρίς αλλαγές στον υπάρχοντα κώδικα.
 */
export class PuzzleRegistry {
  #types = new Map();

  /**
   * Καταχωρεί έναν νέο τύπο γρίφου.
   * Πετάει σφάλμα αν το όνομα ή ο τύπος δεν είναι έγκυρα, ή αν το όνομα υπάρχει ήδη.
   * @returns {this} για αλυσιδωτές κλήσεις
   */
  register(name, type) {
    if (typeof name !== 'string' || name === '' || name !== name.trim()) {
      throw new TypeError(
        'Puzzle type name must be a non-empty string without leading or trailing whitespace',
      );
    }
    assertPuzzleType(type);
    if (this.#types.has(name)) {
      throw new Error(`Puzzle type "${name}" is already registered`);
    }
    this.#types.set(name, type);
    return this;
  }

  has(name) {
    return this.#types.has(name);
  }

  get(name) {
    const type = this.#types.get(name);
    if (!type) throw new Error(`Unknown puzzle type "${name}"`);
    return type;
  }

  list() {
    return [...this.#types.keys()];
  }

  /**
   * Βρίσκει τον τύπο με βάση το όνομα και αξιολογεί την απάντηση.
   * Το Promise απορρίπτεται (reject) αν ο τύπος είναι άγνωστος.
   * @returns {Promise<import('./PuzzleType.js').PuzzleResult>}
   */
  async evaluate(name, puzzleConfig, answer, context = {}) {
    return evaluateSafely(this.get(name), puzzleConfig, answer, context);
  }
}
