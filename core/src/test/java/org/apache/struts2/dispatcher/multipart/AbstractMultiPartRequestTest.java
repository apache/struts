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
package org.apache.struts2.dispatcher.multipart;

import org.apache.commons.fileupload2.jakarta.servlet6.JakartaServletDiskFileUpload;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.struts2.dispatcher.LocalizedMessage;
import org.apache.struts2.test.LogCapture;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

abstract class AbstractMultiPartRequestTest {

    protected static String tempDir;

    protected MockHttpServletRequest mockRequest;

    protected final String boundary = "_boundary_";
    protected final String endline = "\r\n";

    protected AbstractMultiPartRequest multiPart;

    abstract protected AbstractMultiPartRequest createMultipartRequest();

    @BeforeClass
    public static void beforeClass() throws IOException {
        File tempFile = File.createTempFile("struts", "fileupload");
        assertThat(tempFile.delete()).isTrue();
        assertThat(tempFile.mkdirs()).isTrue();
        tempDir = tempFile.getAbsolutePath();
    }

    @Before
    public void before() {
        mockRequest = new MockHttpServletRequest();
        mockRequest.setCharacterEncoding(StandardCharsets.UTF_8.name());
        mockRequest.setMethod("post");
        mockRequest.setContentType("multipart/form-data; boundary=" + boundary);

        multiPart = createMultipartRequest();
    }

    @After
    public void after() {
        multiPart.cleanUp();
    }

    @Test
    public void uploadedFilesToDisk() throws IOException {
        // given
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        // when
        multiPart.setBufferSize("1"); // always write files into disk
        multiPart.parse(mockRequest, tempDir);

        // then
        assertThat(multiPart.getErrors())
                .isEmpty();

        assertThat(multiPart.getFileParameterNames().asIterator()).toIterable()
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .containsOnly("file1", "file2");
        assertThat(multiPart.getFile("file1")).allSatisfy(file -> {
            assertThat(file.isFile())
                    .isTrue();
            assertThat(file.getOriginalName())
                    .isEqualTo("test1.csv");
            assertThat(file.getContentType())
                    .isEqualTo("text/csv");
            assertThat(file.getInputName())
                    .isEqualTo("file1");
            assertThat(file.getContent()).asInstanceOf(InstanceOfAssertFactories.FILE)
                    .exists()
                    .content()
                    .isEqualTo("1,2,3,4");
        });
        assertThat(multiPart.getFile("file2")).allSatisfy(file -> {
            assertThat(file.isFile())
                    .isTrue();
            assertThat(file.getOriginalName())
                    .isEqualTo("test2.csv");
            assertThat(file.getContentType())
                    .isEqualTo("text/csv");
            assertThat(file.getInputName())
                    .isEqualTo("file2");
            assertThat(file.getContent())
                    .asInstanceOf(InstanceOfAssertFactories.FILE)
                    .exists()
                    .content()
                    .isEqualTo("5,6,7,8");
        });
    }

    @Test
    public void originalNameIsRawButBaseNameAccessorStripsPath() throws IOException {
        // given
        String content = formFile("file1", "../evil.csv", "1,2,3,4") +
                formFile("file2", "C:\\x\\y.txt", "5,6,7,8") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        // when
        multiPart.setBufferSize("1");
        multiPart.parse(mockRequest, tempDir);

        // then
        assertThat(multiPart.getErrors()).isEmpty();

        assertThat(multiPart.getFile("file1")).allSatisfy(file -> {
            assertThat(file.getOriginalName()).isEqualTo("../evil.csv");
            assertThat(file.getOriginalBaseName()).isEqualTo("evil.csv");
            assertThat(file.getName()).doesNotContain("..").doesNotContain("evil.csv");
        });
        assertThat(multiPart.getFile("file2")).allSatisfy(file ->
                assertThat(file.getOriginalBaseName()).isEqualTo("y.txt"));
    }

    @Test
    public void uploadedMultipleFilesToDisk() throws IOException {
        // given
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file1", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        // when
        multiPart.setBufferSize("1"); // always write files into disk
        multiPart.parse(mockRequest, tempDir);

        // then
        assertThat(multiPart.getErrors())
                .isEmpty();

        assertThat(multiPart.getFileParameterNames().asIterator()).toIterable()
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .containsOnly("file1");
        assertThat(multiPart.getFile("file1")).allSatisfy(file -> {
            if (Objects.equals(file.getName(), "test1.csv")) {
                assertThat(file.isFile())
                        .isTrue();
                assertThat(file.getOriginalName())
                        .isEqualTo("test1.csv");
                assertThat(file.getContentType())
                        .isEqualTo("text/csv");
                assertThat(file.getInputName())
                        .isEqualTo("file1");
                assertThat(file.getContent()).asInstanceOf(InstanceOfAssertFactories.FILE)
                        .exists()
                        .content()
                        .isEqualTo("1,2,3,4");
            }
            if (Objects.equals(file.getName(), "test2.csv")) {
                assertThat(file.isFile())
                        .isTrue();
                assertThat(file.getOriginalName())
                        .isEqualTo("test2.csv");
                assertThat(file.getContentType())
                        .isEqualTo("text/csv");
                assertThat(file.getInputName())
                        .isEqualTo("file1");
                assertThat(file.getContent())
                        .asInstanceOf(InstanceOfAssertFactories.FILE)
                        .exists()
                        .content()
                        .isEqualTo("5,6,7,8");
            }
        });
    }

