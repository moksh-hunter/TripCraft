# TripCraft design system

These specifications guide future Thymeleaf fragments and a small custom stylesheet. The first implementation is the public home page. Expose semantic CSS custom properties on the root and override their values for dark surfaces. Bootstrap 5 supplies layout utilities. TripCraft owns typography, controls and component states.

## Palette and contrast

Midnight navy #0F172A anchors type and the dark canvas. Cloud white #F8FAFC is the light canvas. Ocean teal #0D9488 marks route lines and illustrative details. White on ocean teal is 3.74:1, below the 4.5:1 regular-text threshold. Deepen the primary button fill to #0F766E. Use sky #38BDF8 and sunset #F59E0B as secondary accent fills with navy labels (8.33:1 and 8.31:1). Preserve semantic meaning with a label, icon or pattern.

| CSS token | Light | Dark | Use |
| --- | --- | --- | --- |
| `--canvas` / `--surface` | #F8FAFC / #FFFFFF | #0F172A / #1E293B | Page and raised panels |
| `--text` / `--muted` | #0F172A / #475569 | #F8FAFC / #CBD5E1 | Titles, values, metadata and helper text |
| `--action` / `--on-action` | #0F766E / #FFFFFF | #5EEAD4 / #0F172A | Primary action and label. Underline inline links in action color. |
| `--focus` / `--control-border` | #075985 / #64748B | #7DD3FC / #94A3B8 | Focus ring and identifiable input boundary |
| `--info` / `--success` | #075985 / #166534 | #7DD3FC / #86EFAC | Information and saved states |
| `--warning` / `--danger` | #92400E / #B42318 | #FCD34D / #FCA5A5 | Forecast overrun and error or destructive action |

Opaque foreground/background examples below use WCAG relative luminance in sRGB. The first two columns give colors in the order used for calculation. Measure every rendered state against its actual adjacent background, including chart marks and the focus ring.

| Foreground | Background | Ratio | Example |
| --- | --- | ---: | --- |
| #0F172A | #F8FAFC | 17.06:1 | Light body |
| #475569 | #F8FAFC | 7.24:1 | Light metadata |
| #FFFFFF | #0F766E | 5.47:1 | Light primary button |
| #075985 | #F8FAFC | 7.23:1 | Light focus ring |
| #64748B | #F8FAFC | 4.55:1 | Light control border |
| #F8FAFC | #1E293B | 13.98:1 | Dark panel body |
| #CBD5E1 | #1E293B | 9.85:1 | Dark metadata |
| #0F172A | #5EEAD4 | 12.07:1 | Dark primary button |
| #7DD3FC | #1E293B | 8.77:1 | Dark focus ring |
| #94A3B8 | #1E293B | 5.71:1 | Dark control border |

