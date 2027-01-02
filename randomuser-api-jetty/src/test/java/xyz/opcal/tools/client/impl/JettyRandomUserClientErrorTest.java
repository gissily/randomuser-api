/*
 * Copyright 2020-2026 Opcal.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package xyz.opcal.tools.client.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.eclipse.jetty.client.ContentResponse;
import org.eclipse.jetty.client.HttpClient;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.http.HttpMethod;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import xyz.opcal.tools.client.ClientConfig;
import xyz.opcal.tools.client.RandomUserClient;
import xyz.opcal.tools.exception.RandomUserApiException;
import xyz.opcal.tools.request.ApiVersion;
import xyz.opcal.tools.request.RandomuserRequest;

/**
 * Tests that the Jetty-backed client maps every underlying transport/HTTP failure to the core
 * module's {@link RandomUserApiException} so callers never observe a Jetty-specific exception.
 */
class JettyRandomUserClientErrorTest {

	private static final String ERROR_BODY = "{\"message\":\"boom\"}";

	private static ContentResponse response(int status, String body) {
		ContentResponse response = mock(ContentResponse.class);
		when(response.getStatus()).thenReturn(status);
		when(response.getContent()).thenReturn(body == null ? null : body.getBytes(StandardCharsets.UTF_8));
		return response;
	}

	private static JettyRandomUserClient clientReturning(int status, String body) {
		HttpClient httpClient = mock(HttpClient.class);
		Request request = mock(Request.class);
		when(httpClient.newRequest(any(URI.class))).thenReturn(request);
		when(request.method(HttpMethod.GET)).thenReturn(request);
		when(request.timeout(anyLong(), any(TimeUnit.class))).thenReturn(request);
		when(request.accept(any(String[].class))).thenReturn(request);
		ContentResponse contentResponse = response(status, body);
		try {
			when(request.send()).thenReturn(contentResponse);
		} catch (InterruptedException | TimeoutException | ExecutionException e) {
			throw new IllegalStateException(e);
		}
		return new JettyRandomUserClient(httpClient, new ClientConfig(RandomUserClient.DEFAULT_API_URL, null));
	}

	private static RandomUserApiException expectRandomUserApiException(RandomUserClient client, RandomuserRequest request) {
		return assertThrows(RandomUserApiException.class, () -> client.random(request));
	}

	private static RandomUserApiException expectVersionedRandomUserApiException(RandomUserClient client, RandomuserRequest request) {
		return assertThrows(RandomUserApiException.class, () -> client.random(ApiVersion.V1_1, request));
	}

	private static RandomUserApiException expectVersionedRandomUserApiException(RandomUserClient client, Map<String, Object> queryMap) {
		return assertThrows(RandomUserApiException.class, () -> client.random(ApiVersion.V1_1, queryMap));
	}

	private static JettyRandomUserClient clientFailing(Exception failure) {
		HttpClient httpClient = mock(HttpClient.class);
		Request request = mock(Request.class);
		when(httpClient.newRequest(any(URI.class))).thenReturn(request);
		when(request.method(HttpMethod.GET)).thenReturn(request);
		when(request.timeout(anyLong(), any(TimeUnit.class))).thenReturn(request);
		when(request.accept(any(String[].class))).thenReturn(request);
		try {
			if (failure instanceof InterruptedException interrupted) {
				doThrow(interrupted).when(request).send();
			} else if (failure instanceof TimeoutException timeout) {
				doThrow(timeout).when(request).send();
			} else if (failure instanceof ExecutionException execution) {
				doThrow(execution).when(request).send();
			} else {
				throw new IllegalArgumentException("unsupported failure: " + failure);
			}
		} catch (InterruptedException | TimeoutException | ExecutionException e) {
			throw new IllegalStateException(e);
		}
		return new JettyRandomUserClient(httpClient, new ClientConfig(RandomUserClient.DEFAULT_API_URL, null));
	}

