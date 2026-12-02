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
package org.apache.struts2.views.freemarker;

import org.junit.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

public class ThemeTemplatesEscapingTest {

    @Test
    public void themeTemplatesNeverRenderValuesThroughThePropertyTag() throws URISyntaxException, IOException {
        Path templateRoot = templateRoot();

        try (Stream<Path> files = Files.walk(templateRoot)) {
            List<String> offenders = files
                    .filter(path -> path.toString().endsWith(".ftl"))
                    .filter(ThemeTemplatesEscapingTest::usesPropertyTag)
                    .map(path -> templateRoot.relativize(path).toString())
                    .sorted()
                    .toList();

            assertThat(offenders)
                    .as("theme templates must not route values through the TagEscaper")
                    .isEmpty();
        }
    }

    @Test
    public void themeTemplatesNeverWriteFieldValuesRaw() throws URISyntaxException, IOException {
        Path templateRoot = templateRoot();

        try (Stream<Path> files = Files.walk(templateRoot)) {
            List<String> offenders = files
                    .filter(path -> path.toString().endsWith(".ftl"))
                    .filter(path -> contains(path, "attributes.nameValue?no_esc") || contains(path, "attributes.label?no_esc"))
                    .map(path -> templateRoot.relativize(path).toString())
                    .sorted()
                    .toList();

            assertThat(offenders).isEmpty();
        }
    }

    private static Path templateRoot() throws URISyntaxException {
        return Paths.get(ThemeTemplatesEscapingTest.class.getResource("/template/simple/text.ftl").toURI())
                .getParent()
                .getParent();
    }

    private static boolean usesPropertyTag(Path template) {
        return contains(template, "<@s.property");
    }

    private static boolean contains(Path template, String text) {
        try {
            return Files.readString(template, StandardCharsets.UTF_8).contains(text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
