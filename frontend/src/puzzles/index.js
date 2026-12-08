import { PuzzleRegistry } from './registry.js';
import { TextAnswerPuzzle } from './types/textAnswer.js';

export { PuzzleResult } from './PuzzleResult.js';
export { PuzzleType } from './PuzzleType.js';
export { PuzzleRegistry } from './registry.js';

/** Προεπιλεγμένο registry της εφαρμογής. Οι επόμενοι τύποι (E7-S1..S4) προστίθενται εδώ. */
export const puzzleRegistry = new PuzzleRegistry().register('text-answer', new TextAnswerPuzzle());