The shared header offers System, Light and Dark. CSS `color-scheme` follows the system preference by default. Paired `light-dark()` tokens give the same components distinct canvas, navigation, elevated menu and budget surfaces. Explicit choices persist through local storage when available. Both themes retain color-independent percentage labels. Review the rendered foregrounds, focus indicators and meter tracks when changing a token. [WCAG contrast criteria](https://www.w3.org/TR/WCAG22/#contrast-minimum)

## Type, spacing and layout

- Use Plus Jakarta Sans for destination names and headings, Inter for reading and controls, and system sans-serif fallbacks. Limit initial font files to necessary weights or subsets. Use `font-display: swap`. Set mobile hero type to 2.5rem, desktop up to 4rem, page title 2–3rem, section title 1.5rem, control and body text 1rem, metadata 0.875rem. Use 1.15 heading and 1.5 body line heights. Use tabular numerals for money. Limit reading columns to about 65 characters.
- Space on a 4, 8, 12, 16, 24, 32, 48, 64 px scale expressed in rem. Apply 8 px within a field, 16 px between fields and 32–64 px between sections. Use a 1200 px maximum container. Base grid is four columns with 16 px gutters, eight from 768 px with 24 px gutters, and twelve from 992 px with 24–32 px gutters. At 1200 px and above keep generous outer margins. Let text reflow between breakpoints.
- Use 8 px radius for controls, 12 px for cards and 16 px for feature photography. Use pills for short statuses only. Default cards use a border. A dialog or overlapping menu may use a soft shadow (0 8px 24px, navy at 14% opacity). Dark surfaces add a visible edge.

## Components and interaction states

| Component | Implementation contract |
| --- | --- |
| Buttons and links | One visually dominant action per task. Use a solid primary, bordered secondary and text link for navigation. In light mode use #115E59 on primary hover with white text. In dark mode use cloud text color as hover fill with navy text. Add an active press and visible focus. Explain unavailable actions where the reason matters. |
| Inputs | Label above the field, then control, hint and associated error. Provide units and input type. Keep typed values on validation failure except secrets. A required control uses text or a legend. |
| Cards and timeline | Trip cover, destination, date span and one trip link. Keep secondary controls outside the title link. Timeline rows align time, activity and place, with a distinct day heading. Patterns and text identify estimated or actual amounts. |
| Navigation | Use a wordmark home link, skip link, named navigation landmarks, current-page indication and a labeled mobile menu with expanded state. Trip section links preserve the same order across screen sizes. |
| Tables | Caption or name, scoped headers, right-aligned tabular values and currency labels. Allow wrapping or show equivalent labeled rows on narrow widths. Keep sorting and pagination reachable by keyboard. |
| Dialogs | A named modal, explicit Cancel, sensible initial focus, contained tab sequence, Escape to dismiss, and focus returned to the opener. Supply full-page confirmation for a no-JS workflow. |
| Toasts | Announce routine saves politely in a status region. Keep a durable page confirmation or changed value. Keep errors inline until corrected and support dismissal without a timer for actionable messages. |
| Skeletons | Reserve the final region's dimensions. Hide placeholders from assistive technology, announce loading once and clear busy state after success or failure. Keep reduced-motion placeholders still. |
| Budget charts | Use Chart.js with category labels, texture or direct annotation, a chart title and an adjacent data table. Distinguish plan, spending and remaining values with words and consistent series order. Show how a zero budget affects the percentage. |
| Map | Leaflet with named zoom controls, attributed tiles, readable pin labels and a place list in DOM order. Let keyboard users skip the map, select a place from the list and continue when tiles fail. Check map overlays independently of the page theme. |
| Icons, focus and motion | Use a small set of Lucide icons at 16, 20 or 24 px. Hide decorative icons from assistive technology and name icon-only buttons. Use a 2 px solid focus-visible outline with 2 px offset against the adjacent surface. Give primary controls a 44 px hit area. Use 120–180 ms color or opacity transitions. Respect reduced motion by removing movement, shimmer and smooth scrolling. |

## Trip workspace patterns

Keep teal `#0F766E`, navy `#0F172A`, sky `#38BDF8`, amber `#F59E0B` and cloud `#F8FAFC` anchored to their semantic roles. Use Plus Jakarta Sans for headings and Inter for interface copy and amounts. New components consume the existing light, dark and system tokens.

Use a compact sidebar, grouped itinerary rows, one budget summary and contextual action panels. In map/list layouts show a visible selection on both surfaces. Pair readiness and budget color with a text label. Keep warnings actionable and offer a quiet loading state that avoids layout jumps. Use a compact before/after comparison for simulations and suggestions. Preserve keyboard order, clear focus and reduced-motion behavior at each responsive composition.

The sample workspace uses a compact destination cover and a section index with regular anchor links. Keep the section index in document flow so it cannot obscure keyboard focus. The budget rail sits alongside the itinerary at wider widths and leads the content at smaller widths. Each timeline row groups a local time, route dot, activity, location and cost. A native meter suits the two utilization values in this workspace, with a visible percentage and an accessible label. Use shared number formatting and preserve negative balances and the original percentage values in the text.

## Geographic workspace

Map Explorer and Travel DNA use the existing workspace typography, themes, forms and panels. Grid columns become a single flow on narrow screens. Preserve map/lists in document order and make the selected marker discoverable through the text alternative. Forecast icons supplement condition text.

## Decision-support components

Use text-labeled evidence meters, tabular financial values, explicit confirmation buttons and activity timelines. Place descriptive status labels next to warning and conflict evidence. The existing workspace tokens and light, dark and system themes apply throughout.

## Collaboration components

Member and notification lists use the shared panels and accessible form controls. Pair balance color or emphasis with the words Owes, Receives or Settled. Show former member status and reimbursement reversals in text. The same layout adapts to the existing system, light and dark themes.

## Advanced workspace screens

Analytics uses the workspace header, numeric summary panels, accessible spending tables, and a labeled utilization meter. The offline companion marks cached data and expense drafts visibly. The assistant presents one question and answer with mode and evidence links. All three use semantic form controls, shared focus treatment, and existing theme tokens.
