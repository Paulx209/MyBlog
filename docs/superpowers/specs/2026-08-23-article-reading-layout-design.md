# Article Reading Layout Redesign

Date: 2026-08-23
Status: Approved in conversation, revised for kraft-paper surface

## Goal

Turn the article detail page into a focused, single-column reading experience. The article and its supporting content live on one centered light-kraft stationery canvas. Site theme changes remain visible only outside that canvas. The table of contents stays available from the upper-right outer gutter without consuming a permanent column.

## Approved Direction

- Remove Rain Mode completely, including its UI, state, backdrop, styles, and tests.
- Replace the two-column article-and-rail layout with one centered reading canvas.
- Place a compact table-of-contents trigger outside the reading canvas at its upper-right edge.
- Keep the trigger visible while the reader scrolls.
- Open the table of contents as an anchored overlay so it never changes article width or causes layout shift.
- Keep the reading canvas on a complete fixed light-kraft palette in every site theme. Theme and custom accent changes affect only the page outside the canvas, the canvas perimeter treatment, and the surrounding table-of-contents controls.

## Page Structure

`PostDetailView` remains responsible for loading and rendering the article, building heading anchors, tracking the active heading, and handling the image lightbox.

The rendered page uses this hierarchy:

1. A themed `post-detail-shell` that owns the outer gutters and table-of-contents controls.
2. A centered light-kraft `article` reading canvas inside that shell.
3. Article header, summary, metadata, Markdown content, series navigation, author block, and comments aligned to one reading width inside the canvas.
4. A table-of-contents control anchored in the outer right gutter as a sibling of the canvas.
5. A popover panel positioned from that control and layered above the themed outer background.

The control is not a second content column. The article layout remains a single column whether the table of contents is open or closed.

## Reading Canvas

- Desktop maximum width is approximately 900px, with responsive horizontal padding.
- The canvas uses a complete fixed light-kraft palette independent of the global public theme. This includes its paper background, dark high-contrast ink colors, links, code, borders, focus rings, comments, navigation, and internal accent details.
- Quotes, tables, dividers, author content, navigation, and comments use warm paper surfaces derived from that fixed reading palette. Code blocks retain a dark fixed background for syntax contrast.
- Site theme and custom accent changes must not alter any element inside the canvas.
- The surrounding shell keeps using the current theme and custom accent variables, making the theme visible in the left and right margins.

## Kraft-Paper Surface

- The base paper is a fixed pale kraft tone close to `#f2e8d0`, chosen for long-form readability rather than a saturated brown packaging color.
- Body copy uses a dark brown-gray ink and headings use a deeper neutral ink. Contrast must remain suitable for sustained reading.
- A very low-contrast fiber texture may be rendered on a pseudo-element. It must remain subordinate to text and must not use ruled lines, folds, stains, torn edges, or pronounced aging effects.
- The paper uses a thin warm border and a soft outer shadow so the reading canvas remains immediately recognizable as the core content region.
- The perimeter shadow or edge tint may derive from the active site theme, but the paper fill and every internal reading color remain fixed.
- The canvas itself must not use the `opacity` property because that would fade text, images, and interactive content. Any subtle translucency needed at the perimeter must be expressed through individual alpha colors or pseudo-elements.
- Images keep their original color and opacity. Tables, callouts, form controls, and comments must remain legible against the paper palette.

## Table Of Contents

- The trigger is icon-first, with an accessible name and tooltip.
- It is placed in the upper-right gutter outside the light-kraft canvas and uses sticky positioning during article scroll.
- The panel is closed by default.
- Clicking the trigger toggles the panel.
- Clicking a heading closes the panel, updates the URL hash, scrolls smoothly to it, and moves focus to the destination heading.
- Pressing Escape closes the panel and restores focus to the table-of-contents trigger.
- Clicking outside closes the panel without moving focus away from the clicked target.
- The panel is non-modal and does not trap focus.
- The currently observed heading remains highlighted.
- If the article has no level-two or level-three headings, neither trigger nor panel is rendered.
- The panel has a constrained height and internal scrolling for long outlines.

## Responsive Behavior

