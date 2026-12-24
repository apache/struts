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
package org.apache.struts2.views.jasperreports7;

import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import org.apache.struts2.ActionContext;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.junit.StrutsTestCase;
import org.apache.struts2.mock.MockActionInvocation;
import org.apache.struts2.security.NotExcludedAcceptedPatternsChecker;
import org.apache.struts2.util.ClassLoaderUtil;
import org.apache.struts2.util.ValueStack;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.easymock.EasyMock.createMock;
import static org.easymock.EasyMock.expectLastCall;
import static org.easymock.EasyMock.replay;
import static org.easymock.EasyMock.verify;

public class JasperReport7ResultTest extends StrutsTestCase {

    private MockActionInvocation invocation;
    private ValueStack stack;
    private JasperReport7Result result;

    public void testConnClose() throws Exception {
        // given
        Connection connection = createMock(Connection.class);
        final Boolean[] closed = {Boolean.FALSE};
        connection.close();
        expectLastCall().andAnswer(() -> {
            closed[0] = true;
            return null;
        });
        replay(connection);

        stack.push(connection);
        result.setConnection("top");
        assertFalse(closed[0]);

        // when
        result.execute(this.invocation);

        // then
        verify(connection);
        assertTrue(closed[0]);
    }

    public void testDataSourceNotAccepted() throws Exception {
        // given
        stack.push(new Object() {
            public String getDatasourceName() {
                return "getDatasource()";
            }

            public List<Map<String, String>> getDatasource() {
                return JR_MAP_ARRAY_DATA_SOURCE;
            }
        });
        result.setDataSource("${datasourceName}");

        try {
            result.execute(this.invocation);
        } catch (ServletException e) {
            assertEquals("Unaccepted dataSource expression [getDatasource()]", e.getMessage());
        }

        // verify that above test has really effect
        result.setNotExcludedAcceptedPatterns(NO_EXCLUSION_ACCEPT_ALL_PATTERNS_CHECKER);

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/xml");
        assertThat(response.getContentAsString()).contains("Hello Foo Bar!");
    }

    public void testDataSourceAccepted() throws Exception {
        // given
        stack.push(new Object() {
            public String getDatasourceName() {
                return "datasource";
            }

            public List<Map<String, String>> getDatasource() {
                return JR_MAP_ARRAY_DATA_SOURCE;
            }
        });
        result.setDataSource("${datasourceName}");

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/xml");
        assertTrue(response.getContentAsString().contains("Hello Foo Bar!"));
    }

