package org.primefaces.showcase.util.taglib;

import org.primefaces.cdk.api.PrimeClientBehaviorEventKeys;
import org.primefaces.cdk.api.PrimeFacetKeys;
import org.primefaces.cdk.api.PrimePropertyKeys;

import java.io.Serializable;

import io.quarkus.runtime.annotations.RegisterForReflection;
import lombok.Getter;

/**
 * Quarkus only: snapshots of the PrimeFaces CDK property, facet and event keys for the tag documentation page.
 * The keys are generated enums (one per component), so EL can't read their getters in a native image unless each
 * one is registered for reflection. These copies expose the same getters, keeping tagDocumentation.xhtml as in PF.
 */
@RegisterForReflection
public final class KeyDocs {

    private KeyDocs() {
    }

    @Getter
    @RegisterForReflection
    public static class TypeDoc implements Serializable {
        private final String name;
        private final String simpleName;

        public TypeDoc(Class<?> type) {
            this.name = type == null ? null : type.getName();
            this.simpleName = type == null ? null : type.getSimpleName();
        }
    }

    @Getter
    @RegisterForReflection
    public static class PropertyDoc implements Serializable {
        private final String name;
        private final TypeDoc type;
        private final String description;
        private final boolean required;
        private final String defaultValue;
        private final String implicitDefaultValue;
        private final boolean hidden;

        public PropertyDoc(PrimePropertyKeys key) {
            this.name = key.getName();
            this.type = new TypeDoc(key.getType());
            this.description = key.getDescription();
            this.required = key.isRequired();
            this.defaultValue = key.getDefaultValue();
            this.implicitDefaultValue = key.getImplicitDefaultValue();
            this.hidden = key.isHidden();
        }
    }

    @Getter
    @RegisterForReflection
    public static class FacetDoc implements Serializable {
        private final String name;
        private final String description;

        public FacetDoc(PrimeFacetKeys key) {
            this.name = key.getName();
            this.description = key.getDescription();
        }
    }

    @Getter
    @RegisterForReflection
    public static class EventDoc implements Serializable {
        private final String name;
        private final TypeDoc type;
        private final String description;
        private final boolean implicit;
        private final boolean defaultEvent;

        public EventDoc(PrimeClientBehaviorEventKeys key) {
            this.name = key.getName();
            this.type = new TypeDoc(key.getType());
            this.description = key.getDescription();
            this.implicit = key.isImplicit();
            this.defaultEvent = key.isDefaultEvent();
        }
    }
}
