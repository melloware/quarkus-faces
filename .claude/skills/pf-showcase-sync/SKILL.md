---
name: pf-showcase-sync
description: Sync quarkus-faces with the PrimeFaces core showcase (primefaces/primefaces-showcase) when PrimeFaces releases a new version, and keep the Quarkus-specific changes that must survive it, especially the native-image (GraalVM) fixes for EL reflection. Use this whenever someone asks to upgrade PrimeFaces, port or copy pages from the PF showcase, pull in new PF demos, bump to a new PF milestone/RC, or fix native-mode errors like "does not have the property", "Method not found", or "Cannot reflectively invoke" that show up after such a sync.
---

# Syncing with the PrimeFaces core showcase

quarkus-faces mirrors the PrimeFaces core showcase page for page, then layers a set of Quarkus
changes on top. A sync is: copy PF's files over, put the Quarkus changes back, then prove it still
works in **native** mode. Most of the breakage happens there: the JVM is forgiving about
reflection, the native image is not, and PF's showcase is only ever tested on the JVM.

## 1. Copy from PF

The PF showcase lives in the primefaces repo under `primefaces-showcase/` (locally usually
`C:\dev\primetek\primefaces\primefaces-showcase`; ask for the path if it isn't there).
Check out the tag or commit that matches the PF version in `pom.xml`.

| PF showcase | quarkus-faces |
|---|---|
| `src/main/java/org/primefaces/showcase/**` | same path |
| `src/main/webapp/*` (pages, `resources/`) | `src/main/resources/META-INF/resources/*` |
| `src/main/webapp/WEB-INF/*.xhtml` (template, menu, topbar, ...) | `META-INF/resources/template/` |
| `src/main/resources/**` | `src/main/resources/**` (but keep our `application.properties`) |
| `WEB-INF/web.xml`, `faces-config.xml`, `beans.xml` | merge by hand into `META-INF/web.xml` etc.; don't overwrite |

URLs keep PF's paths (no `/ui/` prefix; `LegacyUiRedirectFilter` sends old `/ui/*` links on). Every
template reference that says `/WEB-INF/...` becomes `/template/...`.

Before copying, record what we have so you can see what PF's copy drops:

```bash
git grep -n "RegisterForReflection" -- src/main/java > /tmp/reflection-before.txt
```

Use `git diff` after copying to review every Quarkus file PF overwrote. Restore the ones in the next
section instead of accepting PF's version.

## 2. Put the Quarkus changes back

### Files where our version wins
Keep ours when PF's copy replaces them; port over any genuinely new PF logic by hand:
- `util/ShowcaseUtil`, `util/FileContentMarkerUtil` (Java sources are served from `/java/` in the jar)
- `util/BotFilter` (`@WebFilter`), `util/CaffeineCacheProvider`, `util/LegacyUiRedirectFilter`
- `util/ShowcaseCacheProvider` needs `@Unremovable` (it's looked up through `CDI.current()`)
- `util/ReflectionConfig` (PF classes that EL reads; see below)
- `util/taglib/*` (TagInfo copies PF's CDK keys into `KeyDocs`; see below)
- `index.xhtml` (the Quarkus landing page; both "Explore Components" buttons go to `/ajax/basic`),
  `view/app/LandingData`, `view/app/TechnicalInfo` (reads startup time from Quarkus `Timing`)
- `_quarkus.scss` and the Quarkus-only menu entries: the Extensions category (ClockPicker, ECharts,
  MonacoEditor, OmniFaces WebSocket) and the PrimeFlex submenu

### Configuration that differs from PF on purpose
- **No `AUTOMATIC_EXTENSIONLESS_MAPPING`**: on Quarkus MyFaces stops part way through the view walk,
  so only some views get mapped. Pages use `.xhtml` URLs. The reason is written in `web.xml`.
- **No OmniFaces `CharacterEncodingFilter`**: `web.xml` uses `<request-character-encoding>UTF-8</request-character-encoding>`
  instead (the filter is being deprecated, omnifaces/omnifaces#1044). Don't bring the filter back from PF's `web.xml`.
- **Theme**: `primefaces.THEME=lara`, with `html:root { --p-primary-base: var(--p-blue-500) }` in
  `_quarkus.scss` for the Quarkus blue.
- **PF's `HeadRenderer` is replaced** (since 17.0.0-M3), like in the PrimeFaces Extensions showcase, so OmniFaces
  combines the theme and the locale too. `faces-config.xml` sets MyFaces' `HtmlHeadRenderer` and registers PFE's
  `PrimeFacesResourceProcessor` (theme.css) and `PrimeFacesScriptProcessor` (settings, init scripts, locale); all
  three belong together. Consequences:
  - The `first`/`middle`/`last` facets of `h:head` are not rendered: put their content directly into `h:head`.
  - `template/head.xhtml` loads `primefaces:theme.js` itself, or the theme configurator breaks.
  - `core.js` is loaded before the locale, it would overwrite it.
  - Compare PF's `HeadRenderer` with PFE's `PrimeFacesScriptProcessor` on every upgrade: a new setting in PF only
    reaches the page once PFE has it.
- **PrimeIcons come from mvnpm** (`org.mvnpm:primeicons`), PF doesn't ship them since 17.0.0-M3. PF's
  `@import url(".../webjars/primeicons/...")` becomes `/_static/primeicons/...`, and starts with
  `@layer primefaces.tokens, primefaces.vendor;` because it now comes before the CSS of PF. It is in
  `template/head.xhtml` and in the standalone dialogs that show icons (`df/level1`, `df/level2`, `df/selectProduct`).
- **marked and DOMPurify come from mvnpm** (`org.mvnpm:marked`, `org.mvnpm:dompurify` in the pom),
  not PF's bundled `marked.min.js`/`purify.min.js`. Load them with
  `h:outputScript library="_static" target="head"` and the version in the name. Without `target`
  they render in place and OmniFaces won't combine them. Keep the versions in the name matching the pom.
  The shared head resources of `template.xhtml` and `template-landing.xhtml` live in `template/head.xhtml`
  (included by both), so a version bump is one edit there; when PF's template head changes, port it there.
- **resources-optimizer** excludes `shiki-highlight.js` (Closure can't parse it).
- **`getRealPath()` returns nothing from a jar**: load bundled files through the classloader
  (see `CustomizedDocumentsView`). Some upload demos still use it; don't add new uses.

### Native-image rules for EL
EL resolves `#{bean.prop}` and `#{obj.method()}` by reflection. In a native image only registered
classes and methods are reflectable, and the failure appears at runtime on the page, not at build
time. PF's pages and beans don't follow these rules, so every sync brings violations back:

1. **Every class EL touches has `@RegisterForReflection`**. Domain/view/convert/service/menu classes
   use `@RegisterForReflection(serialization = true)` because view-scoped state gets serialized.
   PF's copy doesn't have them; add them back on every new or overwritten class.
2. **Nested classes get their own annotation.** The outer class's annotation has not been enough in
   practice: `ChronolineView.Event` failed natively with only its outer class annotated. PF's copy
   strips these too (ChronolineView.Event, the ColumnModel classes, GroupingTimelineView.Truck,
   LinkedTimelinesView.Task, EditableView.NetworkElement, PrimeIconsView.Icon, ...).
3. **Domain classes registered with `serialization = true` must be `Serializable`.** `Player`,
   `Movie` and `Place` broke EL natively without it.
4. **No inherited JDK methods in EL.** `Enum.name()`, `toString()`, `ordinal()` and
   `Collection.size()` live on JDK classes that aren't registered. PF's pages use them a lot:
   - `#{x.status.name().toLowerCase()}` → `#{x.status.statusName}` (`CustomerStatus` and
     `InventoryStatus` have a lowercase `getStatusName()` for the `status-*` CSS classes)
   - `#{x.status.toString()}` → `#{x.status}` (EL converts enums to text without reflection)
   - `#{list.size()}` → `#{fn:length(list)}` with `xmlns:fn="jakarta.tags.functions"`
   - `#{map.entrySet()}` with `#{entry.key}`/`#{entry.value}` → a getter returning a `List` of a
     registered nested class (see `ScheduleExternalDropView.getExternalEventList()`)
5. **PF/MyFaces classes that EL reads go in `util/ReflectionConfig`** (`targets` for public
   classes, `classNames` for the rest), e.g. `PrimeRequestContext`, the CDK `Tag`/`Function`,
   MyFaces `IterationStatus` (`c:forEach varStatus`).
6. **Don't put PF's generated `*PropertyKeys` enums in EL.** There's one per component, too many to
   register. The tag documentation page goes through `util/taglib/KeyDocs` (same getter names, so
   `tagDocumentation.xhtml` stays identical to PF). If PF adds new key types or columns there,
   extend KeyDocs rather than registering enums.

Strings are fine: `String.startsWith()`/`toLowerCase()` in `template/menu.xhtml` work natively.

## 3. Verify

### Static check
Run this from the repo root; it catches rules 2–4 and leftover PF paths:

```bash
bash .claude/skills/pf-showcase-sync/scripts/check-native.sh
```

It exits 1 and prints file:line findings with the fix for each. Also diff
`git grep -n "RegisterForReflection" -- src/main/java` against the "before" file from step 1:
any annotation that disappeared needs a reason.

### JVM
`./mvnw compile`, then `./mvnw quarkus:dev` and load pages on port 8000. `BotFilter` returns 403 to
curl's default user agent, so send a browser one (`-A "Mozilla/5.0 ... Chrome/140.0"`). Pages
redirect to add `?jfwid=...`, so use `curl -L` with a cookie jar. A useful smoke test is to crawl
every menu URL from `menu/AppMenu` and flag pages that 4xx/5xx or end on `/error`. Then grep the
dev log for `SEVERE`.

The Sass build rewrites `layout.css` with different line endings on every compile. Restore it
instead of committing it:
`git checkout -- src/main/resources/META-INF/resources/resources/showcase/css/layout/layout.css`

### Native
JVM success says little about native. Two GitHub workflows run on push to `main`:
- *Build and Push Koyeb Image* (`Dockerfile.koyeb`, native build, then redeploys Koyeb)
- *Java CI with Maven*

Once deployed, click through the changed pages and read the Koyeb log. How the usual errors map
back to the rules above:

| Log message | Fix |
|---|---|
| `The class 'X' does not have the property 'p'` | X isn't registered (rule 1/2/3), or X is a PF generated type (rule 6) |
| `Method not found: class X.name()` / `.size()` / `.toString()` | rule 4 |
| `Cannot reflectively invoke method '...'` (PF/MyFaces class) | rule 5 |

Fixing one page often reveals the next error on the same page, since a render stops at the first
failure. Expect a few rounds.