	@Test
	@DisplayName("HTTP 500 maps to RandomUserApiException with status 500 and body")
	void mapsServerError() {
		JettyRandomUserClient client = clientReturning(500, ERROR_BODY);

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(500, thrown.getStatusCode());
		assertEquals(ERROR_BODY, thrown.getResponseBody());
	}

	@Test
	@DisplayName("HTTP 429 maps to RandomUserApiException with status 429")
	void mapsRateLimit() {
		JettyRandomUserClient client = clientReturning(429, ERROR_BODY);

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(429, thrown.getStatusCode());
		assertEquals(ERROR_BODY, thrown.getResponseBody());
	}

	@Test
	@DisplayName("HTTP 100 maps to RandomUserApiException as an unexpected status")
	void mapsStatusBelow200() {
		JettyRandomUserClient client = clientReturning(100, ERROR_BODY);

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(100, thrown.getStatusCode());
	}

	@Test
	@DisplayName("HTTP 500 with a null body maps to RandomUserApiException with an empty responseBody")
	void mapsServerErrorNullBody() {
		JettyRandomUserClient client = clientReturning(500, null);

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(500, thrown.getStatusCode());
		assertEquals("", thrown.getResponseBody());
	}

	@Test
	@DisplayName("malformed 2xx body maps to RandomUserApiException")
	void mapsMalformedBody() {
		JettyRandomUserClient client = clientReturning(200, "{not valid json");

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(-1, thrown.getStatusCode());
	}

	@Test
	@DisplayName("versioned call with HTTP 500 maps to RandomUserApiException")
	void mapsVersionedServerError() {
		JettyRandomUserClient client = clientReturning(500, ERROR_BODY);

		RandomUserApiException thrown = expectVersionedRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(500, thrown.getStatusCode());
		assertEquals(ERROR_BODY, thrown.getResponseBody());
	}

	@Test
	@DisplayName("versioned query-map call with HTTP 503 maps to RandomUserApiException")
	void mapsVersionedQueryMapError() {
		JettyRandomUserClient client = clientReturning(503, ERROR_BODY);

		RandomUserApiException thrown = expectVersionedRandomUserApiException(client, Map.of("seed", "x"));

		assertEquals(503, thrown.getStatusCode());
		assertEquals(ERROR_BODY, thrown.getResponseBody());
	}

	@Test
	@DisplayName("interrupted send maps to RandomUserApiException and restores the interrupt flag")
	void mapsInterrupted() {
		JettyRandomUserClient client = clientFailing(new InterruptedException("interrupted"));

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(-1, thrown.getStatusCode());
		assertInstanceOf(InterruptedException.class, thrown.getCause());
		assertTrue(Thread.interrupted());
	}

	@Test
	@DisplayName("timeout maps to RandomUserApiException")
	void mapsTimeout() {
		JettyRandomUserClient client = clientFailing(new TimeoutException("timed out"));

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(-1, thrown.getStatusCode());
		assertInstanceOf(TimeoutException.class, thrown.getCause());
	}

	@Test
	@DisplayName("timeout wrapped in ExecutionException maps to RandomUserApiException")
	void mapsWrappedTimeout() {
		JettyRandomUserClient client = clientFailing(new ExecutionException(new TimeoutException("timed out")));

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(-1, thrown.getStatusCode());
		assertInstanceOf(TimeoutException.class, thrown.getCause());
	}

	@Test
	@DisplayName("other ExecutionException causes map to RandomUserApiException preserving the cause")
	void mapsExecutionException() {
		RuntimeException cause = new RuntimeException("connection refused");
		JettyRandomUserClient client = clientFailing(new ExecutionException(cause));

		RandomUserApiException thrown = expectRandomUserApiException(client, RandomuserRequest.builder().build());

		assertEquals(-1, thrown.getStatusCode());
		assertInstanceOf(ExecutionException.class, thrown.getCause());
		assertEquals(cause, thrown.getCause().getCause());
	}

