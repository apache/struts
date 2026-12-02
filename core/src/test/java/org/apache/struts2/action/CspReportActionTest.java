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
package org.apache.struts2.action;

import com.opensymphony.xwork2.XWorkTestCase;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.interceptor.csp.CspSettings;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicLong;

public class CspReportActionTest extends XWorkTestCase {
  public void testWhenMethodNotPost_thenReportNotProcessed() {
    for (HttpMethod method : HttpMethod.values()) {
      TestCspReportAction cspReportAction = new TestCspReportAction();

      // only expect a report if the method is post
      int expectedReports = method == HttpMethod.POST ? 1 : 0;

      MockHttpServletRequest request = new MockHttpServletRequest(method.toString(), "/requestUri");
      request.setContent("someSampleContent".getBytes());
      request.setContentType(CspSettings.CSP_REPORT_TYPE);

      cspReportAction.withServletRequest(request);

      assertEquals(
          "Unexpected behaviour with method " + method,
          expectedReports,
          cspReportAction.actualNumberOfReports
      );

      assertCorrectResponseStatusCode(cspReportAction);
    }
  }

  public void testWhenNoContentLength_thenReportNotProcessed() {
    TestCspReportAction cspReportAction = new TestCspReportAction();
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/requestUri");
    request.setContentType(CspSettings.CSP_REPORT_TYPE);

    cspReportAction.withServletRequest(request);

    assertEquals(
        "Report request with empty body should not be processed",
        0,
        cspReportAction.actualNumberOfReports
    );

    assertCorrectResponseStatusCode(cspReportAction);
  }

  public void testWhenContentTypeNotCsp_thenReportNotProcessed() {
    TestCspReportAction cspReportAction = new TestCspReportAction();
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/requestUri");
    request.setContent("someSampleContent".getBytes());
    request.setContentType("application/json");

    cspReportAction.withServletRequest(request);

    assertEquals(
        "Report request with wrong content type should not be processed",
        0,
        cspReportAction.actualNumberOfReports
    );

    assertCorrectResponseStatusCode(cspReportAction);
  }

  public void testWhenValidReportRequest_thenReportProcessed() {
    TestCspReportAction cspReportAction = new TestCspReportAction();
    String sampleReport = "someSampleContent";

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/requestUri");
    request.setContent(sampleReport.getBytes());
    request.setContentType(CspSettings.CSP_REPORT_TYPE);

    cspReportAction.withServletRequest(request);

    assertEquals(
        "Valid report request was not processed",
        1,
        cspReportAction.actualNumberOfReports
    );

    assertEquals(
        "Processed report body did not match",
        sampleReport,
        cspReportAction.actualReport
    );

    assertCorrectResponseStatusCode(cspReportAction);
  }

  public void testReportWithinConfiguredLimitIsProcessed() {
    TestCspReportAction action = new TestCspReportAction();
    action.setMaxReportSize("8");

    String sampleReport = "12345678";
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/requestUri");
    request.setContent(sampleReport.getBytes());
    request.setContentType(CspSettings.CSP_REPORT_TYPE);

    action.withServletRequest(request);

    assertEquals(1, action.actualNumberOfReports);
    assertEquals(sampleReport, action.actualReport);
  }

  public void testReportAboveConfiguredLimitIsDiscarded() {
    TestCspReportAction action = new TestCspReportAction();
    action.setMaxReportSize("8");

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/requestUri");
    request.setContent("123456789".getBytes());
    request.setContentType(CspSettings.CSP_REPORT_TYPE);

    action.withServletRequest(request);

    assertEquals("Oversized report must not be processed", 0, action.actualNumberOfReports);
  }
  public void testLargeReportIsDiscardedWithoutReadingEntireBody() {
    TestCspReportAction action = new TestCspReportAction();
    AtomicLong consumed = new AtomicLong();

    MockHttpServletRequest request = requestOfSize(64L * 1024 * 1024, consumed);

    action.withServletRequest(request);

    assertEquals("Large report must not be processed", 0, action.actualNumberOfReports);
    assertTrue("Reader consumed too many characters: " + consumed.get(),
        consumed.get() <= CspReportAction.DEFAULT_MAX_REPORT_SIZE + READ_AHEAD_ALLOWANCE);
  }
  public void testCustomReportLimitIsRespected() {
    TestCspReportAction action = new TestCspReportAction();
    action.setMaxReportSize("1024");
    AtomicLong consumed = new AtomicLong();

    MockHttpServletRequest request = requestOfSize(64L * 1024 * 1024, consumed);

    action.withServletRequest(request);

    assertEquals("Report above custom limit must not be processed", 0, action.actualNumberOfReports);
    assertTrue("Reader consumed too many characters: " + consumed.get(),
        consumed.get() <= 1024 + READ_AHEAD_ALLOWANCE);
  }

