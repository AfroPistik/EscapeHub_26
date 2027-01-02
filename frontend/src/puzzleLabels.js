// Ονόματα γρίφων για την οθόνη αντί για εσωτερικούς κωδικούς.
export function buildPuzzleLabels(stages) {
  const labels = {}
  stages.forEach(stage =>
    stage.puzzles.forEach((p, i) => {
      labels[p.puzzleId] = `${stage.title} – Γρίφος ${i + 1}`
    }),
  )
  return labels
}