    @Test
    public void uploadedFilesWithLargeBuffer() throws IOException {
        // given
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        // when
        multiPart.setBufferSize("8192"); // streams files into disk using larger buffer
        multiPart.parse(mockRequest, tempDir);

        // then
        assertThat(multiPart.getErrors())
                .isEmpty();

        assertThat(multiPart.getFileParameterNames().asIterator()).toIterable()
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .containsOnly("file1", "file2");
        assertThat(multiPart.getFile("file1")).allSatisfy(file -> {
            assertThat(file.getOriginalName())
                    .isEqualTo("test1.csv");
            assertThat(file.getContentType())
                    .isEqualTo("text/csv");
            assertThat(file.getInputName())
                    .isEqualTo("file1");
            assertThat(file.getContent())
                    .asInstanceOf(InstanceOfAssertFactories.FILE)
                    .exists()
                    .content()
                    .isEqualTo("1,2,3,4");
            assertThat(file.isFile())
                    .isTrue();
        });
        assertThat(multiPart.getFile("file2")).allSatisfy(file -> {
            assertThat(file.getOriginalName())
                    .isEqualTo("test2.csv");
            assertThat(file.getInputName())
                    .isEqualTo("file2");
            assertThat(file.getContent())
                    .asInstanceOf(InstanceOfAssertFactories.FILE)
                    .exists()
                    .content()
                    .isEqualTo("5,6,7,8");
            assertThat(file.isFile())
                    .isTrue();
        });
    }

    @Test
    public void cleanUp() throws IOException {
        // given
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        // when
        multiPart.parse(mockRequest, tempDir);

        // then
        assertThat(multiPart.getErrors())
                .isEmpty();

        assertThat(multiPart.getFileParameterNames().asIterator()).toIterable()
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .containsOnly("file1", "file2");
        assertThat(multiPart.getFile("file1")).allSatisfy(file -> {
            assertThat(file.getOriginalName())
                    .isEqualTo("test1.csv");
            assertThat(file.getContentType())
                    .isEqualTo("text/csv");
            assertThat(file.getInputName())
                    .isEqualTo("file1");
            assertThat(file.getContent()).asInstanceOf(InstanceOfAssertFactories.FILE)
                    .exists()
                    .content()
                    .isEqualTo("1,2,3,4");
            assertThat(file.isFile())
                    .isTrue();
        });
        assertThat(multiPart.getFile("file2")).allSatisfy(file -> {
            assertThat(file.getOriginalName())
                    .isEqualTo("test2.csv");
            assertThat(file.getContentType())
                    .isEqualTo("text/csv");
            assertThat(file.getInputName())
                    .isEqualTo("file2");
            assertThat(file.getContent())
                    .asInstanceOf(InstanceOfAssertFactories.FILE)
                    .exists()
                    .content()
                    .isEqualTo("5,6,7,8");
            assertThat(file.isFile())
                    .isTrue();
        });

        List<UploadedFile> uploadedFiles = new ArrayList<>();
        for (Map.Entry<String, List<UploadedFile>> entry : multiPart.uploadedFiles.entrySet()) {
            uploadedFiles.addAll(entry.getValue());
        }

        // when
        multiPart.cleanUp();

        // then
        assertThat(multiPart.uploadedFiles)
                .isEmpty();
        assertThat(multiPart.parameters)
                .isEmpty();
        assertThat(uploadedFiles).allSatisfy(file ->
                assertThat(file.getContent()).asInstanceOf(InstanceOfAssertFactories.FILE)
                        .doesNotExist()
        );
    }

    @Test
    public void nonMultiPartUpload() throws IOException {
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        // given
        mockRequest.setContentType("");

        // when
        multiPart.parse(mockRequest, tempDir);

        // then
        assertThat(multiPart.getErrors())
                .map(LocalizedMessage::getTextKey)
                .containsExactly("struts.messages.upload.error.FileUploadContentTypeException");

        assertThat(multiPart.getFileParameterNames().asIterator()).toIterable()
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .isEmpty();
    }

    @Test
    public void maxSize() throws IOException {
        // given
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        // when
        multiPart.setMaxSize("1");
        multiPart.parse(mockRequest, tempDir);

        // then
        assertThat(multiPart.uploadedFiles)
                .isEmpty();

        assertThat(multiPart.getErrors())
                .map(LocalizedMessage::getTextKey)
                .containsExactly("struts.messages.upload.error.FileUploadSizeException");
    }

