# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

The PrimeFaces core showcase (Jakarta Faces) ported to run on Quarkus with Apache MyFaces, PrimeFaces,
PrimeFaces Extensions and OmniFaces (all via Quarkiverse extensions), deployed as a GraalVM native image on Koyeb.
It mirrors the PF showcase page for page; the Quarkus-specific changes are layered on top and must survive each
PF upgrade. Use the `pf-showcase-sync` skill (`.claude/skills/pf-showcase-sync/SKILL.md`) for any PF upgrade or
page port: it lists which files are ours, the config that deliberately differs from PF, and the native-image rules.

## Commands

```bash
./mvnw quarkus:dev                 # dev mode on http://localhost:8000 (port 8000 because of Koyeb)
./mvnw compile                     # also runs the Sass build (see gotchas)
./mvnw -B clean verify -Dno-format # what CI runs on JVM
./mvnw -B verify -Dnative -Dnative.surefire.skip   # CI native build (needs GraalVM/Mandrel)
./mvnw -Pfast | -Puber | -Paot     # fast-jar / uber-jar / JDK 25 AOT cache packaging
./mvnw -Pnative-docker             # native Docker image; -Ddocker for a JVM image
bash .claude/skills/pf-showcase-sync/scripts/check-native.sh   # static check for native EL problems
```

There are no tests (`src/test` doesn't exist). Verification is loading pages in dev mode and, for anything EL or
reflection related, the native build.

Hitting pages with curl: `BotFilter` returns 403 to curl's default user agent, so pass a browser one
(`-A "Mozilla/5.0 ... Chrome/140.0"`); pages first 302 to add `?jfwid=...` (PF client window), so use `-L` with a
cookie jar (`-c jar -b jar`).

## Layout

- `src/main/java/org/primefaces/showcase/`: `view/**` are the backing beans per demo category, `domain`/`service`
  their data, `menu/AppMenu` builds the sidebar (every demo URL is listed there), `util/` holds the Quarkus-specific
  infrastructure (filters, cache provider, `ReflectionConfig`, `taglib/` for the tag documentation pages).
- `src/main/resources/META-INF/resources/`: the Facelets pages, one folder per category matching `view/`.
  PF's `WEB-INF/*.xhtml` templates live in `template/` here (template refs use `/template/...`, not `/WEB-INF/...`).
- `src/main/resources/META-INF/web.xml` / `faces-config.xml`: hand-merged with PF's, never overwritten. `web.xml`
  documents why some settings differ from PF.
- The Java sources are copied into the jar at `META-INF/resources/java/` (maven-resources-plugin) so the demo
  "source code" tabs can show them; `FileContentMarkerUtil` reads them from there.
- JS/CSS libraries come from mvnpm (`org.mvnpm:*` in the pom) and are served below `/_static/`.

## Native image (the main source of bugs)

EL resolves properties and methods by reflection, and in the native image only registered classes work; failures
show up at runtime on the page, never at build time, and the JVM hides them. In short (details in the skill):
every class EL touches needs `@RegisterForReflection` (beans/domain use `serialization = true` and must be
`Serializable`), nested classes need their own annotation, no inherited JDK methods in EL (`enum.name()`,
`toString()`, `list.size()` → use a getter / `#{enum}` / `fn:length`), and PF/MyFaces classes EL reads go into
`util/ReflectionConfig`. Pushing to `main` builds native and redeploys Koyeb (`.github/workflows/docker-koyeb.yml`),
which is where native errors surface.

## Gotchas

- The Sass build (dart-sass-maven-plugin) rewrites
  `META-INF/resources/resources/showcase/css/layout/layout.css` with different line endings on every compile;
  `git checkout --` it rather than committing it.
- Don't use `ServletContext.getRealPath()`: it returns nothing when running from a jar. Load bundled files through
  the classloader.
- No extensionless URLs: `AUTOMATIC_EXTENSIONLESS_MAPPING` only half works on Quarkus, so pages use `.xhtml` URLs.
  Old `/ui/*` links are redirected by `LegacyUiRedirectFilter`.
- `quarkus.http.same-site-cookie.*` does not reach `JSESSIONID` (Undertow writes it as a raw header, and Quarkus's
  Undertow fork ignores the SameSite session cookie attribute); `util/SessionCookieHardeningListener` adds a
  handler to the Undertow handler chain instead that sets `Secure` and `SameSite=Strict` per request, only when the
  request is HTTPS (scheme or `X-Forwarded-Proto`, which Koyeb sends). Over plain HTTP the cookie only has `HttpOnly`
  from `web.xml`; a `Secure` cookie there gets dropped by the browser and every postback hits `ViewExpiredException`.
