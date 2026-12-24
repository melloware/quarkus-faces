/*
 * Copyright (c) 2011-2023 PrimeFaces Extensions
 *
 *  Permission is hereby granted, free of charge, to any person obtaining a copy
 *  of this software and associated documentation files (the "Software"), to deal
 *  in the Software without restriction, including without limitation the rights
 *  to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 *  copies of the Software, and to permit persons to whom the Software is
 *  furnished to do so, subject to the following conditions:
 *
 *  The above copyright notice and this permission notice shall be included in
 *  all copies or substantial portions of the Software.
 *
 *  THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 *  IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 *  FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 *  AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 *  LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 *  OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 *  THE SOFTWARE.
 */
package org.primefaces.showcase.view.app;

import io.quarkus.runtime.annotations.RegisterForReflection;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Named;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import io.quarkus.runtime.ImageMode;
import io.quarkus.runtime.StartupEvent;

import lombok.Data;
import lombok.extern.jbosslog.JBossLog;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.SystemProperties;
import org.omnifaces.util.Faces;
import org.primefaces.showcase.util.VirtualMachine;

/**
 * TechnicalInfo.
 *
 * @author Oleg Varaksin / last modified by Melloware
 * @version $Revision$
 */
@RegisterForReflection(serialization = true)
@ApplicationScoped
@Named
@Data
@JBossLog
public class TechnicalInfo {

    /**
     * Time from the start of the process until Quarkus fired its StartupEvent: what the console reports as
     * "started in". Static, as it is captured once per process.
     */
    private static volatile long startupMillis = -1;
    private static volatile Instant startedAt;

    private String quarkusVersion;
    private String quarkus;
    private String omniFaces;
    private String primeFaces;
    private String primeFacesExt;
    private String facesImpl;
    private String server;
    private String jvmRuntime;
    private String jvmVersion;
    private String jvmVendor;
    private String os;

    @PostConstruct
    protected void initialize() {
        quarkusVersion = StringUtils.defaultIfEmpty(
                io.quarkus.runtime.Quarkus.class.getPackage().getImplementationVersion(), "???");
        quarkus = "Quarkus: " + quarkusVersion;
        omniFaces = "OmniFaces: " + StringUtils.defaultIfEmpty(
                org.omnifaces.util.Faces.class.getPackage().getImplementationVersion(), "???");
        // PF version
        primeFaces = "PrimeFaces: " + StringUtils.defaultIfEmpty(
                org.primefaces.util.Constants.class.getPackage().getImplementationVersion(), "???");
        primeFacesExt = "PrimeFaces Extensions: " + StringUtils
                .defaultIfEmpty(org.primefaces.extensions.util.Constants.class.getPackage()
                        .getImplementationVersion(), "???");
        facesImpl = Strings.CI.remove(Strings.CI.remove(Faces.getImplInfo(), "Core"), "Impl");
        server = Faces.getServerInfo();
        jvmRuntime = SystemProperties.getJavaRuntimeName();
        jvmVersion = SystemProperties.getJavaRuntimeVersion();
        jvmVendor = SystemProperties.getJavaVendor();
        os = SystemProperties.getOsName() + "-" + SystemProperties.getOsVersion() + "-" + SystemProperties.getOsArch();
    }

    static void onStart(@Observes StartupEvent event) {
        long nanoNow = System.nanoTime();
        Instant now = Instant.now();
        startedAt = now;

        // the boot timer Quarkus prints as "started in": also right in dev mode, where the JVM outlives restarts
        long bootStart = quarkusBootStartTime();
        if (bootStart > 0) {
            startupMillis = Duration.ofNanos(nanoNow - bootStart).toMillis();
            return;
        }
        Optional<Instant> processStart = ProcessHandle.current().info().startInstant();
        startupMillis = processStart.map(start -> Duration.between(start, now).toMillis()).orElse(-1L);
    }

    /**
     * @return {@code io.quarkus.bootstrap.runner.Timing.main.bootStartTime} (System.nanoTime based) or -1.
     */
    private static long quarkusBootStartTime() {
        try {
            java.lang.reflect.Field mainField = io.quarkus.bootstrap.runner.Timing.class.getDeclaredField("main");
            mainField.setAccessible(true);
            Object timing = mainField.get(null);
            java.lang.reflect.Field startField = io.quarkus.bootstrap.runner.Timing.class.getDeclaredField("bootStartTime");
            return startField.getLong(timing);
        }
        catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    /**
     * @return true when running as a GraalVM/Mandrel native executable.
     */
    public boolean isNativeImage() {
        return ImageMode.current() == ImageMode.NATIVE_RUN;
    }

    /**
     * @return "Native" or "JVM", the way Quarkus logs it on startup.
     */
    public String getRuntimeMode() {
        return isNativeImage() ? "Native" : "JVM";
    }

    /**
     * @return the startup time of this process formatted like the Quarkus console ("0.178s"), or "n/a".
     */
    public String getStartupTime() {
        long millis = startupMillis;
        if (millis < 0) {
            return "n/a";
        }
        return String.format(java.util.Locale.ROOT, "%.3fs", millis / 1000.0);
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public String getUsedMemory() {
        return VirtualMachine.getUsedMemoryAsString();
    }

    public String getMemory() {
        return VirtualMachine.getMemoryStatisticsAsString();
    }

}