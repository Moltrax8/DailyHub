# DailyHub 1.4 interface and motion

The work proceeds from shared motion and component tokens to tasks, notes,
calendar and focus. Verify the real workflows and the signed upgrade before
publishing the APK.

## Motion

| Reference principle | DailyHub behavior |
| --- | --- |
| Exaggeration | The completion mark briefly overshoots, where the result deserves emphasis. |
| Origin awareness | Creation opens from the end-side floating action and closes towards it, including mirrored layouts. |
| Staggering | Only the leading four content rows are offset in 22 ms steps. Their text and actions are available immediately. |
| Squash and stretch | Create and check controls compress vertically and expand slightly horizontally under a press. |
| Rubber banding | Calendar month swipes resist displacement and spring back. A committed swipe selects the adjacent month. |
| Doherty threshold | A press responds immediately and starts with a 75 ms visual response. Loads and saves surface progress while waiting for storage. |
| Anticipation | A press compresses before the click commits. The calendar grid follows a swipe before the month changes. |
| Fitts’s law | Checkboxes and segmented controls reserve 48 dp height. Create sits near the bottom edge and calendar dates use their full column. |
| Slow in, slow out | Screen and list motion share an ease at both ends. |
| Hick’s law | Status is a three-choice control. Category controls appear when categories exist, and empty screens present one relevant next action. |
| Follow-through | Release, calendar return and completion settle with damped springs. |
| Arcs | The check enters on a short curved path. Focus progress stays on the timer arc. |
| Von Restorff effect | The accent is reserved for the main action, selection and meaningful progress. |
| Timing | Press, exit, list and entry have separate shared timings. Model and storage tasks remain independent of those timings. |
| Interruptible motion | Press and completion springs retarget from their current value. The calendar handles canceled drags and navigation transitions can reverse. |
| Secondary action | The check mark settles inside the control while the Undo snackbar follows the completed action. |
| Solid drawing | Content preserves its layout and controls preserve their hit targets and icon proportions. The timer stroke scales with density. |
| Frequency of use | Task and note creation and row interactions use short, low-travel motion. The focus finish has a distinct confirmation. |
| Peak-end rule | A task completion offers Undo. A finished focus session stays on an explicit confirmation with a return action. |

## Interface

| Reference principle | DailyHub behavior |
| --- | --- |
| Delete filler badges | Only meaningful status, pinned notes and calendar task counts receive a marker. |
| Drop redundant labels | Empty lists share the screen’s primary Create action. Decorative icons carry no duplicate accessibility text. |
| Unitalicize random words | Titles, copy and emphasis use the shared roman type roles and weight. |
| Mono only where needed | Timer and counts use tabular figures in the regular typeface. |
| Use a design system | Shared DailyHub components consume theme, spacing and motion roles. |
| Show the actual product | Tasks, note content, calendar appointments and the live timer lead their screens. |
| Enlarge the main feature | Task names, note titles and editor content have larger text. Focus gives the timer the central area. |
| Group with spacing | Headers, grouped rows and card contents use spacing for hierarchy. |
| Make headlines specific | Note fields, search results and focus completion name the current action or result. |
| Emphasize the CTA | Create and Save use filled controls. Reset and secondary actions are visually quieter. |
| Add an accent colour | The DailyHub indigo identifies important actions and selected states in both themes. |
| Keep icons consistent | Material icons and the shared search, check, creation and state components cover common actions. |
| Remove embellishments | Empty-state icons use a single colour without decorative backing. |
| Inner radius = outer − padding | Segments use a 6 dp inner radius within the 10 dp shell and its 4 dp inset. |
| Improve text contrast | Muted tokens are strengthened for both themes. Body and secondary text keep distinct semantic colors. |
| Wrap headlines properly | Top bars, group headings and card titles can use two lines. |
| Align by eye | Check marks and icons are centered in their hit areas. Icons beside wrapped labels use the same row alignment. |
| Use tabular nums | Timers, dates and visible counts can change without uneven number widths. |
| Add loading states | Task, note and focus loads show progress before deciding whether content is empty. |
| Animate useful feedback | Motion conveys pressing, completion, rebuilding context, and the direction of calendar movement. |
