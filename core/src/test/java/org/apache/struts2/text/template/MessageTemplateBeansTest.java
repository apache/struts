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
package org.apache.struts2.text.template;

import org.apache.struts2.StrutsConstants;
import org.apache.struts2.StrutsJUnit4InternalTestCase;
import org.apache.struts2.config.StrutsBeanSelectionProvider;
import org.apache.struts2.inject.ContainerBuilder;
import org.apache.struts2.inject.Scope;
import org.apache.struts2.util.location.LocatableProperties;
import org.junit.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

public class MessageTemplateBeansTest extends StrutsJUnit4InternalTestCase {

    @Test
    public void configuredContainerProvidesTheDefaults() {
        assertThat(container.getInstance(MessageTemplateParserFactory.class))
                .isExactlyInstanceOf(StrutsMessageTemplateParserFactory.class);
        assertThat(container.getInstance(MessageTemplateRenderer.class))
                .isExactlyInstanceOf(StrutsMessageTemplateRenderer.class);
    }

    @Test
    public void defaultsAreDeclaredUnderTheStrutsName() {
        assertThat(container.getInstance(MessageTemplateParserFactory.class, "struts"))
                .isExactlyInstanceOf(StrutsMessageTemplateParserFactory.class);
        assertThat(container.getInstance(MessageTemplateRenderer.class, "struts"))
                .isExactlyInstanceOf(StrutsMessageTemplateRenderer.class);
    }

    @Test
    public void parserFactoryIsSelectedByConstant() {
        ContainerBuilder builder = new ContainerBuilder();
        builder.factory(MessageTemplateParserFactory.class, "struts", StrutsMessageTemplateParserFactory.class, Scope.SINGLETON);
        builder.factory(MessageTemplateParserFactory.class, "custom", CustomParserFactory.class, Scope.SINGLETON);
        LocatableProperties props = new LocatableProperties();
        props.setProperty(StrutsConstants.STRUTS_MESSAGE_TEMPLATE_PARSER_FACTORY, "custom");

        new StrutsBeanSelectionProvider().register(builder, props);

        assertThat(builder.create(false).getInstance(MessageTemplateParserFactory.class))
                .isExactlyInstanceOf(CustomParserFactory.class);
    }

    @Test
    public void rendererIsSelectedByConstant() {
        ContainerBuilder builder = new ContainerBuilder();
        builder.factory(MessageTemplateRenderer.class, "struts", StrutsMessageTemplateRenderer.class, Scope.SINGLETON);
        builder.factory(MessageTemplateRenderer.class, "custom", CustomRenderer.class, Scope.SINGLETON);
        LocatableProperties props = new LocatableProperties();
        props.setProperty(StrutsConstants.STRUTS_MESSAGE_TEMPLATE_RENDERER, "custom");

        new StrutsBeanSelectionProvider().register(builder, props);

        assertThat(builder.create(false).getInstance(MessageTemplateRenderer.class))
                .isExactlyInstanceOf(CustomRenderer.class);
    }

    public static class CustomParserFactory extends StrutsMessageTemplateParserFactory {
    }

    public static class CustomRenderer implements MessageTemplateRenderer {
        @Override
        public PreparedMessage prepare(MessageTemplate template, Locale locale) {
            return (arguments, evaluator) -> "";
        }
    }
}
