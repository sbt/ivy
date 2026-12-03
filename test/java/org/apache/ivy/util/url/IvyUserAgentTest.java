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
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

import org.apache.ivy.util.FileUtil;

import junit.framework.TestCase;

/**
 * Test IvyUserAgent, and that the URL handlers send it with every request.
 */
public class IvyUserAgentTest extends TestCase {

    private static final String CUSTOM =
            "sbt-ivy/2.3 (+https://github.com/sbt/ivy) sbt/1.13 (+https://www.scala-sbt.org/)";

    private static final byte[] BODY = "a=b\n".getBytes();

    private File testDir;

    private UserAgentRecordingServer server;

    private BasicURLHandler handler;

    private String savedProperty;

    protected void setUp() throws Exception {
        testDir = new File("build/IvyUserAgentTest");
        testDir.mkdirs();
        savedProperty = System.getProperty(IvyUserAgent.SYSTEM_PROPERTY);
        System.clearProperty(IvyUserAgent.SYSTEM_PROPERTY);
        IvyUserAgent.set(null);
        server = new UserAgentRecordingServer(BODY);
        handler = new BasicURLHandler();
    }

    protected void tearDown() throws Exception {
        server.stop();
        IvyUserAgent.set(null);
        if (savedProperty == null) {
            System.clearProperty(IvyUserAgent.SYSTEM_PROPERTY);
        } else {
            System.setProperty(IvyUserAgent.SYSTEM_PROPERTY, savedProperty);
        }
        handler.setRequestMethod(URLHandler.REQUEST_METHOD_HEAD);
        FileUtil.forceDelete(testDir);
    }

    public void testDefault() {
        assertTrue(IvyUserAgent.getDefault(), IvyUserAgent.getDefault().matches(
            "sbt-ivy/2\\.\\d+ \\(\\+https://github\\.com/sbt/ivy\\)"));
        assertEquals(IvyUserAgent.getDefault(), IvyUserAgent.get());
    }

    public void testMajorMinor() {
        assertEquals("2.3", IvyUserAgent.majorMinor("2.3.0-sbt-0123456789abcdef0123456789abcdef01234567"));
        assertEquals("2.3", IvyUserAgent.majorMinor("2.3.0"));
        assertEquals("2.3", IvyUserAgent.majorMinor("2.3"));
        assertEquals("2.4", IvyUserAgent.majorMinor("2.4.0-SNAPSHOT"));
        assertEquals("2.10", IvyUserAgent.majorMinor("2.10.1"));
        // missing, unofficial or shadowed module.properties
        assertEquals("2.3", IvyUserAgent.majorMinor(null));
        assertEquals("2.3", IvyUserAgent.majorMinor(""));
        assertEquals("2.3", IvyUserAgent.majorMinor("non official version"));
        assertEquals("2.3", IvyUserAgent.majorMinor("1.0.0"));
        assertEquals("2.3", IvyUserAgent.majorMinor("21.4"));
        assertEquals("2.3", IvyUserAgent.majorMinor("2"));
    }

    public void testSetAndReset() {
        IvyUserAgent.set(CUSTOM);
        assertEquals(CUSTOM, IvyUserAgent.get());
        IvyUserAgent.set("  ");
        assertEquals(IvyUserAgent.getDefault(), IvyUserAgent.get());
        IvyUserAgent.set(CUSTOM);
        IvyUserAgent.set(null);
        assertEquals(IvyUserAgent.getDefault(), IvyUserAgent.get());
    }

    public void testSystemPropertyTakesPrecedence() {
        IvyUserAgent.set(CUSTOM);
        System.setProperty(IvyUserAgent.SYSTEM_PROPERTY, "my-tool/1.0");
        assertEquals("my-tool/1.0", IvyUserAgent.get());
        System.setProperty(IvyUserAgent.SYSTEM_PROPERTY, " ");
        assertEquals(CUSTOM, IvyUserAgent.get());
    }

    public void testBasicURLHandlerSendsDefault() throws Exception {
        exerciseBasicURLHandler();
        assertAllRequestsSent(IvyUserAgent.getDefault(), 6);
    }

    public void testBasicURLHandlerSendsCustom() throws Exception {
        IvyUserAgent.set(CUSTOM);
        exerciseBasicURLHandler();
        assertAllRequestsSent(CUSTOM, 6);
    }

    public void testBasicURLHandlerSendsSystemProperty() throws Exception {
        IvyUserAgent.set(CUSTOM);
        System.setProperty(IvyUserAgent.SYSTEM_PROPERTY, "my-tool/1.0");
        exerciseBasicURLHandler();
        assertAllRequestsSent("my-tool/1.0", 6);
    }

    public void testHttpClientHandler() throws Exception {
        HttpClientHandler httpClient = new HttpClientHandler();
        assertTrue(httpClient.getURLInfo(server.url("/info"), 0).isReachable());
        readFully(httpClient.openStream(server.url("/stream")));
        // the client is shared: a value set after its first use must still be picked up
        IvyUserAgent.set(CUSTOM);
        httpClient.download(server.url("/download"), new File(testDir, "download"), null);
        File toUpload = writeFile("upload");
        httpClient.upload(toUpload, server.url("/upload"), null);

        List<UserAgentRecordingServer.Request> requests = server.getRequests();
        assertEquals(requests.toString(), 4, requests.size());
        assertEquals(IvyUserAgent.getDefault(), requests.get(0).userAgent);
        assertEquals(IvyUserAgent.getDefault(), requests.get(1).userAgent);
        assertEquals(CUSTOM, requests.get(2).userAgent);
        assertEquals(CUSTOM, requests.get(3).userAgent);
    }

    /**
     * Issues HEAD, GET, openStream, download (following a redirect) and upload requests.
     */
    private void exerciseBasicURLHandler() throws Exception {
        handler.setRequestMethod(URLHandler.REQUEST_METHOD_HEAD);
        assertTrue(handler.getURLInfo(server.url("/head")).isReachable());
        handler.setRequestMethod(URLHandler.REQUEST_METHOD_GET);
        assertTrue(handler.getURLInfo(server.url("/get")).isReachable());

        readFully(handler.openStream(server.url("/stream")));

        File dest = new File(testDir, "download");
        handler.download(server.url("/redirect/download"), dest, null);
        assertEquals(BODY.length, dest.length());

        handler.upload(writeFile("upload"), server.url("/upload"), null);

        List<UserAgentRecordingServer.Request> requests = server.getRequests();
        assertEquals(requests.toString(), 6, requests.size());
        assertEquals("HEAD", requests.get(0).method);
        assertEquals("GET", requests.get(1).method);
        assertEquals("GET", requests.get(2).method);
        assertEquals("/redirect/download", requests.get(3).path);
        assertEquals("/download", requests.get(4).path);
        assertEquals("PUT", requests.get(5).method);
    }

    private void assertAllRequestsSent(String expected, int count) {
        List<UserAgentRecordingServer.Request> requests = server.getRequests();
        assertEquals(requests.toString(), count, requests.size());
        for (UserAgentRecordingServer.Request request : requests) {
            assertEquals(request.toString(), expected, request.userAgent);
        }
    }

    private File writeFile(String name) throws Exception {
        File file = new File(testDir, name);
        FileOutputStream out = new FileOutputStream(file);
        try {
            out.write(BODY);
        } finally {
            out.close();
        }
        return file;
    }

    private static void readFully(InputStream in) throws Exception {
        try {
            byte[] buf = new byte[4096];
            while (in.read(buf) != -1) {
                // consume
            }
        } finally {
            in.close();
        }
    }
}