	@Test
	@DisplayName("empty query map skips the query-string append on the request URI")
	void emptyQuerySkipsQueryString() {
		HttpClient httpClient = mock(HttpClient.class);
		Request request = mock(Request.class);
		ArgumentCaptor<URI> captor = ArgumentCaptor.forClass(URI.class);
		when(httpClient.newRequest(captor.capture())).thenReturn(request);
		when(request.method(HttpMethod.GET)).thenReturn(request);
		when(request.timeout(anyLong(), any(TimeUnit.class))).thenReturn(request);
		when(request.accept(any(String[].class))).thenReturn(request);
		ContentResponse okResponse = response(200, "{\"results\":[{}]}");
		try {
			when(request.send()).thenReturn(okResponse);
		} catch (InterruptedException | TimeoutException | ExecutionException e) {
			throw new IllegalStateException(e);
		}
		JettyRandomUserClient client = new JettyRandomUserClient(httpClient, new ClientConfig("https://randomuser.me", null));

		Map<String, Object> result = client.random(ApiVersion.V1_1, new HashMap<>());

		assertNotNull(result);
		assertEquals("https://randomuser.me/api/1.1/", captor.getValue().toString());
	}

	@Test
	@DisplayName("base URL containing a question mark appends the query with an ampersand")
	void baseUrlWithQuestionMarkAppendsAmpersand() {
		HttpClient httpClient = mock(HttpClient.class);
		Request request = mock(Request.class);
		ArgumentCaptor<URI> captor = ArgumentCaptor.forClass(URI.class);
		when(httpClient.newRequest(captor.capture())).thenReturn(request);
		when(request.method(HttpMethod.GET)).thenReturn(request);
		when(request.timeout(anyLong(), any(TimeUnit.class))).thenReturn(request);
		when(request.accept(any(String[].class))).thenReturn(request);
		ContentResponse okResponse = response(200, "{\"results\":[{}]}");
		try {
			when(request.send()).thenReturn(okResponse);
		} catch (InterruptedException | TimeoutException | ExecutionException e) {
			throw new IllegalStateException(e);
		}
		JettyRandomUserClient client = new JettyRandomUserClient(httpClient, new ClientConfig("https://randomuser.me/?x=1", null));

		Map<String, Object> query = new HashMap<>();
		query.put("seed", "jetty");
		client.random(ApiVersion.V1_1, query);

		assertEquals("https://randomuser.me/?x=1/api/1.1/&seed=jetty", captor.getValue().toString());
	}

	@Test
	@DisplayName("non-null timeout is applied to each request")
	void appliesTimeoutToRequest() {
		HttpClient httpClient = mock(HttpClient.class);
		Request request = mock(Request.class);
		when(httpClient.newRequest(any(URI.class))).thenReturn(request);
		when(request.method(HttpMethod.GET)).thenReturn(request);
		when(request.timeout(anyLong(), any(TimeUnit.class))).thenReturn(request);
		when(request.accept(any(String[].class))).thenReturn(request);
		ContentResponse okResponse = response(200, "{\"results\":[{}]}");
		try {
			when(request.send()).thenReturn(okResponse);
		} catch (InterruptedException | TimeoutException | ExecutionException e) {
			throw new IllegalStateException(e);
		}
		JettyRandomUserClient client = new JettyRandomUserClient(httpClient,
				new ClientConfig(RandomUserClient.DEFAULT_API_URL, Duration.ofSeconds(5)));

		Map<String, Object> result = client.random(ApiVersion.V1_1, Map.of("seed", "jetty"));

		assertNotNull(result);
		verify(request).timeout(5000L, TimeUnit.MILLISECONDS);
	}

	@Test
	@DisplayName("latest random(Request) deserializes a 200 response into a typed response")
	void latestSuccess() {
		JettyRandomUserClient client = clientReturning(200, "{\"results\":[{}],\"info\":{}}");

		xyz.opcal.tools.response.RandomuserResponse result = client.random(RandomuserRequest.builder().build());

		assertNotNull(result);
		assertNotNull(result.getResults());
	}
}
