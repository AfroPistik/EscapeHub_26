import { assertPuzzleType, evaluateSafely } from './PuzzleType.js';

/**
 * Registry τύπων γρίφων. Νέος τύπος = ένα register(), χωρίς αλλαγές στον υπάρχοντα κώδικα.
 */
export class PuzzleRegistry {
  #types = new Map();

  register(name, type) {
    if (typeof name !== 'string' || name.trim() === '') {
      throw new TypeError('Puzzle type name must be a non-empty string');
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

  /** Βρίσκει τον τύπο με βάση το όνομα και αξιολογεί την απάντηση. */
  evaluate(name, puzzleConfig, answer, context = {}) {
    return evaluateSafely(this.get(name), puzzleConfig, answer, context);
  }
}
