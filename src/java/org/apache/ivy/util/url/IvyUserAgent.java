/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */
package org.apache.ivy.util.url;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.ivy.Ivy;

/**
 * The single source of the HTTP <code>User-Agent</code> header sent by Ivy.
 * <p>
 * The value is resolved, in order of precedence, from:
 * <ol>
 * <li>the <code>sbt.http.agent</code> system property, when set and not blank, used verbatim as
 * the whole header;</li>
 * <li>the value given to {@link #set(String)} by an embedding tool;</li>
 * <li>{@link #getDefault()}, e.g. <code>sbt-ivy/2.3 (+https://github.com/sbt/ivy)</code>.</li>
 * </ol>
 * Embedding tools are expected to chain their own product token after Ivy's, e.g.
 * <code>IvyUserAgent.set(IvyUserAgent.getDefault() + " sbt/1.13 (+https://www.scala-sbt.org/)")</code>.
 * Versions should be <code>major.minor</code> only.
 */
public final class IvyUserAgent {

    /**
     * System property which, when set, overrides the whole <code>User-Agent</code> header.
     */
    public static final String SYSTEM_PROPERTY = "sbt.http.agent";

    /** Product name used in the default <code>User-Agent</code>. */
    public static final String PRODUCT = "sbt-ivy";

    /** Contact URL used in the default <code>User-Agent</code>. */
    public static final String CONTACT_URL = "https://github.com/sbt/ivy";

    /**
     * Version used when the Ivy version can't be determined, e.g. when <code>module.properties</code>
     * is missing or shadowed by another jar.
     */
    static final String FALLBACK_VERSION = "2.3";

    private static final Pattern MAJOR_MINOR = Pattern.compile("^(2)\\.(\\d+)(?:[^\\d].*)?$");

    private static final String DEFAULT = PRODUCT + "/" + majorMinor(Ivy.getIvyVersion()) + " (+"
            + CONTACT_URL + ")";

    private static volatile String userAgent;

    private IvyUserAgent() {
    }

    /**
     * Returns the <code>User-Agent</code> header value Ivy should send with HTTP requests.
     *
     * @return the <code>User-Agent</code> header value, never <code>null</code>
     */
    public static String get() {
        String fromProperty = System.getProperty(SYSTEM_PROPERTY);
        if (fromProperty != null && fromProperty.trim().length() > 0) {
            return fromProperty.trim();
        }
        String custom = userAgent;
        return custom != null ? custom : DEFAULT;
    }

    /**
     * Sets the <code>User-Agent</code> header value sent by Ivy, for all URL handlers. The
     * <code>sbt.http.agent</code> system property still takes precedence.
     *
     * @param value
     *            the whole header value, or <code>null</code> (or a blank string) to restore
     *            {@link #getDefault()}
     */
    public static void set(String value) {
        userAgent = value == null || value.trim().length() == 0 ? null : value.trim();
    }

    /**
     * Returns Ivy's own product token, e.g. <code>sbt-ivy/2.3 (+https://github.com/sbt/ivy)</code>.
     *
     * @return the default <code>User-Agent</code> header value
     */
    public static String getDefault() {
        return DEFAULT;
    }

    /**
     * Extracts <code>major.minor</code> from an Ivy version such as
     * <code>2.3.0-sbt-&lt;sha&gt;</code>, falling back to {@link #FALLBACK_VERSION} when the
     * version is missing or doesn't look like one of this Ivy fork.
     */
    static String majorMinor(String version) {
        if (version != null) {
            Matcher m = MAJOR_MINOR.matcher(version.trim());
            if (m.matches()) {
                return m.group(1) + "." + m.group(2);
            }
        }
        return FALLBACK_VERSION;
    }
}
