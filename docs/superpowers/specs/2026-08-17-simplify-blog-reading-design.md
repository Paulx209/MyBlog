# Simplify Blog Reading and Taxonomy Design

## Summary

This change removes the tag feature across the product, simplifies article reading controls, and adds one article sourced from the specified Feishu Wiki document.

The reading control is deliberately narrow: a single switch labelled `rain mode`. It activates the existing full-page rainy-night background (deep green ambience, falling rain lines, droplets, and related motion). It does not modify the button background to simulate the effect, and it does not change the site's light/dark theme.

## Product Behavior

### Taxonomy

Categories remain the only article taxonomy. Tags are removed from public navigation, lists, filters, search metadata, article responses, administration, editing, and persistence. Existing tag records and post/tag associations are deleted by a Flyway migration.

### Reading Controls

The article rail no longer contains a “reading cup”, reading percentage, later-reading state, read state, or continue-reading action. It contains:

1. One toggle button.
2. A fixed adjacent label: `rain mode`.
3. The existing article table of contents when the article has eligible headings.

The toggle has two behavioral states:

* Off: no rainy-night background is active.
* On: the existing `RainReadingBackdrop` full-page visual is active.

The site's separate light/dark theme remains unchanged in both states. The toggle persists locally using the existing reading-mode storage convention and exposes its current state accessibly.

### Feishu Article

The source is `https://bcn00vo0svfs.feishu.cn/wiki/HJ55wmjL4i5FezkYkIkcdZbVn1e`. The document is read through a Feishu CLI and normalized to Markdown. Its title, heading hierarchy, paragraphs, lists, code blocks, links, and usable images are preserved. It is published without tags. When no category is declared by the source, the article remains uncategorized.

Images exported by the CLI are copied into a versioned article-specific directory under `frontend/public/images/posts/`. Markdown image references are rewritten to those stable site-relative paths; authenticated or expiring Feishu image URLs are not stored in the published article. The first suitable source image may be used as the cover, otherwise the cover remains empty.

After reading the source title, the implementation generates a slug with the project's existing slug normalization and freezes that value in the migration. If the title cannot produce a slug, the fallback is `feishu-hj55wmjl4i5fezkykikcdzbvn1e`.

The resulting content is stored through a versioned database migration so deployment does not depend on Feishu availability. If no Feishu CLI can be made available in the current environment, this import is reported as a discrete blocker and is not silently replaced by web scraping.

## Architecture and Data Flow

### Backend and Database

1. A Flyway migration drops `post_tags`, then `tags`.
2. The `Post` entity no longer owns a tag collection.
3. Tag entities, repositories, DTOs, mapper methods, controllers, and service paths are removed.
4. Post request/response DTOs no longer carry tag IDs or tag objects.
5. Search and feed generation stop consulting/emitting tags.
6. A later migration inserts the normalized Feishu article as published content.

### Frontend

1. API types and requests are narrowed to match tag-free backend DTOs.
2. Tag routes, screens, navigation, statistics, search hints, explore filters, and editor fields are removed.
3. `ReadingCup` and its consumers are removed.
4. Reading state is reduced to what remains useful; no saved/read affordances appear in public UI.
5. `ReadingModeSwitch` toggles `default` and `rain-night` directly and never calls the theme composable.
6. `PublicLayout` remains responsible for rendering the full-page `RainReadingBackdrop` from reading-mode state.

## Error Handling and Migration Safety

The schema migration drops the join table before the referenced tag table. Application code and schema ship together; there is no compatibility endpoint for old tag clients. Article insertion uses a deterministic slug and an idempotent uniqueness guard suitable for the project's database dialect.

Feishu export failures are detected before generating the article migration. Incomplete or empty CLI output must not create a placeholder article. Image export must also complete before references are rewritten; missing media is reported rather than committed as a broken authenticated link. Imported Markdown is checked for duplicate leading title/cover content using the reader's existing normalization behavior.

## Accessibility and Responsive Behavior

The rain-mode button provides an accessible name and `aria-pressed`. Its visible label remains `rain mode` in both states. Keyboard activation works through the native button. Reduced-motion behavior continues to be owned by the existing background implementation.

Removing controls must not leave empty rail containers or layout gaps. The article rail and table of contents must remain usable at desktop widths and stack without horizontal overflow at 390px.

## Verification

* Backend unit/integration tests verify tag-free post DTOs, removed routes, schema migration, article queries, and existing category behavior.
* Frontend tests verify the rain toggle, local persistence, absence of theme mutation, and tag-free rendering.
* Frontend type-check, unit tests, and production build must pass.
* Backend Maven tests must pass.
* Browser checks cover home, category/explore flow, article details, admin article editing, desktop layouts, and a 390px mobile viewport.
* Rain-mode checks verify the exact full-page rainy-night background appears/disappears while the current light/dark theme value remains unchanged.

## Out of Scope

This work does not redesign categories, add new ambience modes, retain compatibility tag APIs, or make rain mode a theme selector.