  public void testReportAtCustomLimitIsProcessed() {
    TestCspReportAction action = new TestCspReportAction();
    action.setMaxReportSize("1024");

    String sampleReport = "a".repeat(1024);
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/requestUri");
    request.setContent(sampleReport.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    request.setContentType(CspSettings.CSP_REPORT_TYPE);

    action.withServletRequest(request);

    assertEquals(1, action.actualNumberOfReports);
    assertEquals(sampleReport, action.actualReport);
  }

  public void testDefaultReportSizePropertyIsConfigured() throws IOException {
    Properties properties = new Properties();

    try (InputStream input = getClass().getClassLoader()
            .getResourceAsStream("org/apache/struts2/default.properties")) {
      assertNotNull("default.properties must be available", input);
      properties.load(input);
    }

    assertEquals(
        String.valueOf(CspReportAction.DEFAULT_MAX_REPORT_SIZE),
        properties.getProperty(StrutsConstants.STRUTS_CSP_REPORT_MAX_SIZE)
    );
  }



  public void testInvalidReportSizeValuesKeepDefaultLimit() {
    String[] invalidValues = {"", "  ", "not-a-number", "0", "-1", "2147483647"};

    for (String invalidValue : invalidValues) {
      TestCspReportAction action = new TestCspReportAction();
      action.setMaxReportSize(invalidValue);
      AtomicLong consumed = new AtomicLong();

      MockHttpServletRequest request = requestOfSize(64L * 1024 * 1024, consumed);
      action.withServletRequest(request);

      assertEquals("Invalid value must not allow report processing: " + invalidValue,
          0, action.actualNumberOfReports);
      assertTrue("Invalid value must retain the default read limit: " + invalidValue,
          consumed.get() <= CspReportAction.DEFAULT_MAX_REPORT_SIZE + READ_AHEAD_ALLOWANCE);
    }
  }
  private static final long READ_AHEAD_ALLOWANCE = 8192L;

  private static final class CountingReader extends Reader {
    private final long total;
    private final AtomicLong consumed;
    private long produced;

    CountingReader(long total, AtomicLong consumed) {
      this.total = total;
      this.consumed = consumed;
    }

    @Override
    public int read(char[] cbuf, int off, int len) {
      if (produced >= total) {
        return -1;
      }

      int count = (int) Math.min(len, total - produced);
      for (int i = 0; i < count; i++) {
        cbuf[off + i] = 'a';
      }

      produced += count;
      consumed.addAndGet(count);
      return count;
    }

    @Override
    public void close() {
      // Characters are generated on demand; nothing needs to be released.
    }
  }

  private MockHttpServletRequest requestOfSize(long size, AtomicLong consumed) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/csp-reports") {
      @Override
      public int getContentLength() {
        return (int) Math.min(size, Integer.MAX_VALUE);
      }

      @Override
      public BufferedReader getReader() {
        return new BufferedReader(new CountingReader(size, consumed));
      }
    };

    request.setContentType(CspSettings.CSP_REPORT_TYPE);
    return request;
  }
  private void assertCorrectResponseStatusCode(TestCspReportAction cspReportAction) {
    MockHttpServletResponse response = new MockHttpServletResponse();
    cspReportAction.withServletResponse(response);

    assertEquals(
        "Unexpected response status code: " + response.getStatus(),
        204,
        response.getStatus()
    );
  }

  static class TestCspReportAction extends CspReportAction {
    int actualNumberOfReports;
    String actualReport;

    @Override
    void processReport(String jsonCspReport) {
      actualNumberOfReports++;
      actualReport = jsonCspReport;
    }
  }
}
