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
package org.apache.struts2.text.template;

import java.util.Arrays;

/**
 * A message as a sequence of tokens: a token is either one character of the message's own text (zero or
 * above) or a reference to an expression (below zero). An expression reference is not a character, so
 * no text can be read as one and no syntax rule applies to it.
 */
final class TokenBuffer {

    private int[] tokens = new int[32];
    private int size;

    static int expressionToken(int expressionIndex) {
        return -expressionIndex - 1;
    }

    static int expressionIndex(int token) {
        return -token - 1;
    }

    static boolean isExpression(int token) {
        return token < 0;
    }

    void append(int token) {
        if (size == tokens.length) {
            tokens = Arrays.copyOf(tokens, size * 2);
        }
        tokens[size++] = token;
    }

    int get(int position) {
        return tokens[position];
    }

    boolean isChar(int position, char expected) {
        return position < size && tokens[position] == expected;
    }

    int size() {
        return size;
    }

    boolean isEmpty() {
        return size == 0;
    }

    void clear() {
        size = 0;
    }

    boolean hasExpression() {
        for (int i = 0; i < size; i++) {
            if (isExpression(tokens[i])) {
                return true;
            }
        }
        return false;
    }

    boolean contains(char expected) {
        for (int i = 0; i < size; i++) {
            if (tokens[i] == expected) {
                return true;
            }
        }
        return false;
    }

    TokenBuffer copy() {
        TokenBuffer copy = new TokenBuffer();
        copy.tokens = Arrays.copyOf(tokens, Math.max(size, 1));
        copy.size = size;
        return copy;
    }

    String ownText() {
        StringBuilder text = new StringBuilder(size);
        for (int i = 0; i < size; i++) {
            if (isExpression(tokens[i])) {
                throw new IllegalStateException("An expression has no text of its own");
            }
            text.append((char) tokens[i]);
        }
        return text.toString();
    }
}
