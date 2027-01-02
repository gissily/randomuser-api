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

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.eclipse.jetty.client.ContentResponse;
import org.eclipse.jetty.client.HttpClient;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.http.HttpMethod;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import xyz.opcal.tools.client.ClientConfig;
import xyz.opcal.tools.client.RandomUserClient;
import xyz.opcal.tools.exception.RandomUserApiException;
import xyz.opcal.tools.request.ApiVersion;
import xyz.opcal.tools.request.RandomuserRequest;
import xyz.opcal.tools.response.RandomuserResponse;

/**
 * {@link RandomUserClient} implementation backed by the Jetty client library.
 *
 * <p>It builds a {@link Request} for each {@code random(...)} call against the configured base URL
 * and query parameters, sends it synchronously through a shared, started Jetty {@link HttpClient},
 * and deserializes the JSON body with Jackson. The latest endpoint deserializes to the typed
 * {@link RandomuserResponse}, while the versioned endpoints return the raw {@code Map<String, Object>}.
 * The {@code /api} segment is part of the endpoint path, not the base URL.
 *
 * <p>Every transport and HTTP failure — timeouts, interrupted calls, non-2xx responses, and
 * malformed JSON — is mapped to the core module's {@link RandomUserApiException} so callers see a
 * single, implementation-agnostic error contract instead of a Jetty-specific exception.
 */
@Slf4j
public class JettyRandomUserClient implements RandomUserClient {

	private static final String JSON_MEDIA_TYPE = "application/json";

	private final HttpClient httpClient;
	private final JsonMapper objectMapper;
	private final String apiUrl;
	private final Duration timeout;

	/**
	 * Creates a client from a pre-built, started Jetty {@link HttpClient} and configuration.
	 * Exposed for tests that need to inject a mocked {@link HttpClient}.
	 *
	 * @param httpClient
	 * 		the Jetty client instance to execute requests with.
	 * @param config
	 * 		the client configuration carrying the API base URL and HTTP timeout.
	 */
	JettyRandomUserClient(HttpClient httpClient, ClientConfig config) {
		this.httpClient = httpClient;
		this.apiUrl = config.apiUrl();
		this.timeout = config.timeout();
		this.objectMapper = JsonMapper.builder()
				.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
				.build();
	}

	@Override
	public RandomuserResponse random(RandomuserRequest request) {
		return get(RandomUserClient.API, request.queryMap(), new TypeReference<RandomuserResponse>() {
		});
	}

	@Override
	public Map<String, Object> random(ApiVersion apiVersion, RandomuserRequest request) {
		return get(RandomUserClient.API + "/" + apiVersion.getVersion() + "/", request.queryMap(),
				new TypeReference<Map<String, Object>>() {
				});
	}

	@Override
	public Map<String, Object> random(ApiVersion apiVersion, Map<String, Object> queryMap) {
		return get(RandomUserClient.API + "/" + apiVersion.getVersion() + "/", queryMap,
				new TypeReference<Map<String, Object>>() {
				});
	}

	/**
	 * Sends a GET request for the given path and query parameters and deserializes the JSON body
	 * into the requested type, mapping every transport, HTTP, and deserialization failure to
	 * {@link RandomUserApiException}.
	 *
	 * @param <T>
	 * 		the response type produced by deserialization.
	 * @param path
	 * 		the endpoint path relative to the base URL.
	 * @param queryMap
	 * 		the query parameters to append to the request.
	 * @param typeReference
	 * 		the Jackson type to deserialize the body into.
	 * @return the deserialized response.
	 */
	private <T> T get(String path, Map<String, Object> queryMap, TypeReference<T> typeReference) {
		String uri = buildQueryUri(apiUrl + path, queryMap);
		Request request = httpClient.newRequest(URI.create(uri))
				.method(HttpMethod.GET);
		if (timeout != null) {
			request.timeout(timeout.toMillis(), TimeUnit.MILLISECONDS);
		}
		request.accept(JSON_MEDIA_TYPE);
		try {
			ContentResponse response = request.send();
			byte[] body = checkStatus(response);
			return objectMapper.readValue(body, typeReference);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new RandomUserApiException("Interrupted while calling " + uri, e);
		} catch (TimeoutException e) {
			throw new RandomUserApiException("Timed out calling " + uri, e);
		} catch (ExecutionException e) {
			if (e.getCause() instanceof TimeoutException timeoutException) {
				throw new RandomUserApiException("Timed out calling " + uri, timeoutException);
			}
			throw new RandomUserApiException("Request to " + uri + " failed", e);
		} catch (JacksonException e) {
			throw new RandomUserApiException("Failed to parse response body", e);
		}
	}

	/**
	 * Checks the HTTP status of a response and returns its body.
	 *
	 * @param response the HTTP response.
	 * @return the response body bytes, or an empty array when no body is present.
	 * @throws RandomUserApiException when the status is 429 or outside the 2xx range.
	 */
	private byte[] checkStatus(ContentResponse response) {
		int status = response.getStatus();
		byte[] body = response.getContent();
		if (body == null) {
			body = new byte[0];
		}
		if (status == 429) {
			log.warn("Rate limited by randomuser.me (HTTP 429); no automatic retry");
			throw new RandomUserApiException(status, "Rate limited (HTTP 429): Too Many Requests",
					new String(body, StandardCharsets.UTF_8));
		}
		if (status < 200 || status >= 300) {
			throw new RandomUserApiException(status, "Unexpected HTTP status " + status,
					new String(body, StandardCharsets.UTF_8));
		}
		return body;
	}
}