    public void testDataSourceExpressionAccepted() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'Qux', 'lastName':'Quux'}}");

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/xml");
        assertThat(response.getContentAsString()).contains("Hello Qux Quux!");
    }

    public void testReportParametersNotAccepted() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");

        stack.push(new Object() {
            public String getReportParametersName() {
                return "getReportParameters()";
            }

            public Map<String, String> getReportParameters() {
                return new HashMap<>() {{
                    put("title", "Baz");
                }};
            }
        });

        result.setReportParameters("${reportParametersName}");

        // when
        result.execute(this.invocation);
        assertTrue(response.getContentAsString().contains("null Report"));

        // verify that above test has really effect
        response.setCommitted(false);
        response.reset();
        result.setNotExcludedAcceptedPatterns(NO_EXCLUSION_ACCEPT_ALL_PATTERNS_CHECKER);

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/xml");
        assertTrue(response.getContentAsString().contains("Baz Report"));
    }

    public void testReportParametersAccepted() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");

        stack.push(new Object() {
            public String getReportParametersName() {
                return "reportParameters";
            }

            public Map<String, String> getReportParameters() {
                return new HashMap<>() {{
                    put("title", "Baz");
                }};
            }
        });

        result.setReportParameters("${reportParametersName}");

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/xml");
        assertThat(response.getContentAsString()).contains("Baz Report");
    }

    public void testExplicitNullParameterIsNotShadowedByValueStack() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        stack.push(new Object() {
            public String getTitle() {
                return "Shadow";
            }

            public Map<String, Object> getReportParameters() {
                Map<String, Object> params = new HashMap<>();
                params.put("title", null);
                return params;
            }
        });
        result.setReportParameters("reportParameters");

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentAsString()).contains("null Report");
    }

    public void testFillFromReportParametersWithoutDataSourceOrConnection() throws Exception {
        // given
        stack.push(new Object() {
            public Map<String, Object> getReportParameters() {
                return Map.of("CSV_INPUT_STREAM",
                        new ByteArrayInputStream("Foo,Bar\n".getBytes(StandardCharsets.UTF_8)));
            }
        });
        result.setReportParameters("reportParameters");
        compileAndUseReport("csv.jrxml");

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/xml");
        assertThat(response.getContentAsString()).contains("Hello Foo Bar!");
    }

    public void testExportToXml() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setReportParameters("#{'title':'Qux'}");
        result.setFormat(JasperReport7Constants.FORMAT_XML);

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/xml");
        assertThat(response.getContentAsString()).contains("Qux Report");
    }

    public void testExportToCsv() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setReportParameters("#{'title':'Qux'}");
        result.setFormat(JasperReport7Constants.FORMAT_CSV);

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/csv");
        assertThat(response.getContentAsString()).contains("Qux Report");
    }

    public void testCsvRecordsAreSeparatedByNewlines() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'Foo', 'lastName':'Bar'}, #{'firstName':'Baz', 'lastName':'Qux'}}");
        result.setReportParameters("#{'title':'Qux'}");
        result.setFormat(JasperReport7Constants.FORMAT_CSV);
        invocation.setAction(new JasperReport7Aware() {
            @Override
            public String getCsvDelimiter(ActionInvocation invocation) {
                return ";";
            }
        });

        // when
        result.execute(this.invocation);

        // then
        String csv = response.getContentAsString();
        assertThat(csv).doesNotContain("Qux Report;Hello");
        assertThat(csv.lines()).containsExactly("Qux Report", "Hello Foo Bar!", "Hello Baz Qux!");
    }

    public void testFormatLookupIsCaseInsensitive() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setReportParameters("#{'title':'Qux'}");
        result.setFormat("CSV");

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/csv");
        assertThat(response.getContentAsString()).contains("Qux Report");
    }

    public void testExportWritesNothingAfterClosingTheResponseStream() throws Exception {
        for (String format : List.of(JasperReport7Constants.FORMAT_PDF, JasperReport7Constants.FORMAT_CSV,
                JasperReport7Constants.FORMAT_HTML, JasperReport7Constants.FORMAT_RTF,
                JasperReport7Constants.FORMAT_XML, JasperReport7Constants.FORMAT_XLSX)) {
            // given
            response.setCommitted(false);
            response.reset();
            ActionContext.getContext().withServletResponse(new StrictCloseResponse(response));
            result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
            result.setReportParameters("#{'title':'Qux'}");
            result.setFormat(format);

            // when
            result.execute(this.invocation);

            // then
            assertThat(response.getContentAsByteArray()).as(format).isNotEmpty();
        }
    }

    public void testExportToRtf() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setReportParameters("#{'title':'Qux'}");
        result.setFormat(JasperReport7Constants.FORMAT_RTF);

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("application/rtf");
        assertThat(response.getContentAsString()).contains("Qux Report");
    }

    public void testExportToPdf() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setReportParameters("#{'title':'Qux'}");
        result.setFormat(JasperReport7Constants.FORMAT_PDF);

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("application/pdf");
        assertThat(response.getContentAsByteArray()).hasSizeGreaterThan(0);
    }

    public void testExportToHtml() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setReportParameters("#{'title':'Qux'}");
        result.setFormat(JasperReport7Constants.FORMAT_HTML);

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("text/html");
        assertThat(response.getContentAsString()).contains("Qux Report");
    }

    public void testExportToXlsx() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setReportParameters("#{'title':'Qux'}");
        result.setFormat(JasperReport7Constants.FORMAT_XLSX);

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getContentType()).isEqualTo("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(response.getContentAsByteArray()).hasSizeGreaterThan(0);
    }

    public void testDocumentNameIsQuotedInContentDisposition() throws Exception {
        // given
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        stack.push(new Object() {
            public String getReportName() {
                return "sales \"Q1\"; 2026\tdraft";
            }
        });
        result.setDocumentName("${reportName}");

        // when
        result.execute(this.invocation);

        // then
        assertThat(response.getHeader("Content-disposition"))
                .isEqualTo("inline; filename=\"sales \\\"Q1\\\"; 2026draft.xml\"");
    }

    public void testDocumentNameIsEvaluatedFromConfigurationOnEachExecution() throws Exception {
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setDocumentName("${reportName}");

        stack.set("reportName", "first");
        MockHttpServletResponse firstResponse = executeWithNewResponse();
        stack.set("reportName", "second");
        MockHttpServletResponse secondResponse = executeWithNewResponse();

        assertEquals("inline; filename=\"first.xml\"", firstResponse.getHeader("Content-disposition"));
        assertEquals("inline; filename=\"second.xml\"", secondResponse.getHeader("Content-disposition"));
    }

    public void testContentDispositionIsEvaluatedFromConfigurationOnEachExecution() throws Exception {
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setContentDisposition("${disposition}");

        stack.set("disposition", "inline");
        MockHttpServletResponse firstResponse = executeWithNewResponse();
        stack.set("disposition", "attachment");
        MockHttpServletResponse secondResponse = executeWithNewResponse();

        assertEquals("inline", firstResponse.getHeader("Content-disposition"));
        assertEquals("attachment", secondResponse.getHeader("Content-disposition"));
    }

    public void testFormatIsEvaluatedFromConfigurationOnEachExecution() throws Exception {
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setFormat("${reportFormat}");

        stack.set("reportFormat", JasperReport7Constants.FORMAT_XML);
        MockHttpServletResponse firstResponse = executeWithNewResponse();
        stack.set("reportFormat", JasperReport7Constants.FORMAT_CSV);
        MockHttpServletResponse secondResponse = executeWithNewResponse();

        assertEquals("text/xml", firstResponse.getContentType());
        assertEquals("text/csv", secondResponse.getContentType());
    }

    public void testTimeZoneIsEvaluatedFromConfigurationOnEachExecution() throws Exception {
        List<TimeZone> timeZones = new ArrayList<>();
        result = new JasperReport7Result() {
            @Override
            protected void applyTimeZone(ActionInvocation invocation, Map<String, Object> parameters) {
                super.applyTimeZone(invocation, parameters);
                timeZones.add((TimeZone) parameters.get(JRParameter.REPORT_TIME_ZONE));
            }
        };
        container.inject(result);
        compileAndUseReport("simple.jrxml");
        result.setFormat(JasperReport7Constants.FORMAT_XML);
        result.setDataSource("{#{'firstName':'ignore', 'lastName':'ignore'}}");
        result.setTimeZone("${reportTimeZone}");

        stack.set("reportTimeZone", "Europe/Warsaw");
        executeWithNewResponse();
        stack.set("reportTimeZone", "America/New_York");
        executeWithNewResponse();

        assertThat(timeZones).extracting(TimeZone::getID).containsExactly("Europe/Warsaw", "America/New_York");
    }

    public void testReportReadsPropertyValuesWhenStackHasOverrides() throws Exception {
        stack.push(new Object() {
            public List<Map<String, String>> getDatasource() {
                return JR_MAP_ARRAY_DATA_SOURCE;
            }

            public Map<String, Object> getReportParams() {
                return new HashMap<>();
            }

            public Connection getConn() {
                return null;
            }
        });
        Map<Object, Object> overrides = new HashMap<>();
        overrides.put("datasource", "\"submitted text\"");
        overrides.put("reportParams", "\"submitted text\"");
        overrides.put("conn", "\"submitted text\"");
        overrides.put("firstName", "\"submitted text\"");
        overrides.put("lastName", "\"submitted text\"");
        stack.setExprOverrides(overrides);

        result.setDataSource("datasource");
        result.setReportParameters("reportParams");
        result.setConnection("conn");
        result.execute(this.invocation);

        assertThat(response.getContentAsString()).contains("Hello Foo Bar!");
        assertEquals(overrides, stack.getExprOverrides());
    }

    private MockHttpServletResponse executeWithNewResponse() throws Exception {
        MockHttpServletResponse newResponse = new MockHttpServletResponse();
        ActionContext.getContext().withServletResponse(newResponse);
        result.execute(this.invocation);
        return newResponse;
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        this.request.setRequestURI("http://someuri");
        ActionContext context = ActionContext.getContext()
                .withServletResponse(this.response)
                .withServletRequest(this.request)
                .withServletContext(this.servletContext);
        this.stack = context.getValueStack();

        this.invocation = new MockActionInvocation();
        this.invocation.setInvocationContext(context);
        this.invocation.setStack(this.stack);

        result = new JasperReport7Result();
        container.inject(result);
        compileAndUseReport("simple.jrxml");
        result.setFormat(JasperReport7Constants.FORMAT_XML);
    }

    private void compileAndUseReport(String jrxml) throws Exception {
        String resource = "org/apache/struts2/views/jasperreports7/" + jrxml;
        URL url = ClassLoaderUtil.getResource(resource, this.getClass());
        JasperCompileManager.compileReportToFile(url.getFile(), url.getFile() + ".jasper");
        result.setLocation(resource + ".jasper");
    }

    /**
     * Behaves like a servlet container: once the output stream is closed, further writes are lost.
     */
    private static class StrictCloseResponse extends HttpServletResponseWrapper {

        private ServletOutputStream stream;

        StrictCloseResponse(HttpServletResponse response) {
            super(response);
        }

        @Override
        public ServletOutputStream getOutputStream() throws IOException {
            if (stream == null) {
                ServletOutputStream delegate = super.getOutputStream();
                stream = new ServletOutputStream() {
                    private boolean closed;

                    @Override
                    public void write(int b) throws IOException {
                        if (closed) {
                            throw new IOException("Stream closed");
                        }
                        delegate.write(b);
                    }

                    @Override
                    public void close() throws IOException {
                        closed = true;
                        delegate.close();
                    }

                    @Override
                    public boolean isReady() {
                        return delegate.isReady();
                    }

                    @Override
                    public void setWriteListener(WriteListener writeListener) {
                        delegate.setWriteListener(writeListener);
                    }
                };
            }
            return stream;
        }
    }

    private static final List<Map<String, String>> JR_MAP_ARRAY_DATA_SOURCE = Stream.<Map<String, String>>of(
            new HashMap<>() {{
                put("firstName", "Foo");
                put("lastName", "Bar");
            }}
    ).toList();

    private static final NotExcludedAcceptedPatternsChecker NO_EXCLUSION_ACCEPT_ALL_PATTERNS_CHECKER
            = new NotExcludedAcceptedPatternsChecker() {
        @Override
        public IsAllowed isAllowed(String value) {
            return IsAllowed.yes("*");
        }

        @Override
        public IsAccepted isAccepted(String value) {
            return null;
        }

        @Override
        public void setAcceptedPatterns(String commaDelimitedPatterns) {

        }

        @Override
        public void setAcceptedPatterns(String[] patterns) {

        }

        @Override
        public void setAcceptedPatterns(Set<String> patterns) {

        }

        @Override
        public Set<Pattern> getAcceptedPatterns() {
            return null;
        }

        @Override
        public IsExcluded isExcluded(String value) {
            return null;
        }

        @Override
        public void setExcludedPatterns(String commaDelimitedPatterns) {

        }

        @Override
        public void setExcludedPatterns(String[] patterns) {

        }

        @Override
        public void setExcludedPatterns(Set<String> patterns) {

        }

        @Override
        public Set<Pattern> getExcludedPatterns() {
            return null;
        }
    };
}
