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
package org.apache.struts2.ognl;

import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.junit.Test;

import java.io.File;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class SecurityMemberAccessConfigExclusionTest extends StrutsJUnit4InternalTestCase {

    private static final List<Class<?>> SAMPLES = List.of(Object.class, Class.class, Thread.class, Runtime.class,
            File.class, java.net.URL.class, java.lang.reflect.Method.class, jakarta.servlet.http.HttpSession.class,
            org.apache.struts2.ActionContext.class, OgnlValueStack.class, ognl.OgnlContext.class,
            String.class, java.util.ArrayList.class, java.time.LocalDate.class, org.apache.struts2.ActionSupport.class,
            String[].class, int.class);

    @Test
    public void excludesWhatSecurityMemberAccessExcludes() {
        assertSameExclusions();
        assertThat(config().isExcluded(File.class)).isTrue();
        assertThat(config().isExcluded(String.class)).isFalse();
    }

    @Test
    public void appliesPatternsAndExemptClasses() {
        initDispatcher(Map.of(StrutsConstants.STRUTS_EXCLUDED_PACKAGE_NAME_PATTERNS, "^java\\.time.*",
                StrutsConstants.STRUTS_EXCLUDED_PACKAGE_EXEMPT_CLASSES, File.class.getName()));

        assertSameExclusions();
        assertThat(config().isExcluded(java.time.LocalDate.class)).isTrue();
        assertThat(config().isExcluded(File.class)).isFalse();
    }

    private SecurityMemberAccessConfig config() {
        return container.getInstance(SecurityMemberAccessConfig.class);
    }

    private void assertSameExclusions() {
        SecurityMemberAccess memberAccess = container.getInstance(SecurityMemberAccess.class);
        for (Class<?> sample : SAMPLES) {
            boolean defaultPackage = config().isDisallowDefaultPackageAccess() && SecurityMemberAccess.toPackageName(sample).isEmpty();
            assertThat(config().isExcluded(sample)).as(sample.getName())
                    .isEqualTo(memberAccess.isClassExcluded(sample) || memberAccess.isPackageExcluded(sample) || defaultPackage);
        }
    }
}
