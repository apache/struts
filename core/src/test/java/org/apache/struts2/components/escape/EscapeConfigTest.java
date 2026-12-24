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

import org.junit.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class EscapeConfigTest {

    @Test
    public void builderDefaultsAllFlagsToFalse() {
        EscapeConfig config = EscapeConfig.builder(TagOrigin.PROPERTY).build();

        assertThat(config.origin()).isEqualTo(TagOrigin.PROPERTY);
        assertThat(config.html()).isFalse();
        assertThat(config.javaScript()).isFalse();
        assertThat(config.xml()).isFalse();
        assertThat(config.csv()).isFalse();
    }

    @Test
    public void builderSetsEachFlag() {
        assertThat(EscapeConfig.builder(TagOrigin.TEXT).html(true).build().html()).isTrue();
        assertThat(EscapeConfig.builder(TagOrigin.TEXT).javaScript(true).build().javaScript()).isTrue();
        assertThat(EscapeConfig.builder(TagOrigin.TEXT).xml(true).build().xml()).isTrue();
        assertThat(EscapeConfig.builder(TagOrigin.TEXT).csv(true).build().csv()).isTrue();
    }

    @Test
    public void equalConfigsAreEqual() {
        EscapeConfig first = EscapeConfig.builder(TagOrigin.TEXT).html(true).xml(true).build();
        EscapeConfig second = EscapeConfig.builder(TagOrigin.TEXT).html(true).xml(true).build();

        assertThat(first)
                .isEqualTo(second)
                .hasSameHashCodeAs(second)
                .isNotEqualTo(EscapeConfig.builder(TagOrigin.PROPERTY).html(true).xml(true).build());
    }

    @Test
    public void builderDefaultsTargetToValue() {
        assertThat(EscapeConfig.builder(TagOrigin.TEXT).build().target()).isEqualTo(EscapeTarget.VALUE);
    }

    @Test
    public void builderSetsTarget() {
        assertThat(EscapeConfig.builder(TagOrigin.TEXT).target(EscapeTarget.PARAM).build().target())
                .isEqualTo(EscapeTarget.PARAM);
    }

    @Test
    public void configsDifferingOnlyInTargetAreNotEqual() {
        assertThat(EscapeConfig.builder(TagOrigin.TEXT).html(true).build())
                .isNotEqualTo(EscapeConfig.builder(TagOrigin.TEXT).html(true).target(EscapeTarget.PARAM).build());
    }

    @Test(expected = NullPointerException.class)
    public void builderRejectsNullTarget() {
        EscapeConfig.builder(TagOrigin.TEXT).target(null);
    }

    @Test
    public void flagsKeepTheDefaultOrder() {
        assertThat(config().html(true).javaScript(true).csv(true).build().modes())
                .containsExactly(EscapeMode.HTML, EscapeMode.JAVASCRIPT, EscapeMode.CSV);
        assertThat(config().html(true).javaScript(true).xml(true).build().modes())
                .containsExactly(EscapeMode.JAVASCRIPT, EscapeMode.XML);
        assertThat(config().build().modes()).isEmpty();
    }

    @Test
    public void explicitModesReplaceTheFlags() {
        EscapeConfig config = config().html(true).xml(true).modes(List.of(EscapeMode.JAVASCRIPT, EscapeMode.CSV)).build();

        assertThat(config.modes()).containsExactly(EscapeMode.JAVASCRIPT, EscapeMode.CSV);
        assertThat(config.html()).isFalse();
        assertThat(config.javaScript()).isTrue();
        assertThat(config.xml()).isFalse();
        assertThat(config.csv()).isTrue();
    }

    @Test
    public void emptyModesKeepTheFlags() {
        assertThat(config().html(true).modes(List.of()).build()).isEqualTo(config().html(true).build());
    }

    @Test
    public void configsDifferingOnlyInOrderAreNotEqual() {
        assertThat(config().modes(List.of(EscapeMode.JAVASCRIPT, EscapeMode.HTML)).build())
                .isNotEqualTo(config().modes(List.of(EscapeMode.HTML, EscapeMode.JAVASCRIPT)).build());
    }

    private static EscapeConfig.Builder config() {
        return EscapeConfig.builder(TagOrigin.PROPERTY);
    }
}
