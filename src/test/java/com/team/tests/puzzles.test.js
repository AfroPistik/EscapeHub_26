import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import { PuzzleRegistry, PuzzleType, PuzzleResult, puzzleRegistry } from '../src/puzzles/index.js';
import { TextAnswerPuzzle } from '../src/puzzles/types/textAnswer.js';

describe('registry', () => {
  test('καταχωρεί και επιστρέφει τύπο με όνομα', () => {
    const r = new PuzzleRegistry();
    const t = new TextAnswerPuzzle();
    r.register('text-answer', t);
    assert.equal(r.has('text-answer'), true);
    assert.equal(r.get('text-answer'), t);
    assert.deepEqual(r.list(), ['text-answer']);
  });

  test('νέος τύπος προστίθεται χωρίς αλλαγές στον υπάρχοντα κώδικα', async () => {
    const r = new PuzzleRegistry();
    r.register('external-lookup', { evaluate: () => PuzzleResult.PENDING });
    assert.equal(await r.evaluate('external-lookup', {}, 'x', {}), PuzzleResult.PENDING);
  });

  test('απορρίπτει διπλό όνομα, άκυρο όνομα και αντικείμενο χωρίς evaluate', () => {
    const r = new PuzzleRegistry().register('a', new TextAnswerPuzzle());
    assert.throws(() => r.register('a', new TextAnswerPuzzle()), /already registered/);
    assert.throws(() => r.register('', new TextAnswerPuzzle()), TypeError);
    assert.throws(() => r.register('b', {}), TypeError);
  });

  test('άγνωστος τύπος δίνει σφάλμα', () => {
    assert.throws(() => new PuzzleRegistry().get('nope'), /Unknown puzzle type/);
  });

  test('απορρίπτει μη έγκυρο αποτέλεσμα από evaluate', async () => {
    const r = new PuzzleRegistry().register('bad', { evaluate: () => 'MAYBE' });
    await assert.rejects(r.evaluate('bad', {}, 'x'), /Invalid puzzle result/);
  });

  test('η βασική κλάση PuzzleType απαιτεί υλοποίηση', () => {
    assert.throws(() => new PuzzleType().evaluate({}, 'x', {}), /must implement/);
  });

  test('το προεπιλεγμένο registry περιέχει το text-answer', () => {
    assert.ok(puzzleRegistry.has('text-answer'));
  });
});

describe('text-answer', () => {
  const config = { answers: ['Οδυσσέας', 'Οδυσσεύς'] };
  const ev = (answer, cfg = config) => puzzleRegistry.evaluate('text-answer', cfg, answer, {});

  test('σωστή απάντηση -> SOLVED', async () => {
    assert.equal(await ev('Οδυσσέας'), PuzzleResult.SOLVED);
  });
  test('λάθος απάντηση -> WRONG', async () => {
    assert.equal(await ev('Αχιλλέας'), PuzzleResult.WRONG);
  });
  test('κενή ή απούσα απάντηση -> PENDING', async () => {
    for (const a of ['', '   ', null, undefined]) assert.equal(await ev(a), PuzzleResult.PENDING);
  });
  test('αγνοεί κεφαλαία, τόνους και κενά', async () => {
    assert.equal(await ev('  ΟΔΥΣΣΕΑΣ '), PuzzleResult.SOLVED);
    assert.equal(await ev('οδυσσεας'), PuzzleResult.SOLVED);
  });
  test('caseSensitive: true', async () => {
    const cfg = { answer: 'Abc', caseSensitive: true };
    assert.equal(await ev('abc', cfg), PuzzleResult.WRONG);
    assert.equal(await ev('Abc', cfg), PuzzleResult.SOLVED);
  });
  test('ignoreDiacritics: false', async () => {
    const cfg = { answer: 'ά', ignoreDiacritics: false };
    assert.equal(await ev('α', cfg), PuzzleResult.WRONG);
    assert.equal(await ev('ά', cfg), PuzzleResult.SOLVED);
  });
});
