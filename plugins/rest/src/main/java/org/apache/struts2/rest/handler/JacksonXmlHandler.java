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
package org.apache.struts2.rest.handler;

import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.dataformat.xml.JacksonXmlModule;
import com.fasterxml.jackson.dataformat.xml.XmlFactory;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.struts2.ActionInvocation;
import org.apache.struts2.inject.Inject;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.rest.RestConstants;
import org.apache.struts2.rest.handler.jackson.ParameterAuthorizingModule;
import org.apache.struts2.rest.handler.jackson.StrutsBoundedBigDecimalDeserializer;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;

/**
 * Handles XML content using Jackson
 */
public class JacksonXmlHandler implements AuthorizationAwareContentTypeHandler {

    private static final Logger LOG = LogManager.getLogger(JacksonXmlHandler.class);

    private static final String DEFAULT_CONTENT_TYPE = "application/xml";
    private final XmlMapper mapper;
    private final ParameterAuthorizingModule parameterAuthorizingModule = new ParameterAuthorizingModule();

    public JacksonXmlHandler() {
        // Deserializer modifiers run in reverse registration order; Jackson XML's must see Jackson's
        // own bean deserializer, so it is registered after the authorizing module.
        mapper = new XmlMapper(new XmlFactory(), null);
        mapper.registerModule(parameterAuthorizingModule);
        mapper.registerModule(new JacksonXmlModule());
        mapper.registerModule(StrutsBoundedBigDecimalDeserializer.module());
    }

    @Override
    public void toObject(ActionInvocation invocation, Reader in, Object target) throws IOException {
        LOG.debug("Converting input into an object of: {}", target.getClass().getName());
        ObjectReader or = mapper.readerForUpdating(target);
        try {
            or.readValue(in);
        } finally {
            parameterAuthorizingModule.clearAuthorizationContext();
        }
    }

    @Override
    public String fromObject(ActionInvocation invocation, Object obj, String resultCode, Writer stream) throws IOException {
        if (obj == null) {
            return null;
        }
        LOG.debug("Converting an object of {} into string", obj.getClass().getName());
        mapper.writeValue(stream, obj);
        return null;
    }

    @Override
    public String getContentType() {
        return DEFAULT_CONTENT_TYPE;
    }

    @Override
    public String getExtension() {
        return "xml";
    }

    @Inject(value = RestConstants.REST_ANY_SETTER_REQUIRE_ANNOTATIONS, required = false)
    public void setAnySetterRequireAnnotations(String value) {
        parameterAuthorizingModule.setRequireAnySetterAnnotations(BooleanUtils.toBoolean(value));
    }

}
