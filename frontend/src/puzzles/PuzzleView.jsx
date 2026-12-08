import { useState } from 'react';
import { puzzleRegistry, PuzzleResult } from './index.js';

/** Γενικό component: λειτουργεί για οποιονδήποτε εγγεγραμμένο τύπο γρίφου. */
export default function PuzzleView({ type, config, prompt, context, registry = puzzleRegistry }) {
  const [answer, setAnswer] = useState('');
  const [result, setResult] = useState(PuzzleResult.PENDING);

  const submit = async (e) => {
    e.preventDefault();
    setResult(await registry.evaluate(type, config, answer, context));
  };

  return (
    <form onSubmit={submit}>
      <p>{prompt}</p>
      <input value={answer} onChange={(e) => setAnswer(e.target.value)} />
      <button type="submit">Υποβολή</button>
      {result === PuzzleResult.SOLVED && <p role="status">Σωστά!</p>}
      {result === PuzzleResult.WRONG && <p role="alert">Λάθος, δοκίμασε ξανά.</p>}
    </form>
  );
}
