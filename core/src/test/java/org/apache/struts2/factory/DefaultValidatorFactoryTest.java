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
package org.apache.struts2.factory;

import org.apache.logging.log4j.Level;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ObjectFactory;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsException;
import org.apache.struts2.StrutsInternalTestCase;
import org.apache.struts2.config.ConfigurationException;
import org.apache.struts2.test.LogCapture;
import org.apache.struts2.util.reflection.ReflectionProvider;
import org.apache.struts2.validator.ValidatorConfig;
import org.apache.struts2.validator.ValidatorFactory;
import org.apache.struts2.validator.validators.LocalDateRangeFieldValidator;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

public class DefaultValidatorFactoryTest extends StrutsInternalTestCase {

    private ValidatorFactory validatorFactory;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        validatorFactory = container.getInstance(ValidatorFactory.class);
    }

    private LocalDateRangeFieldValidator localDateValidator(String min) {
        ValidatorConfig config = new ValidatorConfig.Builder("localdate")
                .addParam("fieldName", "birthday")
                .addParam("min", min)
                .build();
        return (LocalDateRangeFieldValidator) validatorFactory.getValidator(config);
    }

    public void testUnconvertibleParamIsLoggedAsWarningAndValidatorIsStillBuiltWhenDisabled() {
        disableFailOnUnconvertibleParam(Map.of());

        try (LogCapture logs = new LogCapture(DefaultValidatorFactory.class)) {
            LocalDateRangeFieldValidator validator = localDateValidator("01/02/2026");

            assertThat(validator.getMin()).isNull();
            assertThat(validator.getFieldName()).isEqualTo("birthday");
            assertThat(logs.messages()).hasSize(1);
            assertThat(logs.messages(Level.WARN)).singleElement().asString().contains(
                    LocalDateRangeFieldValidator.class.getName(), "[min]", "[01/02/2026]", "cannot be converted");
        }
    }

    public void testUnconvertibleParamIsLoggedAsErrorInDevModeWhenDisabled() {
        disableFailOnUnconvertibleParam(Map.of(StrutsConstants.STRUTS_DEVMODE, "true"));

        try (LogCapture logs = new LogCapture(DefaultValidatorFactory.class)) {
            LocalDateRangeFieldValidator validator = localDateValidator("01/02/2026");

            assertThat(validator.getMin()).isNull();
            assertThat(logs.messages()).hasSize(1);
            assertThat(logs.messages(Level.ERROR)).singleElement().asString().contains("[min]", "[01/02/2026]");
        }
    }

    public void testConvertibleParamIsNotLogged() {
        try (LogCapture logs = new LogCapture(DefaultValidatorFactory.class)) {
            LocalDateRangeFieldValidator validator = localDateValidator("2026-02-01");

            assertThat(validator.getMin()).isEqualTo(LocalDate.of(2026, 2, 1));
            assertThat(logs.messages()).isEmpty();
        }
    }

    public void testParamWithoutPropertyIsNotLogged() {
        ValidatorConfig config = new ValidatorConfig.Builder("required")
                .addParam("fieldName", "name")
                .addParam("methodName", "execute")
                .build();

        try (LogCapture logs = new LogCapture(DefaultValidatorFactory.class)) {
            validatorFactory.getValidator(config);

            assertThat(logs.messages()).isEmpty();
        }
    }

    public void testUnconvertibleParamFailsTheValidatorByDefault() {
        Throwable thrown = catchThrowable(() -> localDateValidator("01/02/2026"));

        assertThat(thrown).isInstanceOf(StrutsException.class);
        assertThat(thrown.getCause()).isInstanceOf(ConfigurationException.class)
                .hasMessageContaining(LocalDateRangeFieldValidator.class.getName())
                .hasMessageContaining("[min]")
                .hasMessageContaining("[01/02/2026]");
    }

    public void testUnconvertibleIntParamFailsTheValidatorByDefault() {
        ValidatorConfig config = new ValidatorConfig.Builder("int")
                .addParam("fieldName", "age")
                .addParam("min", "abc")
                .build();

        Throwable thrown = catchThrowable(() -> validatorFactory.getValidator(config));

        assertThat(thrown).isInstanceOf(StrutsException.class);
        assertThat(thrown.getCause()).isInstanceOf(ConfigurationException.class)
                .hasMessageContaining("[min]")
                .hasMessageContaining("[abc]");
    }

    public void testConvertibleParamAndParamWithoutPropertyStillWorkByDefault() {
        ValidatorConfig config = new ValidatorConfig.Builder("required")
                .addParam("fieldName", "name")
                .addParam("methodName", "execute")
                .build();

        try (LogCapture logs = new LogCapture(DefaultValidatorFactory.class)) {
            assertThat(localDateValidator("2026-02-01").getMin()).isEqualTo(LocalDate.of(2026, 2, 1));
            assertThat(validatorFactory.getValidator(config)).isNotNull();
            assertThat(logs.messages()).isEmpty();
        }
    }

    public void testUnconvertibleParamFailsTheValidatorWhenTheConstantIsNotRecognised() {
        initDispatcher(Map.of(StrutsConstants.STRUTS_VALIDATORS_FAIL_ON_UNCONVERTIBLE_PARAM, "flase"));
        validatorFactory = container.getInstance(ValidatorFactory.class);

        Throwable thrown = catchThrowable(() -> localDateValidator("01/02/2026"));

        assertThat(thrown).isInstanceOf(StrutsException.class);
        assertThat(thrown.getCause()).isInstanceOf(ConfigurationException.class);
    }

    public void testUnconvertibleParamFailsTheValidatorWhenTheConstantIsNotInjected() throws Exception {
        DefaultValidatorFactory factory = new DefaultValidatorFactory();
        factory.setObjectFactory(container.getInstance(ObjectFactory.class));
        factory.setReflectionProvider(container.getInstance(ReflectionProvider.class));

        Throwable thrown = catchThrowable(() -> factory.buildValidator(LocalDateRangeFieldValidator.class.getName(),
                Map.of("fieldName", "birthday", "min", "01/02/2026"), ActionContext.getContext().getContextMap()));

        assertThat(thrown).isInstanceOf(ConfigurationException.class).hasMessageContaining("[min]");
    }

    private void disableFailOnUnconvertibleParam(Map<String, String> otherConstants) {
        Map<String, String> constants = new HashMap<>(otherConstants);
        constants.put(StrutsConstants.STRUTS_VALIDATORS_FAIL_ON_UNCONVERTIBLE_PARAM, "false");
        initDispatcher(constants);
        validatorFactory = container.getInstance(ValidatorFactory.class);
    }
}
