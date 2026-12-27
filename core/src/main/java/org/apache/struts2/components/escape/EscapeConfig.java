/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.struts2.components.escape;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable escape options of a single tag render, passed to {@link TagEscaper}.
 */
public final class EscapeConfig {

    private final TagOrigin origin;
    private final EscapeTarget target;
    private final boolean html;
    private final boolean javaScript;
    private final boolean xml;
    private final boolean csv;
    private final List<EscapeMode> modes;

    private EscapeConfig(Builder builder) {
        this.origin = builder.origin;
        this.target = builder.target;
        if (builder.modes.isEmpty()) {
            this.html = builder.html;
            this.javaScript = builder.javaScript;
            this.xml = builder.xml;
            this.csv = builder.csv;
            this.modes = defaultOrder();
        } else {
            this.html = builder.modes.contains(EscapeMode.HTML);
            this.javaScript = builder.modes.contains(EscapeMode.JAVASCRIPT);
            this.xml = builder.modes.contains(EscapeMode.XML);
            this.csv = builder.modes.contains(EscapeMode.CSV);
            this.modes = builder.modes;
        }
    }

    private List<EscapeMode> defaultOrder() {
        List<EscapeMode> order = new ArrayList<>();
        if (html && !xml) {
            order.add(EscapeMode.HTML);
        }
        if (javaScript) {
            order.add(EscapeMode.JAVASCRIPT);
        }
        if (xml) {
            order.add(EscapeMode.XML);
        }
        if (csv) {
            order.add(EscapeMode.CSV);
        }
        return List.copyOf(order);
    }

    public static Builder builder(TagOrigin origin) {
        return new Builder(origin);
    }

    public TagOrigin origin() {
        return origin;
    }

    public EscapeTarget target() {
        return target;
    }

    public boolean html() {
        return html;
    }

    public boolean javaScript() {
        return javaScript;
    }

    public boolean xml() {
        return xml;
    }

    public boolean csv() {
        return csv;
    }

    /**
     * The escapers to apply, first to last. Without an explicit chain this is the order HTML, JavaScript, XML, CSV of
     * the selected flags, where XML replaces HTML. With one, {@link #html()}, {@link #javaScript()}, {@link #xml()} and
     * {@link #csv()} tell whether the chain contains that escaper.
     *
     * @since 7.6.0
     */
    public List<EscapeMode> modes() {
        return modes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EscapeConfig that)) {
            return false;
        }
        return origin == that.origin && target == that.target && html == that.html && javaScript == that.javaScript
                && xml == that.xml && csv == that.csv && modes.equals(that.modes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(origin, target, html, javaScript, xml, csv, modes);
    }

    @Override
    public String toString() {
        return "EscapeConfig{origin=" + origin + ", target=" + target + ", html=" + html + ", javaScript=" + javaScript
                + ", xml=" + xml + ", csv=" + csv + ", modes=" + modes + '}';
    }

    public static final class Builder {

        private final TagOrigin origin;
        private EscapeTarget target = EscapeTarget.VALUE;
        private boolean html;
        private boolean javaScript;
        private boolean xml;
        private boolean csv;
        private List<EscapeMode> modes = List.of();

        private Builder(TagOrigin origin) {
            this.origin = Objects.requireNonNull(origin, "origin");
        }

        public Builder target(EscapeTarget target) {
            this.target = Objects.requireNonNull(target, "target");
            return this;
        }

        public Builder html(boolean html) {
            this.html = html;
            return this;
        }

        public Builder javaScript(boolean javaScript) {
            this.javaScript = javaScript;
            return this;
        }

        public Builder xml(boolean xml) {
            this.xml = xml;
            return this;
        }

        public Builder csv(boolean csv) {
            this.csv = csv;
            return this;
        }

        /**
         * Sets an explicit chain, which replaces the flags. An empty list keeps the flags.
         *
         * @since 7.6.0
         */
        public Builder modes(List<EscapeMode> modes) {
            this.modes = List.copyOf(modes);
            return this;
        }

        public EscapeConfig build() {
            return new EscapeConfig(this);
        }
    }
}
