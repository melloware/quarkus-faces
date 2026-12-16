package org.primefaces.showcase.util;

import io.quarkus.runtime.annotations.RegisterForReflection;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Named;

/**
 * The {@code v=} that OmniFaces' VersionedResourceHandler appends to resource URLs that have none (the showcase's own
 * libraries such as {@code showcase:script/layout.js}), so that every resource URL changes with a deploy and the long
 * browser cache of web.xml ({@code org.apache.myfaces.RESOURCE_MAX_TIME_EXPIRES}) never serves a stale file.
 * <p>
 * The start time of the application: it changes with every deploy, also in the native image (the bean is created at
 * runtime, not at build time).
 */
@RegisterForReflection
@Named
@ApplicationScoped
public class ResourceVersion {

    private final String version = Long.toString(System.currentTimeMillis(), Character.MAX_RADIX);

    public String getVersion() {
        return version;
    }
}
