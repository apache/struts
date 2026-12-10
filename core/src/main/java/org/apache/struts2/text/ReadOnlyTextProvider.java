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

import org.apache.struts2.Unchainable;
import org.apache.struts2.util.ValueStack;

import java.io.Serializable;
import java.util.List;
import java.util.ResourceBundle;

/**
 * The text provider at the bottom of every value stack, so an OGNL {@code getText} call that nothing higher on the
 * stack answers is resolved by the {@code system} {@link TextProvider}. Only this class is added to the OGNL allowlist,
 * not the provider it delegates to, so expressions reach the {@link TextProvider} read methods and nothing else: the
 * delegate's own setters (for example {@code DefaultTextProvider.setLocalizedTextProvider}) stay out of reach.
 *
 * @since 7.6.0
 */
public final class ReadOnlyTextProvider implements TextProvider, Serializable, Unchainable {

    private final TextProvider delegate;

    public ReadOnlyTextProvider(TextProvider delegate) {
        this.delegate = delegate;
    }

    @Override
    public boolean hasKey(String key) {
        return delegate.hasKey(key);
    }

    @Override
    public String getText(String key) {
        return delegate.getText(key);
    }

    @Override
    public String getText(String key, String defaultValue) {
        return delegate.getText(key, defaultValue);
    }

    @Override
    public String getText(String key, String defaultValue, String obj) {
        return delegate.getText(key, defaultValue, obj);
    }

    @Override
    public String getText(String key, List<?> args) {
        return delegate.getText(key, args);
    }

    @Override
    public String getText(String key, String[] args) {
        return delegate.getText(key, args);
    }

    @Override
    public String getText(String key, String defaultValue, List<?> args) {
        return delegate.getText(key, defaultValue, args);
    }

    @Override
    public String getText(String key, String defaultValue, String[] args) {
        return delegate.getText(key, defaultValue, args);
    }

    @Override
    public String getText(String key, String defaultValue, List<?> args, ValueStack stack) {
        return delegate.getText(key, defaultValue, args, stack);
    }

    @Override
    public String getText(String key, String defaultValue, String[] args, ValueStack stack) {
        return delegate.getText(key, defaultValue, args, stack);
    }

    @Override
    public ResourceBundle getTexts(String bundleName) {
        return delegate.getTexts(bundleName);
    }

    @Override
    public ResourceBundle getTexts() {
        return delegate.getTexts();
    }
}
