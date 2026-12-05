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

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URL;

import org.apache.ivy.util.FileUtil;
import org.apache.ivy.util.url.URLHandler.URLInfo;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import junit.framework.TestCase;

/**
 * Test HttpClientHandler
 */
public class HttpclientURLHandlerTest extends TestCase {
    // remote.test
    private File testDir;
    private HttpClientHandler handler;
    
    protected void setUp() throws Exception {
        testDir = new File("build/HttpclientURLHandlerTest");
        testDir.mkdirs();
        
        handler = new HttpClientHandler();
    }
    
    protected void tearDown() throws Exception {
        FileUtil.forceDelete(testDir);
    }
    
    public void testIsReachable() throws Exception {
        assertTrue(handler.isReachable(new URL("http://www.google.fr/")));
        assertFalse(handler.isReachable(new URL("http://www.google.fr/unknownpage.html")));
    }

    public void testGetURLInfo() throws Exception {
        // IVY-390
        URLHandler handler = new HttpClientHandler();
        URLInfo info = handler
                .getURLInfo(new URL(
                        "https://repo1.maven.org/maven2/commons-lang/commons-lang/[1.0,3.0[/commons-lang-[1.0,3.0[.pom"));
        
        assertEquals(URLHandler.UNAVAILABLE, info);
    }
    
    public void testGetURLInfoWithoutContentType() throws Exception {
        final byte[] body = "content".getBytes("ISO-8859-1");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", new HttpHandler() {
            public void handle(HttpExchange exchange) throws IOException {
                // deliberately no Content-Type header
                if ("HEAD".equals(exchange.getRequestMethod())) {
                    exchange.getResponseHeaders().set("Content-Length",
                        String.valueOf(body.length));
                    exchange.sendResponseHeaders(200, -1);
                } else {
                    exchange.sendResponseHeaders(200, body.length);
                    OutputStream out = exchange.getResponseBody();
                    out.write(body);
                    out.close();
                }
                exchange.close();
            }
        });
        server.start();
        try {
            URL url = new URL("http", "127.0.0.1", server.getAddress().getPort(), "/file");
            handler.setRequestMethod(URLHandler.REQUEST_METHOD_HEAD);
            URLInfo info = handler.getURLInfo(url);
            assertTrue(info.isReachable());
            assertEquals("ISO-8859-1", info.getBodyCharset());

            handler.setRequestMethod(URLHandler.REQUEST_METHOD_GET);
            info = handler.getURLInfo(url);
            assertTrue(info.isReachable());
            assertEquals(body.length, info.getContentLength());
            assertEquals("ISO-8859-1", info.getBodyCharset());
        } finally {
            handler.setRequestMethod(URLHandler.REQUEST_METHOD_HEAD);
            server.stop(0);
        }
    }

    private void assertDownloadOK(URL url, File file) throws Exception {
        handler.download(url, file, null);
        assertTrue(file.exists());        
    }
}
