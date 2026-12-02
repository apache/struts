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
package org.apache.struts2.maven.watch;

import org.apache.maven.model.Resource;
import org.junit.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class WatchedRootTest {

    @Test
    public void resourceIsResolvedAgainstTheBasedir() {
        Resource resource = new Resource();
        resource.setDirectory("src/main/resources");
        resource.setIncludes(List.of("**/*.xml"));
        resource.setExcludes(List.of("secret/**"));
        resource.setTargetPath("META-INF");
        resource.setFiltering(true);
        Path basedir = Path.of("app").toAbsolutePath();

        WatchedRoot root = WatchedRoot.of(resource, basedir);

        assertThat(root).isEqualTo(new WatchedRoot(basedir.resolve("src/main/resources"),
                List.of("**/*.xml"), List.of("secret/**"), "META-INF", true));
    }
}
