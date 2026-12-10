import { test } from 'node:test';
import assert from 'node:assert/strict';
import { PuzzleType, assertPuzzleType, evaluateSafely } from './PuzzleType.js';

test('η evaluate της βάσης πετάει σφάλμα', () => {
  assert.throws(() => new PuzzleType().evaluate(), /PuzzleType must implement evaluate/);
});

test('η assertPuzzleType απορρίπτει μη έγκυρους υποψήφιους', () => {
  class Incomplete extends PuzzleType {}
  for (const candidate of [null, undefined, {}, new PuzzleType(), new Incomplete()]) {
    assert.throws(() => assertPuzzleType(candidate), TypeError);
  }
});

test('η assertPuzzleType δέχεται έγκυρη υλοποίηση', () => {
  assert.doesNotThrow(() => assertPuzzleType({ evaluate: () => 'SOLVED' }));
});

test('η evaluateSafely επιστρέφει έγκυρο αποτέλεσμα (και async)', async () => {
  const type = { evaluate: async () => 'PENDING' };
  assert.equal(await evaluateSafely(type), 'PENDING');
});

test('η evaluateSafely απορρίπτει μη έγκυρο αποτέλεσμα', async () => {
  const type = { evaluate: () => 'MAYBE' };
  await assert.rejects(evaluateSafely(type), /Invalid puzzle result: MAYBE/);
});
