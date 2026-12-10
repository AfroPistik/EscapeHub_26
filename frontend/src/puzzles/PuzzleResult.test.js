import { isPuzzleResult } from './PuzzleResult.js';

test('isPuzzleResult', () => {
  expect(isPuzzleResult('SOLVED')).toBe(true);
  expect(isPuzzleResult('OK')).toBe(false);
});
