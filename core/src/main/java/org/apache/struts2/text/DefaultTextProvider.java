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
package org.apache.struts2.text;

import org.apache.struts2.ActionContext;
import org.apache.struts2.Unchainable;
import org.apache.struts2.inject.Inject;
import org.apache.struts2.text.template.MessageTemplate;
import org.apache.struts2.text.template.MessageTemplateParserFactory;
import org.apache.struts2.text.template.MessageTemplateRenderer;
import org.apache.struts2.text.template.StrutsMessageTemplateParserFactory;
import org.apache.struts2.text.template.StrutsMessageTemplateRenderer;
import org.apache.struts2.util.ValueStack;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.ResourceBundle;

import static java.util.Objects.requireNonNullElse;

/**
 * DefaultTextProvider gets texts from only the default resource bundles associated with the default bundles.
 */
public class DefaultTextProvider implements TextProvider, Serializable, Unchainable {

    // Pinned to the value implicitly computed for the Struts 7.5.1 class shape, so its serialized form still reads.
    private static final long serialVersionUID = -6761367197671570496L;

    private static final Object[] EMPTY_ARGS = new Object[0];

    protected LocalizedTextProvider localizedTextProvider;

    private transient MessageTemplateParserFactory messageTemplateParserFactory = new StrutsMessageTemplateParserFactory();
    private transient MessageTemplateRenderer messageTemplateRenderer = new StrutsMessageTemplateRenderer();

    public DefaultTextProvider() {
    }

    @Inject
    public void setLocalizedTextProvider(LocalizedTextProvider localizedTextProvider) {
        this.localizedTextProvider = localizedTextProvider;
    }

    /**
     * @since 7.6.0
     */
    @Inject
    public void setMessageTemplateParserFactory(MessageTemplateParserFactory messageTemplateParserFactory) {
        this.messageTemplateParserFactory = messageTemplateParserFactory;
    }

    /**
     * @since 7.6.0
     */
    @Inject
    public void setMessageTemplateRenderer(MessageTemplateRenderer messageTemplateRenderer) {
        this.messageTemplateRenderer = messageTemplateRenderer;
    }

    private String formatDefaultValue(String defaultValue, Object[] args) {
        MessageTemplate template = messageTemplateParserFactory.messageParser().parse(defaultValue);
        return messageTemplateRenderer.prepare(template, ActionContext.getContext().getLocale())
                .render(args, expression -> null);
    }

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        messageTemplateParserFactory = new StrutsMessageTemplateParserFactory();
        messageTemplateRenderer = new StrutsMessageTemplateRenderer();
    }

    @Override
    public boolean hasKey(String key) {
        return getText(key) != null;
    }

    @Override
    public String getText(String key) {
        return localizedTextProvider.findDefaultText(key, ActionContext.getContext().getLocale());
    }

    @Override
    public String getText(String key, String defaultValue) {
        String text = getText(key);
        if (text == null) {
            return defaultValue;
        }
        return text;
    }

    @Override
    public String getText(String key, List<?> args) {
        Object[] params;
        if (args != null) {
            params = args.toArray();
        } else {
            params = EMPTY_ARGS;
        }

        return localizedTextProvider.findDefaultText(key, ActionContext.getContext().getLocale(), params);
    }

    @Override
    public String getText(String key, String[] args) {
        Object[] params;
        params = requireNonNullElse(args, EMPTY_ARGS);

        return localizedTextProvider.findDefaultText(key, ActionContext.getContext().getLocale(), params);
    }

    @Override
    public String getText(String key, String defaultValue, List<?> args) {
        String text = getText(key, args);
        if(text == null && defaultValue == null) {
            defaultValue = key;
        }
        if (text == null && defaultValue != null) {
            Object[] params;
            if (args != null) {
                params = args.toArray();
            } else {
                params = EMPTY_ARGS;
            }

            return formatDefaultValue(defaultValue, params);
        }
        return text;
    }

    @Override
    public String getText(String key, String defaultValue, String[] args) {
        String text = getText(key, args);
        if (text == null && defaultValue != null) {
            return formatDefaultValue(defaultValue, requireNonNullElse(args, EMPTY_ARGS));
        }
        return text;
    }

    @Override
    public String getText(String key, String defaultValue, String obj) {
        List<Object> args = new ArrayList<>(1);
        args.add(obj);
        return getText(key, defaultValue, args);
    }

    @Override
    public String getText(String key, String defaultValue, List<?> args, ValueStack stack) {
        //we're not using the value stack here
        return getText(key, defaultValue, args);
    }

    @Override
    public String getText(String key, String defaultValue, String[] args, ValueStack stack) {
        //we're not using the value stack here
        List<Object> values = new ArrayList<>(Arrays.asList(args));
        return getText(key, defaultValue, values);
    }

    @Override
    public ResourceBundle getTexts(String bundleName) {
        return localizedTextProvider.findResourceBundle(bundleName, ActionContext.getContext().getLocale());
    }

    @Override
    public ResourceBundle getTexts() {
        return null;
    }

}
