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

import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class ThreadAllowlistTest {

    private final ThreadAllowlist threadAllowlist = new ThreadAllowlist();

    @Test
    public void allowsClassOutsideAnEvaluation() {
        threadAllowlist.allowClass(String.class);

        assertThat(threadAllowlist.getAllowlist()).contains(String.class);
    }

    @Test
    public void ignoresGrantDuringAnEvaluation() {
        threadAllowlist.beginEvaluation();
        try {
            threadAllowlist.allowClass(String.class);

            assertThat(threadAllowlist.getAllowlist()).isEmpty();
        } finally {
            threadAllowlist.endEvaluation();
        }
    }

    @Test
    public void acceptsGrantAfterTheEvaluationEnds() {
        threadAllowlist.beginEvaluation();
        threadAllowlist.endEvaluation();

        threadAllowlist.allowClass(String.class);

        assertThat(threadAllowlist.getAllowlist()).contains(String.class);
    }

    @Test
    public void ignoresGrantUntilTheOutermostEvaluationEnds() {
        threadAllowlist.beginEvaluation();
        threadAllowlist.beginEvaluation();
        threadAllowlist.endEvaluation();

        threadAllowlist.allowClass(String.class);
        assertThat(threadAllowlist.getAllowlist()).isEmpty();

        threadAllowlist.endEvaluation();
        threadAllowlist.allowClass(String.class);
        assertThat(threadAllowlist.getAllowlist()).contains(String.class);
    }
}
