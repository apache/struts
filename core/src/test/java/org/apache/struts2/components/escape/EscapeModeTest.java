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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class EscapeModeTest {

    @Test
    public void readsStepsInTheGivenOrder() {
        assertThat(EscapeMode.parseChain("js,html")).containsExactly(EscapeMode.JAVASCRIPT, EscapeMode.HTML);
        assertThat(EscapeMode.parseChain(" csv , xml ")).containsExactly(EscapeMode.CSV, EscapeMode.XML);
    }

    @Test
    public void blankChainHasNoSteps() {
        assertThat(EscapeMode.parseChain(null)).isEmpty();
        assertThat(EscapeMode.parseChain(" ")).isEmpty();
    }

    @Test
    public void rejectsUnknownAndEmptySteps() {
        for (String chain : new String[]{"javascript", "js,htm", "js,,html", "js,", "HTML"}) {
            assertThatThrownBy(() -> EscapeMode.parseChain(chain))
                    .as(chain)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("escapeMode [" + chain + "]")
                    .hasMessageContaining("html, js, xml, csv");
        }
    }
}
