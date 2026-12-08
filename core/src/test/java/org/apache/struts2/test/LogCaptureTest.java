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
package org.apache.struts2.test;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.junit.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class LogCaptureTest {

    private static final Logger LOG = LogManager.getLogger(LogCaptureTest.class);

    @Test
    public void seesOnlyConfiguredLevelsByDefault() {
        try (LogCapture logs = new LogCapture(LogCaptureTest.class)) {
            LOG.debug("hidden");
            LOG.warn("shown");

            assertThat(logs.messages()).containsExactly("shown");
        }
    }

    @Test
    public void removesTheLoggerConfigItCreated() {
        Logger log = LogManager.getLogger(NeverConfigured.class);

        try (LogCapture logs = new LogCapture(NeverConfigured.class, Level.DEBUG)) {
            log.debug("shown");

            assertThat(logs.messages(Level.DEBUG)).containsExactly("shown");
        }

        assertThat(loggerConfigs()).doesNotContainKey(log.getName());
        assertThat(log.isDebugEnabled()).isFalse();
    }

    @Test
    public void restoresTheLevelOfAnExistingLoggerConfig() {
        Logger log = LogManager.getLogger(AlreadyConfigured.class);
        Configurator.setLevel(log.getName(), Level.WARN);
        try {
            try (LogCapture logs = new LogCapture(AlreadyConfigured.class, Level.DEBUG)) {
                log.debug("shown");

                assertThat(logs.messages(Level.DEBUG)).containsExactly("shown");
            }

            assertThat(loggerConfigs().get(log.getName()).getLevel()).isEqualTo(Level.WARN);
            assertThat(log.isInfoEnabled()).isFalse();
        } finally {
            LoggerContext context = (LoggerContext) LogManager.getContext(false);
            context.getConfiguration().removeLogger(log.getName());
            context.updateLoggers();
        }
    }

    @Test
    public void stopsCollectingWhenClosed() {
        LogCapture logs = new LogCapture(LogCaptureTest.class, Level.DEBUG);
        logs.close();

        LOG.warn("after close");

        assertThat(logs.messages()).isEmpty();
    }

    private static Map<String, LoggerConfig> loggerConfigs() {
        return ((LoggerContext) LogManager.getContext(false)).getConfiguration().getLoggers();
    }

    private static class NeverConfigured {
    }

    private static class AlreadyConfigured {
    }
}
