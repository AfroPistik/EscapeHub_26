import { test, expect } from 'vitest'
import { panels } from './registry'

test('κάθε panel έχει id, path, title και element', () => {
    for (const panel of panels) {
        expect(panel.id).toBeTruthy()
        expect(panel.path).toMatch(/^\//)
        expect(panel.title).toBeTruthy()
        expect(panel.element).toBeTruthy()
    }
})

test('τα id και τα path είναι μοναδικά', () => {
    expect(new Set(panels.map(p => p.id)).size).toBe(panels.length)
    expect(new Set(panels.map(p => p.path)).size).toBe(panels.length)
})