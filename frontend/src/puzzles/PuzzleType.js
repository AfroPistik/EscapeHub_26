/** Ελέγχει ότι ένα αντικείμενο τηρεί το συμβόλαιο PuzzleType. */
export function assertPuzzleType(candidate) {
  if (
    typeof candidate?.evaluate !== 'function' ||
    candidate.evaluate === PuzzleType.prototype.evaluate
  ) {
    throw new TypeError('Puzzle type must implement evaluate(puzzleConfig, answer, context)');
  }
}
