/** Τα τρία πιθανά αποτελέσματα της αξιολόγησης ενός γρίφου. */
export const PuzzleResult = Object.freeze({
  SOLVED: 'SOLVED',
  WRONG: 'WRONG',
  PENDING: 'PENDING',
});

export const isPuzzleResult = (value) => Object.values(PuzzleResult).includes(value);
