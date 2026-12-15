#!/usr/bin/env bash
# Static checks for things that work on the JVM but break EL in the native image.
# Run from the repo root after copying files from the PrimeFaces showcase:
#   bash .claude/skills/pf-showcase-sync/scripts/check-native.sh
# Exit code 1 when something needs fixing. Each finding says what to do.

set -u
JAVA=src/main/java/org/primefaces/showcase
WEB=src/main/resources/META-INF/resources
fail=0

section() { printf '\n== %s\n' "$1"; }

section "Inherited JDK methods called from EL (not reflectable in native)"
# Enum.name()/toString()/ordinal(), Collection.size() and the Map views
# (entrySet/keySet/values, then Map.Entry key/value) live on JDK classes the
# native image doesn't register. Use a getter on our class (statusName), plain
# #{x} for toString, fn:length(x) for size, or a List of a registered class for maps.
hits=$(grep -rnE '#\{[^}]*\.(name|toString|ordinal|size|entrySet|keySet|values)\(\)' "$WEB" --include='*.xhtml' || true)
if [ -n "$hits" ]; then
    echo "$hits"
    echo "-> .name().toLowerCase() => .statusName | .toString() => drop it | .size() => fn:length(x) (xmlns:fn=\"jakarta.tags.functions\") | .entrySet() => getter returning a List of a registered class"
    fail=1
else
    echo "ok"
fi

section "Nested classes without their own @RegisterForReflection"
# The annotation on the outer class has not been enough in practice (ChronolineView.Event
# failed natively with only its outer class annotated), so every nested class EL may read
# gets its own. Private nested classes are skipped (EL never sees them).
found=0
while IFS= read -r f; do
    awk -v file="$f" '
        # track the run of annotations right above a declaration
        /^[ \t]+@/ { if (/@RegisterForReflection/) annotated = 1; next }
        /^[ \t]+(public |protected )?(static )?(final )?class [A-Za-z0-9_]+/ {
            if (!annotated) {
                sub(/^[ \t]+/, "")
                printf "%s:%d: %s\n", file, NR, $0
                missing = 1
            }
        }
        { annotated = 0 }
        END { exit missing ? 1 : 0 }
    ' "$f" || found=1
done < <(grep -rlE '^[ \t]+(public |protected )?(static )?(final )?class ' "$JAVA" --include='*.java')
if [ "$found" = 1 ]; then
    echo "-> add @RegisterForReflection on the line above each nested class EL reads (skip ones only used in Java)"
    fail=1
else
    echo "ok"
fi

section "Domain/view classes missing @RegisterForReflection"
found=0
while IFS= read -r f; do
    grep -q '@RegisterForReflection' "$f" && continue
    grep -qE '^public (abstract )?(final )?(class|enum) ' "$f" || continue
    echo "$f"
    found=1
done < <(find "$JAVA/domain" "$JAVA/view" "$JAVA/convert" "$JAVA/service" -name '*.java')
if [ "$found" = 1 ]; then
    echo "-> add @RegisterForReflection(serialization = true) like the other showcase classes"
    fail=1
else
    echo "ok"
fi

section "Domain classes registered for serialization but not Serializable"
# They sit in @ViewScoped beans that get serialized. Player/Movie/Place broke EL natively this way.
found=0
while IFS= read -r f; do
    grep -qE '^public (abstract )?(final )?class ' "$f" || continue
    grep -q 'Serializable' "$f" && continue
    echo "$f"
    found=1
done < <(grep -rl 'serialization = true' "$JAVA/domain" --include='*.java')
if [ "$found" = 1 ]; then
    echo "-> make them implement java.io.Serializable"
    fail=1
else
    echo "ok"
fi

section "Paths and resources that only exist in the PF webapp"
# PF keeps its shell in WEB-INF and bundles marked/DOMPurify under showcase/js; here the
# shell is in /template/ and marked/DOMPurify come from mvnpm (library="_static").
hits=$(grep -rnE '"/WEB-INF/|library="showcase"[^>]*(marked|purify)|(marked|purify)[^"]*"[^>]*library="showcase"' "$WEB" --include='*.xhtml' || true)
if [ -n "$hits" ]; then
    echo "$hits"
    echo "-> rewrite /WEB-INF/ to /template/; load marked/DOMPurify from mvnpm like template/head.xhtml does"
    fail=1
else
    echo "ok"
fi

echo
[ "$fail" = 0 ] && echo "All checks passed." || echo "Fix the findings above, then rerun."
exit "$fail"
