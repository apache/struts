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
package org.apache.struts2.interceptor.parameter;

import com.opensymphony.xwork2.ActionContext;
import com.opensymphony.xwork2.XWorkTestCase;
import com.opensymphony.xwork2.conversion.impl.ConversionData;
import com.opensymphony.xwork2.util.ValueStack;
import com.opensymphony.xwork2.util.ValueStackFactory;
import org.apache.struts2.StrutsConstants;
import org.apache.struts2.dispatcher.HttpParameters;
import org.apache.struts2.util.BigDecimalBounds;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class ParametersInterceptorBigDecimalBoundTest extends XWorkTestCase {

    private AmountAction action;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        loadButSet(Collections.singletonMap(StrutsConstants.STRUTS_PARAMETERS_REQUIRE_ANNOTATIONS, "true"));
        action = new AmountAction();
    }

    public void testOverLimitAmountIsConversionErrorAndLeftUnset() {
        apply(amountAndName("1E100000"));

        assertThat(action.getAmount()).isNull();
        assertThat(action.getName()).isEqualTo("bound");
        assertThat(conversionErrors()).containsKey("amount");
    }

    public void testOverLimitCollectionElementIsNotBound() {
        apply(Collections.singletonMap("amounts", new String[]{"1E100000"}));

        if (action.getAmounts() != null) {
            assertThat(action.getAmounts())
                    .noneMatch(value -> value != null
                            && BigDecimalBounds.integerDigits(value) > BigDecimalBounds.MAX_INTEGER_DIGITS);
        }
        assertThat(conversionErrors()).isNotEmpty();
    }

    public void testOrdinaryAmountBinds() {
        apply(Collections.singletonMap("amount", new String[]{"12.50"}));

        assertThat(action.getAmount()).isEqualTo(new BigDecimal("12.50"));
        assertThat(conversionErrors()).isEmpty();
    }

    public void testLargeNegativeExponentIsConversionErrorAndLeftUnset() {
        apply(amountAndName("1E-100000"));

        assertThat(action.getAmount()).isNull();
        assertThat(action.getName()).isEqualTo("bound");
        assertThat(conversionErrors()).containsKey("amount");
    }

    private static Map<String, Object> amountAndName(String amount) {
        Map<String, Object> params = new HashMap<>();
        params.put("amount", new String[]{amount});
        params.put("name", new String[]{"bound"});
        return params;
    }

    private void apply(Map<String, Object> params) {
        ParametersInterceptor interceptor = new ParametersInterceptor();
        container.inject(interceptor);

        ValueStack stack = container.getInstance(ValueStackFactory.class).createValueStack();
        stack.push(action);
        ActionContext.of(stack.getContext()).withContainer(container).withValueStack(stack).bind();

        interceptor.applyParameters(action, stack, HttpParameters.create(params).build());
    }

    private Map<String, ConversionData> conversionErrors() {
        return ActionContext.getContext().getConversionErrors();
    }

    public static class AmountAction {
        private BigDecimal amount;
        private List<BigDecimal> amounts;
        private String name;

        public BigDecimal getAmount() {
            return amount;
        }

        @StrutsParameter
        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }

        public List<BigDecimal> getAmounts() {
            return amounts;
        }

        @StrutsParameter
        public void setAmounts(List<BigDecimal> amounts) {
            this.amounts = amounts;
        }

        public String getName() {
            return name;
        }

        @StrutsParameter
        public void setName(String name) {
            this.name = name;
        }
    }
}
