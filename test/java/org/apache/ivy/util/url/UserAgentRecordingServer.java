/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */
package org.apache.ivy.util.url;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

/**
 * A local HTTP server recording the method, path and <code>User-Agent</code> of every request.
 * <p>
 * <code>/redirect/*</code> answers with a 302 to the same path without the <code>/redirect</code>
 * prefix, PUT answers with a 201, and anything else with a 200 and the given body.
 */
public class UserAgentRecordingServer {

    /** A recorded request. */
    public static final class Request {
        public final String method;

        public final String path;

        public final String userAgent;

        Request(String method, String path, String userAgent) {
            this.method = method;
            this.path = path;
            this.userAgent = userAgent;
        }

        public String toString() {
            return method + " " + path + " User-Agent: " + userAgent;
        }
    }

    private final HttpServer server;

    private final List<Request> requests = new ArrayList<Request>();

    public UserAgentRecordingServer(final byte[] body) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", new HttpHandler() {
            public void handle(HttpExchange exchange) throws IOException {
                try {
                    String method = exchange.getRequestMethod();
                    String path = exchange.getRequestURI().getPath();
                    synchronized (requests) {
                        requests.add(new Request(method, path,
                                exchange.getRequestHeaders().getFirst("User-Agent")));
                    }
                    exchange.getResponseHeaders().set("Content-Type", "text/plain");
                    InputStream in = exchange.getRequestBody();
                    byte[] buf = new byte[4096];
                    while (in.read(buf) != -1) {
                        // drain the request body
                    }
                    if (path.startsWith("/redirect/")) {
                        exchange.getResponseHeaders().set("Location",
                            url(path.substring("/redirect".length())).toExternalForm());
                        exchange.sendResponseHeaders(302, -1);
                    } else if ("PUT".equals(method)) {
                        exchange.sendResponseHeaders(201, -1);
                    } else if ("HEAD".equals(method)) {
                        exchange.getResponseHeaders().set("Content-Length",
                            String.valueOf(body.length));
                        exchange.sendResponseHeaders(200, -1);
                    } else {
                        exchange.sendResponseHeaders(200, body.length);
                        OutputStream out = exchange.getResponseBody();
                        out.write(body);
                        out.close();
                    }
                } finally {
                    exchange.close();
                }
            }
        });
        server.start();
    }

    public URL url(String path) throws MalformedURLException {
        return new URL("http", "127.0.0.1", server.getAddress().getPort(), path);
    }

    public List<Request> getRequests() {
        synchronized (requests) {
            return new ArrayList<Request>(requests);
        }
    }

    public void clear() {
        synchronized (requests) {
            requests.clear();
        }
    }

    public void stop() {
        server.stop(0);
    }
}
