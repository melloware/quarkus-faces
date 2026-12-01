package org.primefaces.showcase.util;

import io.quarkus.runtime.annotations.RegisterForReflection;

// Timing: TechnicalInfo reads the boot start time of Quarkus for the landing page
@RegisterForReflection(targets = {org.primefaces.util.FacetUtils.class, io.quarkus.bootstrap.runner.Timing.class})
public class ReflectionConfig {
}