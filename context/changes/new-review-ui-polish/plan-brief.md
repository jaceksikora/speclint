# New Review UI Polish — Plan Brief

> Full plan: `context/changes/new-review-ui-polish/plan.md`
> Research: `context/changes/new-review-ui-polish/research.md`

## What & Why

New review works, but it looks unfinished: the score doesn't stand out, waiting and errors are easy to miss, and some colors have low contrast. This change gives it a restrained, professional look without changing how it behaves.

## Starting Point

The interface uses a grey shadcn theme, with bordered boxes and headings styled separately in each view. The result layout and theme are shared with the opened review, delete dialog and sign-in page.

## Desired End State

The page is light slate with white surfaces and an indigo accent. The score leads the result, and each severity and save state is easy to recognize. The full breakdown table fits a 390 px screen. Text, control borders and focus indicators meet WCAG AA contrast.

## Key Decisions Made

| Decision | Choice | Why | Source |
| --- | --- | --- | --- |
| Research findings | Accept all six | They cover the main visual gaps | User |
| Accent color | Indigo `#4F46E5` for primary actions, current page and focus | Professional and passes AA on every surface used | User |
| Severity and status | Separate semantic colors, always with text | Color is never the only cue | User |
| Mobile table | CSS only, all five columns kept | Keeps information and table semantics | User |
| Shared styles | May change the opened review, delete dialog and sign-in page | Keeps one consistent look; each is checked | User |
| Wording | Say what really removes the result, not "leave the page" | Opening Saved reviews keeps the result | User and research |
| Primary hover | Darker indigo instead of a faded one | The faded color would fail AA at 4.19:1 | Plan |
| Score text | One element, `75 / 100`, with no score colors | Tests rely on it, and the PRD defines no score bands | Plan |
| Screenshots | Faked API and Chrome, run from a temporary folder | No new dependency, backend or AI cost | Plan |

## Scope

**In scope:**

- Theme tokens and shared components, including a new alert, card, spinner and page heading
- New review form, states and result, plus the header and navigation
- Shared styles on the opened review, delete dialog and sign-in page
- One wording correction and before/after screenshots

**Out of scope:**

- Business logic, API, data or interaction changes
- Dark theme, new features and visual regression tests
- New dependencies, CI changes, paid AI calls and deployment

## Architecture / Approach

Tokens in `index.css` hold the colors, shared components in `src/components/ui` hold repeated styles, and views only combine them. Existing tests must pass without edits.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Baseline and shared styles | "Before" screenshots, tokens and shared components | Shared changes affect other screens |
| 2. Result | Score, save box, finding cards, table and wording | Breaking the text and order that tests expect |
| 3. Form, states and page shell | Heading, spinner, error alerts, navigation and sign-in | Losing or repeating a screen reader announcement |
| 4. Visual verification | "After" screenshots, contrast and keyboard checks | Problems found late in shared screens |

**Prerequisites:** Node, Google Chrome and access to npm for the temporary screenshot tool.
**Size:** four phases and about 20 frontend files, mostly small edits.

## Open Risks & Assumptions

- Real AI text may be longer than the synthetic sample. Cards must wrap it.
- Below 390 px or with larger text, the table may still scroll sideways.
- Only Chrome is checked. Other browsers and a full screen reader test are not included.
- The 36 screenshots will be added to the repository when this change is committed.

## Success Criteria (Summary)

- The score, severity, running, error and save states are clear at both widths.
- All checked colors meet WCAG AA, and keyboard focus is always visible.
- Existing tests pass without edits, and nothing behaves differently.
