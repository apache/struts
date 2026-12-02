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
package org.apache.struts2.config.providers;

import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.config.StrutsXmlConfigurationProvider;
import org.apache.struts2.config.entities.ActionConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class XmlConfigurationProviderForwardTargetTest extends StrutsInternalTestCase {

    private static final String CONFIG = "org/apache/struts2/config/providers/struts-forward-target.xml";
    private static final String INVALID_CONFIG = "org/apache/struts2/config/providers/struts-forward-target-invalid.xml";

    public void testForwardTargetAttributeMarksAction() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(CONFIG));

        assertThat(actionConfig("", "Target").isForwardTarget()).isTrue();
    }

    public void testNoAttributeMeansNotForwardTarget() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(CONFIG));

        assertThat(actionConfig("", "Plain").isForwardTarget()).isFalse();
    }

    public void testWildcardActionKeepsForwardTarget() {
        loadConfigurationProviders(new StrutsXmlConfigurationProvider(CONFIG));

        ActionConfig resolved = actionConfig("", "TargetWild-execute");

        assertThat(resolved.getName()).isEqualTo("TargetWild-*");
        assertThat(resolved.isForwardTarget()).isTrue();
    }

    public void testInvalidForwardTargetValueFailsValidation() {
        StrutsXmlConfigurationProvider provider = new StrutsXmlConfigurationProvider(INVALID_CONFIG);

        assertThatThrownBy(() -> loadConfigurationProviders(provider))
            .isInstanceOf(ConfigurationException.class);
    }

    private ActionConfig actionConfig(String namespace, String name) {
        return configuration.getRuntimeConfiguration().getActionConfig(namespace, name);
    }
}