    @Test
    public void maxFilesSize() throws IOException {
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        multiPart.setMaxFileSize("1");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors())
                .map(LocalizedMessage::getTextKey)
                .containsExactly("struts.messages.upload.error.FileUploadByteCountLimitException");
    }

    @Test
    public void maxFiles() throws IOException {
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.US_ASCII));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        multiPart.setMaxFiles("1");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.errors)
                .map(LocalizedMessage::getTextKey)
                .containsExactly("struts.messages.upload.error.FileUploadFileCountLimitException");
    }

    @Test
    public void maxParameterCountSetterStoresValue() {
        multiPart.setMaxParameterCount("42");
        assertThat(multiPart.maxParameterCount).isEqualTo(42L);
    }

    @Test
    public void maxStringLength() throws IOException {
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                formField("longText", "very long text") +
                formField("shortText", "short text") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        multiPart.setMaxStringLength("10");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors())
                .map(LocalizedMessage::getTextKey)
                .containsExactly("struts.messages.upload.error.parameter.too.long");
    }

    @Test
    public void mismatchCharset() throws IOException {
        // give
        String content = formFile("file1", "test1.csv", "Ł,Ś,Ż,Ó") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        // when
        multiPart.setDefaultEncoding(StandardCharsets.ISO_8859_1.name());
        multiPart.parse(mockRequest, tempDir);

        // then
        assertThat(multiPart.getErrors())
                .isEmpty();

        assertThat(multiPart.getFileParameterNames().asIterator()).toIterable()
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .containsOnly("file1");
        assertThat(multiPart.getFile("file1")).allSatisfy(file -> {
            assertThat(file.getOriginalName())
                    .isEqualTo("test1.csv");
            assertThat(file.getContentType())
                    .isEqualTo("text/csv");
            assertThat(file.getContent())
                    .asInstanceOf(InstanceOfAssertFactories.FILE)
                    .exists()
                    .content()
                    .isEqualTo("Ł,Ś,Ż,Ó");
            assertThat(file.isFile())
                    .isTrue();
        });
    }

    @Test
    public void normalFields() throws IOException {
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                formField("longText", "very long text") +
                formField("shortText", "short text") +
                formField("multi", "multi1") +
                formField("multi", "multi2") +
                endline + "--" + boundary + "--";

        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors())
                .isEmpty();

        assertThat(multiPart.getParameterNames().asIterator()).toIterable()
                .containsOnly("longText", "shortText", "multi");
        assertThat(multiPart.getParameterValues("longText"))
                .contains("very long text");
        assertThat(multiPart.getParameterValues("shortText"))
                .contains("short text");
        assertThat(multiPart.getParameter("longText"))
                .isEqualTo("very long text");
        assertThat(multiPart.getParameter("shortText"))
                .isEqualTo("short text");
        assertThat(multiPart.getParameterValues("multi"))
                .containsOnly("multi1", "multi2");
        assertThat(multiPart.getParameterValues("not-existing"))
                .isNull();
    }

    @Test
    public void unableParseRequest() throws IOException {
        String content = formFile("file1", "test1.csv", "1,2,3,4");
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        assertThat(JakartaServletDiskFileUpload.isMultipartContent(mockRequest)).isTrue();

        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors())
                .map(LocalizedMessage::getTextKey)
                .containsExactly("struts.messages.upload.error.FileUploadException");
    }

    @Test
    public void cleanupDoesNotClearErrorsList() throws IOException {
        // given - create a scenario that generates errors
        String content = formFile("file1", "test1.csv", "1,2,3,4");
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));
        
        multiPart.setMaxSize("1"); // Very small to trigger error
        multiPart.parse(mockRequest, tempDir);
        
        // Verify errors exist
        assertThat(multiPart.getErrors()).isNotEmpty();
        int originalErrorCount = multiPart.getErrors().size();
        
        // when
        multiPart.cleanUp();
        
        // then - errors should remain (cleanup doesn't clear errors)
        assertThat(multiPart.getErrors()).hasSize(originalErrorCount);
    }

    @Test
    public void largeFileUploadHandling() throws IOException {
        // Test that large files are handled properly
        StringBuilder largeContent = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            largeContent.append("line").append(i).append(",");
        }
        
        String content = formFile("largefile", "large.csv", largeContent.toString()) +
                        endline + "--" + boundary + "--";
        
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));
        
        // when
        multiPart.parse(mockRequest, tempDir);
        
        // then - should complete without memory issues
        assertThat(multiPart.getErrors()).isEmpty();
        assertThat(multiPart.getFile("largefile")).hasSize(1);
        
        // Cleanup should properly handle large files
        multiPart.cleanUp();
        assertThat(multiPart.uploadedFiles).isEmpty();
    }

    @Test
    public void multipleFileUploadWithMixedContent() throws IOException {
        // Test mixed content with multiple files and parameters
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                        formField("param1", "value1") +
                        formFile("file2", "test2.csv", "5,6,7,8") +
                        formField("param2", "value2") +
                        formFile("file3", "test3.csv", "9,10,11,12") +
                        formField("param3", "value3") +
                        endline + "--" + boundary + "--";
        
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));
        
        // when
        multiPart.parse(mockRequest, tempDir);
        
        // then - verify all content was processed
        assertThat(multiPart.getErrors()).isEmpty();
        assertThat(multiPart.getFile("file1")).hasSize(1);
        assertThat(multiPart.getFile("file2")).hasSize(1);
        assertThat(multiPart.getFile("file3")).hasSize(1);
        assertThat(multiPart.getParameter("param1")).isEqualTo("value1");
        assertThat(multiPart.getParameter("param2")).isEqualTo("value2");
        assertThat(multiPart.getParameter("param3")).isEqualTo("value3");
        
        // Store file paths for post-cleanup verification
        List<String> filePaths = new ArrayList<>();
        for (UploadedFile file : multiPart.getFile("file1")) {
            filePaths.add(file.getAbsolutePath());
        }
        for (UploadedFile file : multiPart.getFile("file2")) {
            filePaths.add(file.getAbsolutePath());
        }
        for (UploadedFile file : multiPart.getFile("file3")) {
            filePaths.add(file.getAbsolutePath());
        }
        
        // when - cleanup
        multiPart.cleanUp();
        
        // then - verify complete cleanup
        assertThat(multiPart.uploadedFiles).isEmpty();
        assertThat(multiPart.parameters).isEmpty();
        
        // Verify files are deleted
        for (String filePath : filePaths) {
            assertThat(new File(filePath)).doesNotExist();
        }
    }

    @Test
    public void createTemporaryFileGeneratesSecureNames() {
        // Create a test instance to access the protected method
        AbstractMultiPartRequest testRequest = createMultipartRequest();
        Path testLocation = Paths.get(tempDir);
        
        // when - create multiple temporary files
        File tempFile1 = testRequest.createTemporaryFile("test1.csv", testLocation);
        File tempFile2 = testRequest.createTemporaryFile("test2.csv", testLocation);
        File tempFile3 = testRequest.createTemporaryFile("../../../malicious.csv", testLocation);
        
        // then - verify secure naming
        assertThat(tempFile1.getName()).startsWith("upload_");
        assertThat(tempFile1.getName()).endsWith(".tmp");
        assertThat(tempFile2.getName()).startsWith("upload_");
        assertThat(tempFile2.getName()).endsWith(".tmp");
        assertThat(tempFile3.getName()).startsWith("upload_");
        assertThat(tempFile3.getName()).endsWith(".tmp");
        
        // Verify each file has a unique name
        assertThat(tempFile1.getName()).isNotEqualTo(tempFile2.getName());
        assertThat(tempFile2.getName()).isNotEqualTo(tempFile3.getName());
        assertThat(tempFile1.getName()).isNotEqualTo(tempFile3.getName());
        
        // Verify all files are in the correct location
        assertThat(tempFile1.getParent()).isEqualTo(tempDir);
        assertThat(tempFile2.getParent()).isEqualTo(tempDir);
        assertThat(tempFile3.getParent()).isEqualTo(tempDir);
        
        // Verify malicious filename doesn't affect the location
        assertThat(tempFile3.getName()).doesNotContain("..");
        assertThat(tempFile3.getName()).doesNotContain("/");
        assertThat(tempFile3.getName()).doesNotContain("\\");
        
        // Clean up test files
        tempFile1.delete();
        tempFile2.delete();
        tempFile3.delete();
    }

    @Test
    public void createTemporaryFileDoesNotInjectLineBreaksIntoLog() {
        AbstractMultiPartRequest testRequest = createMultipartRequest();
        Path testLocation = Paths.get(tempDir);

        Logger logger = (Logger) LogManager.getLogger(AbstractMultiPartRequest.class);
        Level previousLevel = logger.getLevel();
        Configurator.setLevel(logger.getName(), Level.DEBUG);
        File tempFile;
        try (LogCapture logs = new LogCapture(AbstractMultiPartRequest.class)) {
            tempFile = testRequest.createTemporaryFile("test.csv\n12:00:00 ERROR forged", testLocation);

            assertThat(logs.messages())
                    .hasSize(1)
                    .first()
                    .satisfies(message -> {
                        assertThat(message).contains("12:00:00 ERROR forged");
                        assertThat(message).doesNotContain("\n").doesNotContain("\r");
                    });
        } finally {
            Configurator.setLevel(logger.getName(), previousLevel);
        }

        tempFile.delete();
    }

    @Test
    public void createTemporaryFileInSpecificDirectory() throws IOException {
        // Create a subdirectory for testing
        Path subDir = Paths.get(tempDir, "subdir");
        Files.createDirectories(subDir);
        
        AbstractMultiPartRequest testRequest = createMultipartRequest();
        
        // when
        File tempFile = testRequest.createTemporaryFile("test.csv", subDir);
        
        // then - verify file is created in the specified subdirectory
        assertThat(tempFile.getParent()).isEqualTo(subDir.toString());
        assertThat(tempFile.getName()).startsWith("upload_");
        assertThat(tempFile.getName()).endsWith(".tmp");
        
        // Clean up
        tempFile.delete();
        Files.delete(subDir);
    }

    @Test
    public void createTemporaryFileWithNullFileName() throws IOException {
        AbstractMultiPartRequest testRequest = createMultipartRequest();
        Path testLocation = Paths.get(tempDir);
        
        // when - create temp file with null filename
        File tempFile = testRequest.createTemporaryFile(null, testLocation);
        
        // then - should still create a valid temporary file
        assertThat(tempFile.getName()).startsWith("upload_");
        assertThat(tempFile.getName()).endsWith(".tmp");
        assertThat(tempFile.getParent()).isEqualTo(tempDir);
        
        // Clean up
        tempFile.delete();
    }

    @Test
    public void createTemporaryFileWithEmptyFileName() throws IOException {
        AbstractMultiPartRequest testRequest = createMultipartRequest();
        Path testLocation = Paths.get(tempDir);
        
        // when - create temp file with empty filename
        File tempFile = testRequest.createTemporaryFile("", testLocation);
        
        // then - should still create a valid temporary file
        assertThat(tempFile.getName()).startsWith("upload_");
        assertThat(tempFile.getName()).endsWith(".tmp");
        assertThat(tempFile.getParent()).isEqualTo(tempDir);
        
        // Clean up
        tempFile.delete();
    }

    @Test
    public void createTemporaryFileWithSpecialCharacters() {
        AbstractMultiPartRequest testRequest = createMultipartRequest();
        Path testLocation = Paths.get(tempDir);
        
        // when - create temp files with various special characters
        File tempFile1 = testRequest.createTemporaryFile("file with spaces.csv", testLocation);
        File tempFile2 = testRequest.createTemporaryFile("file@#$%^&*().csv", testLocation);
        File tempFile3 = testRequest.createTemporaryFile("файл.csv", testLocation); // Cyrillic
        
        // then - all should create valid secure temporary files
        File[] tempFiles = {tempFile1, tempFile2, tempFile3};
        for (File tempFile : tempFiles) {
            assertThat(tempFile.getName()).startsWith("upload_");
            assertThat(tempFile.getName()).endsWith(".tmp");
            assertThat(tempFile.getParent()).isEqualTo(tempDir);
            // Verify no special characters leak into the actual filename
            assertThat(tempFile.getName()).matches("upload_[a-zA-Z0-9_]+\\.tmp");
        }
        
        // All should have unique names
        assertThat(tempFile1.getName()).isNotEqualTo(tempFile2.getName());
        assertThat(tempFile2.getName()).isNotEqualTo(tempFile3.getName());
        assertThat(tempFile1.getName()).isNotEqualTo(tempFile3.getName());
        
        // Clean up
        tempFile1.delete();
        tempFile2.delete();
        tempFile3.delete();
    }

    @Test
    public void createTemporaryFileConsistentNaming() {
        AbstractMultiPartRequest testRequest = createMultipartRequest();
        Path testLocation = Paths.get(tempDir);
        
        // when - create many temporary files to verify naming consistency
        List<File> tempFiles = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            tempFiles.add(testRequest.createTemporaryFile("test" + i + ".csv", testLocation));
        }
        
        // then - all should follow the same naming pattern
        for (File tempFile : tempFiles) {
            assertThat(tempFile.getName()).startsWith("upload_");
            assertThat(tempFile.getName()).endsWith(".tmp");
            assertThat(tempFile.getParent()).isEqualTo(tempDir);
            // Verify UUID pattern (without hyphens, replaced with underscores)
            assertThat(tempFile.getName()).matches("upload_[a-zA-Z0-9_]+\\.tmp");
        }
        
        // Verify all names are unique
        List<String> fileNames = tempFiles.stream().map(File::getName).toList();
        assertThat(fileNames).doesNotHaveDuplicates();
        
        // Clean up
        tempFiles.forEach(File::delete);
    }

    @Test
    public void emptyFileUploadsAreRejected() throws IOException {
        // Test that empty files (0 bytes) are rejected with proper error message
        String content = 
            endline + "--" + boundary + endline +
            "Content-Disposition: form-data; name=\"emptyfile\"; filename=\"empty.txt\"" + endline +
            "Content-Type: text/plain" + endline +
            endline +
            // No content - this creates a 0-byte file
            endline + "--" + boundary + "--";
        
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));
        
        // when
        multiPart.parse(mockRequest, tempDir);
        
        // then - should reject empty file and add error
        assertThat(multiPart.getErrors())
                .hasSize(1)
                .first()
                .satisfies(error -> {
                    assertThat(error.getTextKey()).isEqualTo("struts.messages.upload.error.IllegalArgumentException");
                    assertThat(error.getArgs()).containsExactly("empty.txt", "emptyfile");
                });
        assertThat(multiPart.uploadedFiles).isEmpty();
        assertThat(multiPart.getFile("emptyfile")).isEmpty();
    }

    @Test
    public void mixedEmptyAndValidFilesProcessedCorrectly() throws IOException {
        // Test that valid files are processed while empty files are rejected
        String content = 
            endline + "--" + boundary + endline +
            "Content-Disposition: form-data; name=\"emptyfile1\"; filename=\"empty1.txt\"" + endline +
            "Content-Type: text/plain" + endline +
            endline +
            // No content - empty file
            endline + "--" + boundary + endline +
            "Content-Disposition: form-data; name=\"validfile\"; filename=\"valid.txt\"" + endline +
            "Content-Type: text/plain" + endline +
            endline +
            "some valid content" +
            endline + "--" + boundary + endline +
            "Content-Disposition: form-data; name=\"emptyfile2\"; filename=\"empty2.txt\"" + endline +
            "Content-Type: application/octet-stream" + endline +
            endline +
            // Another empty file
            endline + "--" + boundary + "--";
        
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));
        
        // when
        multiPart.parse(mockRequest, tempDir);
        
        // then - should have 2 errors for empty files, 1 valid file processed
        assertThat(multiPart.getErrors()).hasSize(2);
        assertThat(multiPart.getErrors().get(0))
                .satisfies(error -> {
                    assertThat(error.getTextKey()).isEqualTo("struts.messages.upload.error.IllegalArgumentException");
                    assertThat(error.getArgs()).containsExactly("empty1.txt", "emptyfile1");
                });
        assertThat(multiPart.getErrors().get(1))
                .satisfies(error -> {
                    assertThat(error.getTextKey()).isEqualTo("struts.messages.upload.error.IllegalArgumentException");
                    assertThat(error.getArgs()).containsExactly("empty2.txt", "emptyfile2");
                });
        
        // Only the valid file should be processed
        assertThat(multiPart.uploadedFiles).hasSize(1);
        assertThat(multiPart.getFile("validfile")).hasSize(1);
        assertThat(multiPart.getFile("emptyfile1")).isEmpty();
        assertThat(multiPart.getFile("emptyfile2")).isEmpty();
        
        // Verify valid file content
        assertThat(multiPart.getFile("validfile")[0].getContent())
                .asInstanceOf(InstanceOfAssertFactories.FILE)
                .content()
                .isEqualTo("some valid content");
    }

    @Test
    public void emptyFileTemporaryFileCleanup() throws IOException {
        // Test that temporary files for empty files are properly cleaned up
        String content = 
            endline + "--" + boundary + endline +
            "Content-Disposition: form-data; name=\"emptyfile\"; filename=\"empty.txt\"" + endline +
            "Content-Type: text/plain" + endline +
            endline +
            // Empty file
            endline + "--" + boundary + "--";
        
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));
        
        // Count temp files before processing
        File[] tempFilesBefore = new File(tempDir).listFiles((dir, name) -> name.startsWith("upload_") && name.endsWith(".tmp"));
        int countBefore = tempFilesBefore != null ? tempFilesBefore.length : 0;
        
        // when
        multiPart.parse(mockRequest, tempDir);
        
        // then - should reject empty file and clean up temp file
        assertThat(multiPart.getErrors()).hasSize(1);
        assertThat(multiPart.uploadedFiles).isEmpty();
        
        // Verify that temporary files are cleaned up (may have implementation differences)
        // Some implementations create temp files first, others don't create any for empty uploads
        File[] tempFilesAfter = new File(tempDir).listFiles((dir, name) -> name.startsWith("upload_") && name.endsWith(".tmp"));
        int countAfter = tempFilesAfter != null ? tempFilesAfter.length : 0;
        
        // Allow for implementation differences - just ensure no new temp files remain
        assertThat(countAfter).isLessThanOrEqualTo(countBefore);
    }

    @Test
    public void maxSizeOfFilesRejectsSingleFileOverLimit() throws IOException {
        String content = formFile("file1", "test1.csv", "12345678901") +
                endline + "--" + boundary + "--";
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxSizeOfFiles("10");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getFile("file1")).isEmpty();
        assertThat(multiPart.getErrors())
                .map(LocalizedMessage::getTextKey)
                .containsExactly("struts.messages.upload.error.FileUploadSizeException");
    }

    @Test
    public void maxSizeOfFilesRejectsFileCrossingLimit() throws IOException {
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                endline + "--" + boundary + "--";
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxSizeOfFiles("10");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getFile("file1")).hasSize(1);
        assertThat(multiPart.getFile("file2")).isEmpty();
        assertThat(multiPart.getErrors())
                .map(LocalizedMessage::getTextKey)
                .containsExactly("struts.messages.upload.error.FileUploadSizeException");
    }

    @Test
    public void maxSizeOfFilesAcceptsFilesUpToLimit() throws IOException {
        String content = formFile("file1", "test1.csv", "12345") +
                formFile("file2", "test2.csv", "67890") +
                endline + "--" + boundary + "--";
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxSizeOfFiles("10");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors()).isEmpty();
        assertThat(multiPart.getFile("file1")).hasSize(1);
        assertThat(multiPart.getFile("file2")).hasSize(1);
    }

    @Test
    public void negativeMaxSizeOfFilesAllowsUploads() throws IOException {
        String content = formFile("file", "test.csv", "1,2,3") + endline + "--" + boundary + "--";
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxSizeOfFiles("-1");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors()).isEmpty();
        assertThat(multiPart.getFile("file")).hasSize(1);
    }

    @Test
    public void readFormFieldReadsWholeStream() throws IOException {
        InputStream input = new ByteArrayInputStream("test data for stream reading".getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();

        multiPart.readFormField(input, StandardCharsets.UTF_8, result, Long.MAX_VALUE);

        assertThat(result).hasToString("test data for stream reading");
    }

    @Test
    public void readFormFieldKeepsAtMostMaxLengthCharacters() throws IOException {
        InputStream input = new ByteArrayInputStream("A".repeat(100_000).getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();

        long length = multiPart.readFormField(input, StandardCharsets.UTF_8, result, 10L);

        assertThat(length).isEqualTo(100_000L);
        assertThat(result).hasSize(10);
    }

    @Test
    public void readFormFieldCountsCharactersNotBytes() throws IOException {
        InputStream input = new ByteArrayInputStream("ąęś".getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();

        long length = multiPart.readFormField(input, StandardCharsets.UTF_8, result, 3L);

        assertThat(length).isEqualTo(3L);
        assertThat(result).hasToString("ąęś");
    }

    @Test
    public void readFormFieldDecodesWithGivenCharset() throws IOException {
        Charset latin2 = Charset.forName("ISO-8859-2");
        InputStream input = new ByteArrayInputStream("zażółć".getBytes(latin2));
        StringBuilder result = new StringBuilder();

        assertThat(multiPart.readFormField(input, latin2, result, Long.MAX_VALUE)).isEqualTo(6L);
        assertThat(result).hasToString("zażółć");
    }

    @Test
    public void readFormFieldPropagatesStreamFailure() {
        InputStream faultyStream = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("Simulated stream failure");
            }
        };

        assertThatThrownBy(() -> multiPart.readFormField(faultyStream, StandardCharsets.UTF_8, new StringBuilder(), Long.MAX_VALUE))
                .isInstanceOf(IOException.class)
                .hasMessage("Simulated stream failure");
    }

    @Test
    public void readFormFieldHandlesEmptyStream() throws IOException {
        StringBuilder result = new StringBuilder();

        assertThat(multiPart.readFormField(new ByteArrayInputStream(new byte[0]), StandardCharsets.UTF_8, result, Long.MAX_VALUE)).isZero();
        assertThat(result).isEmpty();
    }

    @Test
    public void readFormFieldHandlesDataLargerThanBuffer() throws IOException {
        StringBuilder largeData = new StringBuilder();
        for (int i = 0; i < 2000; i++) {
            largeData.append("line").append(i).append("\n");
        }
        StringBuilder result = new StringBuilder();

        multiPart.readFormField(new ByteArrayInputStream(largeData.toString().getBytes(StandardCharsets.UTF_8)),
                StandardCharsets.UTF_8, result, Long.MAX_VALUE);

        assertThat(result).hasToString(largeData.toString());
    }

    @Test
    public void negativeMaxStringLengthDisablesTheLimit() throws IOException {
        mockRequest.setContent((formField("longText", "very long text") + endline + "--" + boundary + "--")
                .getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxStringLength("-1");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors()).isEmpty();
        assertThat(multiPart.getParameterValues("longText")).containsExactly("very long text");
    }

    @Test
    public void fieldAtMaxStringLengthIsAccepted() throws IOException {
        mockRequest.setContent((formField("text", "0123456789") + endline + "--" + boundary + "--")
                .getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxStringLength("10");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors()).isEmpty();
        assertThat(multiPart.getParameterValues("text")).containsExactly("0123456789");
    }

    @Test
    public void maxStringLengthReportsActualLengthOfLargeField() throws IOException {
        String content = formField("longText", "x".repeat(100_000)) +
                endline + "--" + boundary + "--";
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxStringLength("10");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getParameterValues("longText")).isNull();
        assertThat(multiPart.getErrors()).singleElement()
                .satisfies(error -> assertThat(error.getArgs()).containsExactly("longText", 10L, 100_000L));
    }

    @Test
    public void rejectedFieldIsAbsent() throws IOException {
        mockRequest.setContent((formField("longText", "very long text") + endline + "--" + boundary + "--")
                .getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxStringLength("10");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getParameterValues("longText")).isNull();
    }

    @Test
    public void rejectedValueDoesNotDropOtherValuesOfSameField() throws IOException {
        mockRequest.setContent((formField("multi", "very long text") + formField("multi", "short")
                + endline + "--" + boundary + "--").getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxStringLength("10");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getParameterValues("multi")).containsExactly("short");
    }

    @Test
    public void emptyFieldIsBoundAsEmptyString() throws IOException {
        mockRequest.setContent((formField("empty", "") + endline + "--" + boundary + "--")
                .getBytes(StandardCharsets.UTF_8));

        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getParameterValues("empty")).containsExactly("");
    }

    @Test
    public void maxStringLengthCountsCharactersNotBytes() throws IOException {
        mockRequest.setContent((formField("text", "ąęś") + endline + "--" + boundary + "--")
                .getBytes(StandardCharsets.UTF_8));

        multiPart.setMaxStringLength("3");
        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getErrors()).isEmpty();
        assertThat(multiPart.getParameterValues("text")).containsExactly("ąęś");
    }

    @Test
    public void fieldIsDecodedWithRequestEncoding() throws IOException {
        Charset latin2 = Charset.forName("ISO-8859-2");
        mockRequest.setCharacterEncoding(latin2.name());
        mockRequest.setContent((formField("text", "zażółć") + endline + "--" + boundary + "--").getBytes(latin2));

        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getParameterValues("text")).containsExactly("zażółć");
    }

    @Test
    public void fieldFallsBackToDefaultEncoding() throws IOException {
        Charset latin2 = Charset.forName("ISO-8859-2");
        mockRequest.setCharacterEncoding((String) null);
        multiPart.setDefaultEncoding(latin2.name());
        mockRequest.setContent((formField("text", "zażółć") + endline + "--" + boundary + "--").getBytes(latin2));

        multiPart.parse(mockRequest, tempDir);

        assertThat(multiPart.getParameterValues("text")).containsExactly("zażółć");
    }

    @Test
    public void truncatedUploadLeavesNoTemporaryFiles() throws IOException {
        // given - a file part that is cut off before its closing boundary, e.g. the client went away
        File freshSaveDir = Files.createTempDirectory("struts-partial-upload-test").toFile();
        String content = formFile("file1", "test1.csv", "1,2,3,4".repeat(1000));
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        // when
        multiPart.setBufferSize("1"); // always write files into disk
        multiPart.parse(mockRequest, freshSaveDir.getAbsolutePath());
        multiPart.cleanUp();

        // then - the failure is reported and the half-written file is not left behind
        assertThat(multiPart.getErrors()).isNotEmpty();
        assertThat(freshSaveDir).isEmptyDirectory();
        Files.delete(freshSaveDir.toPath());
    }

    @Test
    public void unexpectedExceptionLeavesNoTemporaryFilesFromEarlierParts() throws IOException {
        // given - two valid files followed by a part whose file name is rejected with an unchecked exception
        File freshSaveDir = Files.createTempDirectory("struts-invalid-name-test").toFile();
        String content = formFile("file1", "test1.csv", "1,2,3,4") +
                formFile("file2", "test2.csv", "5,6,7,8") +
                formFile("file3", "bad\0name.csv", "9,10,11,12") +
                endline + "--" + boundary + "--";
        mockRequest.setContent(content.getBytes(StandardCharsets.UTF_8));

        // when - the exception escapes parse(), so no request wrapper exists to call cleanUp() later
        multiPart.setBufferSize("1"); // always write files into disk
        assertThatThrownBy(() -> multiPart.parse(mockRequest, freshSaveDir.getAbsolutePath()))
                .isInstanceOf(InvalidPathException.class);

        // then
        assertThat(freshSaveDir).isEmptyDirectory();
        Files.delete(freshSaveDir.toPath());
    }

    protected String formFile(String fieldName, String filename, String content) {
        return endline +
                "--" + boundary + endline +
                "Content-Disposition: form-data; name=\"" + fieldName + "\"; filename=\"" + filename + "\"" +
                endline +
                "Content-Type: text/csv" +
                endline +
                endline +
                content;
    }

    protected String formField(String fieldName, String content) {
        return endline +
                "--" + boundary + endline +
                "Content-Disposition: form-data; name=\"" + fieldName + "\"" +
                endline +
                endline +
                content;
    }
}
