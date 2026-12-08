import { PuzzleType } from '../PuzzleType.js';
import { PuzzleResult } from '../PuzzleResult.js';

/** Κανονικοποίηση: κενά, πεζά/κεφαλαία, τόνοι (ελληνικά), τελικό ς. */
export function normalize(text, { caseSensitive = false, ignoreDiacritics = true } = {}) {
  let s = String(text).trim().replace(/\s+/g, ' ');
  if (!caseSensitive) s = s.toLowerCase().replace(/ς/g, 'σ');
  if (ignoreDiacritics) s = s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').normalize('NFC');
  return s;
}

/**
 * Απλός γρίφος κειμένου.
 * puzzleConfig: { answers: string[] | answer: string, caseSensitive?, ignoreDiacritics? }
 */
export class TextAnswerPuzzle extends PuzzleType {
  evaluate(puzzleConfig, answer) {
    if (answer === undefined || answer === null || String(answer).trim() === '') {
      return PuzzleResult.PENDING;
    }
    const accepted = puzzleConfig?.answers ?? [puzzleConfig?.answer];
    const options = {
      caseSensitive: puzzleConfig?.caseSensitive,
      ignoreDiacritics: puzzleConfig?.ignoreDiacritics,
    };
    const given = normalize(answer, options);
    const isMatch = accepted
      .filter((a) => a !== undefined && a !== null)
      .some((a) => normalize(a, options) === given);
    return isMatch ? PuzzleResult.SOLVED : PuzzleResult.WRONG;
  }
}
