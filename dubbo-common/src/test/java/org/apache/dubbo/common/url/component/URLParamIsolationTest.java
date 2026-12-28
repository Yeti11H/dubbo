/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.dubbo.common.url.component;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Verifies that deriving a new {@link URLParam} from an existing one never mutates the original.
 *
 * <p>{@code URLParam} is treated as immutable: every {@code addParameter} / {@code removeParameters} call is
 * expected to return a new instance and leave the receiver untouched. That contract is broken for method-level
 * parameters, because the nested {@code Map<String, String>} of each method parameter is shared between the
 * original and the derived instance instead of being copied.
 */
class URLParamIsolationTest {

    /**
     * The method parameter map is keyed by parameter name first and method name second, so
     * {@code sayHello.timeout=100} is stored as {@code {"timeout": {"sayHello": "100"}}}.
     */
    private static URLParam urlWithMethodParameter() {
        return URLParam.parse("methods=sayHello,sayHi&sayHello.timeout=100&sayHi.retries=2");
    }

    @Test
    void testAddMethodParameterDoesNotMutateOriginal() {
        URLParam original = urlWithMethodParameter();

        URLParam derived = original.addParameter("sayHello.timeout", "999");

        Assertions.assertEquals("999", derived.getMethodParameter("sayHello", "timeout"));
        Assertions.assertEquals(
                "100",
                original.getMethodParameter("sayHello", "timeout"),
                "deriving a URLParam must not change the method parameter of the original URL");
    }

    @Test
    void testAddDifferentMethodParameterDoesNotMutateOriginal() {
        URLParam original = urlWithMethodParameter();

        URLParam derived = original.addParameter("sayHello.retries", "5");

        Assertions.assertEquals("5", derived.getMethodParameter("sayHello", "retries"));
        Assertions.assertEquals(
                "100",
                original.getMethodParameter("sayHello", "timeout"),
                "deriving a URLParam must not change the method parameter of the original URL");
        Assertions.assertNull(
                original.getMethodParameter("sayHello", "retries"),
                "deriving a URLParam must not add a method parameter to the original URL");
    }

    @Test
    void testRemoveMethodParameterDoesNotMutateOriginal() {
        URLParam original = urlWithMethodParameter();

        URLParam derived = original.removeParameters("sayHello.timeout");

        Assertions.assertNull(derived.getMethodParameter("sayHello", "timeout"));
        Assertions.assertEquals(
                "100",
                original.getMethodParameter("sayHello", "timeout"),
                "deriving a URLParam must not remove the method parameter of the original URL");
    }

    /**
     * The flat parameter view and the method parameter view must stay consistent: removing a method parameter
     * from a derived URLParam must not make the original URL report a different value for the same key.
     */
    @Test
    void testMethodParameterAndFlatParameterStayConsistent() {
        URLParam original = urlWithMethodParameter();
        Assertions.assertEquals("100", original.getParameter("sayHello.timeout"));

        URLParam derived = original.removeParameters("sayHello.timeout");

        Assertions.assertEquals("100", original.getParameter("sayHello.timeout"));
        Assertions.assertEquals(
                "100",
                original.getMethodParameter("sayHello", "timeout"),
                "getParameter and getMethodParameter must not disagree on the original URL");
        Assertions.assertNull(derived.getMethodParameter("sayHello", "timeout"));
    }

    /**
     * Overrides are commonly chained, for example when a consumer URL is specialised per method. A chain must
     * not feed back into the URL it was derived from.
     */
    @Test
    void testChainedOverrideDoesNotMutateEarlierInstances() {
        URLParam base = urlWithMethodParameter();

        URLParam first = base.addParameter("sayHello.timeout", "999");
        URLParam second = first.addParameter("sayHello.timeout", "1111");

        Assertions.assertEquals("1111", second.getMethodParameter("sayHello", "timeout"));
        Assertions.assertEquals(
                "999",
                first.getMethodParameter("sayHello", "timeout"),
                "deriving from a derived URLParam must not change the intermediate one");
        Assertions.assertEquals(
                "100",
                base.getMethodParameter("sayHello", "timeout"),
                "deriving from a derived URLParam must not change the original one");
    }

    /**
     * The same method parameter must be isolated per parameter name: adding a parameter for one method must not
     * leak into another method that shares the same parameter name.
     */
    @Test
    void testMethodParameterIsolatedAcrossMethods() {
        URLParam original = URLParam.parse("methods=sayHello,sayHi&sayHello.timeout=100&sayHi.timeout=200");

        URLParam derived = original.addParameter("sayHello.timeout", "999");

        Assertions.assertEquals("999", derived.getMethodParameter("sayHello", "timeout"));
        Assertions.assertEquals(
                "200",
                original.getMethodParameter("sayHi", "timeout"),
                "a method parameter override must not affect other methods of the original URL");
    }
}
