package org.primefaces.showcase.util;

import io.quarkus.runtime.annotations.RegisterForReflection;

// Timing: TechnicalInfo reads the boot start time of Quarkus for the landing page
@RegisterForReflection(targets = {
        org.primefaces.util.FacetUtils.class,
        org.primefaces.context.PrimeRequestContext.class,
        // read by EL on the tag documentation pages
        org.primefaces.cdk.spi.taglib.Tag.class,
        org.primefaces.cdk.spi.taglib.Function.class,
        io.quarkus.bootstrap.runner.Timing.class
}, classNames = {
        // c:forEach varStatus
        "org.apache.myfaces.view.facelets.tag.jstl.core.IterationStatus"
})
public class ReflectionConfig {
}