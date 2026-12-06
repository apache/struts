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
package org.apache.struts2.security;

import org.apache.struts2.util.TextParseUtil;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Used across different interceptors to check if given string matches one of the excluded patterns.
 */
public interface ExcludedPatternsChecker {

    /**
     * Checks if value matches any of patterns on exclude list
     *
     * @param value to check
     * @return object containing result of matched pattern and pattern itself
     */
    IsExcluded isExcluded(String value);

    /**
     * Sets excluded patterns during runtime
     *
     * @param commaDelimitedPatterns comma delimited string with patterns
     */
    void setExcludedPatterns(String commaDelimitedPatterns);

    /**
     * Sets excluded patterns during runtime
     *
     * @param patterns array of additional excluded patterns
     */
    void setExcludedPatterns(String[] patterns);

    /**
     * Sets excluded patterns during runtime
     *
     * @param patterns set of additional patterns
     */
    void setExcludedPatterns(Set<String> patterns);

    /**
     * Adds patterns to the excluded patterns during runtime, the patterns already defined stay in place.
     * <p>
     * The default implementation defines the already excluded patterns again together with the additional ones,
     * an implementation can override it to add the patterns directly.
     * </p>
     *
     * @param commaDelimitedPatterns comma delimited string with additional patterns
     * @since 7.6.0
     */
    default void addExcludedPatterns(String commaDelimitedPatterns) {
        Set<String> patterns = new LinkedHashSet<>();
        Set<Pattern> excludedPatterns = getExcludedPatterns();
        if (excludedPatterns != null) {
            for (Pattern excludedPattern : excludedPatterns) {
                patterns.add(excludedPattern.pattern());
            }
        }
        patterns.addAll(TextParseUtil.commaDelimitedStringToSet(commaDelimitedPatterns));
        setExcludedPatterns(patterns);
    }

    /**
     * Allow access list of all defined excluded patterns
     *
     * @return set of excluded patterns
     */
    Set<Pattern> getExcludedPatterns();

    final class IsExcluded {

        private final boolean excluded;
        private final String excludedPattern;

        public static IsExcluded yes(Pattern excludedPattern) {
            return new IsExcluded(true, excludedPattern.pattern());
        }

        public static IsExcluded no(Set<Pattern> excludedPatterns) {
            return new IsExcluded(false, excludedPatterns.toString());
        }

        private IsExcluded(boolean excluded, String excludedPattern) {
            this.excluded = excluded;
            this.excludedPattern = excludedPattern;
        }

        public boolean isExcluded() {
            return excluded;
        }

        public String getExcludedPattern() {
            return excludedPattern;
        }

        @Override
        public String toString() {
            return "IsExcluded { " +
                    "excluded=" + excluded +
                    ", excludedPattern=" + excludedPattern +
                    " }";
        }
    }

}