- On wide screens, themed gutters frame the centered light-kraft canvas and hold the sticky table-of-contents control.
- At intermediate widths, the canvas narrows fluidly while retaining a usable right gutter.
- When the right gutter cannot contain the panel, the open panel is positioned against the viewport inline margin below the trigger. Its width is capped at the viewport width minus both inline margins, and its height is capped against the dynamic viewport height. The open panel may temporarily overlap the reading canvas, but the closed trigger must never cover reading content.
- Below the mobile breakpoint (`760px`), a themed sticky toolbar strip sits immediately above the light-kraft reading canvas. The table-of-contents trigger is aligned to the right of this strip. The strip consumes vertical space, so the trigger never overlays the title or body, and it remains visually outside the reading canvas selected in the approved direction.
- The mobile panel is positioned below the toolbar trigger, fits within viewport margins, has a bounded height, and remains keyboard and touch accessible.
- Code blocks and wide tables scroll horizontally within their own regions and must not create page-level horizontal overflow. Long links, inline code, and table-cell text wrap or use controlled local overflow.
- Article images use `max-width: 100%` and `height: auto`, preserve their original color and opacity, and remain contained on both portrait and landscape mobile layouts.

## Rain Mode Removal

Remove all references and dead code associated with Rain Mode:

- `ReadingModeSwitch.vue`
- `RainReadingBackdrop.vue`
- `useReadingMode.ts`
- `useReadingMode.test.ts`
- Imports and rendering in `PostDetailView.vue` and `PublicLayout.vue`
- `data-reading-mode` attributes and Rain Mode CSS blocks

Existing public theme behavior stays intact for all non-reading surfaces.

## Error And Empty States

Article loading, missing-article, and request-error states keep their existing behavior. The table-of-contents control is created only after a valid article and generated outline exist. The image lightbox and route-hash restoration continue to work unchanged.

## Accessibility

- The trigger exposes `aria-expanded` and `aria-controls`.
- The popover is labelled as the article table of contents.
- Escape and outside-click dismissal are supported.
- Focus remains visible against both the light-kraft canvas and themed outer background.
- Body and code text meet WCAG AA contrast of at least `4.5:1`; large text meets at least `3:1`; visible focus indicators contrast with adjacent colors by at least `3:1`.
- The fiber-texture pseudo-element uses `pointer-events: none`, never covers interactive content, and must not reduce text or focus-indicator contrast below those thresholds.
- Reduced-motion preference disables smooth scrolling and nonessential transitions.
- Touch targets remain at least 40px on mobile.

## Verification

1. Run frontend type checking and unit tests.
2. Run the production build.
3. Verify an article with headings, an article without headings, and a long outline.
4. Verify light and dark site themes plus a custom accent. The canvas paper fill and internal palette must remain unchanged in all cases.
5. Verify the open and closed table of contents at desktop, tablet, and mobile widths.
6. Add focused component tests for conditional rendering, toggle state, heading selection and close, Escape focus restoration, outside-click dismissal, article reload reset, and reduced-motion scrolling. Remove the Rain Mode tests with its implementation.
7. Verify scroll persistence, active-heading updates, hash navigation, Escape dismissal, outside-click dismissal, and focus behavior.
8. Capture desktop and mobile screenshots and check for overlap, clipping, unexpected second-column space, and horizontal scrolling.
9. Verify an article fixture containing a wide code block, a wide table, an unbroken long string, long links, and both portrait and landscape images. Overflow must stay local and images must remain contained.
10. Measure the kraft palette's body text, code text, large text, and focus-indicator contrast against their actual rendered backgrounds.

## Success Criteria

- The article page visually reads as one centered light-kraft stationery region.
- No Rain Mode control, state, backdrop, or styling remains.
- The table of contents is available in the upper-right gutter and remains visible while scrolling.
- Opening the table of contents does not resize or shift the article.
- Theme and custom accent changes affect only the area outside the reading canvas, its subtle perimeter treatment, and its table-of-contents controls.
- The paper fill, texture, and internal reading palette remain unchanged across site themes, and the article container never uses `opacity`.
- The texture remains low contrast and contains no ruled lines, folds, stains, torn edges, or pronounced aging effects.
- Code, tables, images, and interactive controls remain clear on desktop and mobile with no page-level horizontal overflow.
- Desktop and mobile layouts remain readable and free of unintended overlap. The intentionally opened table-of-contents overlay is the sole permitted overlap; the closed trigger never covers reading content.
