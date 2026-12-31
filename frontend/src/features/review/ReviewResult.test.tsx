import { cleanup, render, screen, within } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'

import { ReviewResult } from '@/features/review/ReviewResult'
import type { Review } from '@/features/review/review'

afterEach(cleanup)

const review = (score: number): Review => ({
  score,
  totalFindings: 3,
  applicableRules: 0,
  findings: [],
  rules: [],
})

test.each([
  [0, 'only the track', 1],
  [100, 'a full circle', 2],
])('shows a score of %i as text once and as %s', (score, _shape, circles) => {
  render(<ReviewResult review={review(score)} />)

  expect(screen.getAllByText(`${score} / 100`)).toHaveLength(1)
  expect(screen.getByText(`${score} / 100`).closest('[aria-hidden]')).toBeNull()

  // The digits in the ring would otherwise be read a second time.
  const ring = screen.getByText(String(score)).closest('[aria-hidden="true"]')!
  const lines = ring.querySelectorAll('circle')
  expect(lines).toHaveLength(circles)
  lines.forEach((line) => expect(line.getAttribute('stroke-dasharray')).toBeNull())
})

test('leaves a gap in the ring for a score just below 100', () => {
  render(<ReviewResult review={review(95)} />)

  const arc = screen.getByText('95').closest('[aria-hidden="true"]')!.querySelectorAll('circle')[1]!
  // The rounded ends add to the length, so the arc itself must be a little shorter than the score.
  const length = Number.parseFloat(arc.getAttribute('stroke-dasharray')!)
  expect(arc.getAttribute('pathLength')).toBe('100')
  expect(length).toBeGreaterThan(90)
  expect(length).toBeLessThan(95)
})

test('names the result also when its heading is hidden', () => {
  render(<ReviewResult review={review(100)} hideHeading />)

  const result = within(screen.getByRole('region', { name: 'Review result' }))
  expect(result.getByRole('heading', { name: 'Review result' }).className).toBe('sr-only')
})
