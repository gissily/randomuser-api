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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestHeadersUriSpec;
import org.springframework.web.client.RestClient.ResponseSpec;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import xyz.opcal.tools.client.RandomUserClient;
import xyz.opcal.tools.exception.RandomUserApiException;
import xyz.opcal.tools.request.ApiVersion;
import xyz.opcal.tools.request.RandomuserRequest;

/**
 * Tests for the request URI and for HTTP, transport, timeout, and decoding
 * failures, using a mocked RestClient.
 */
class SpringRandomUserRestClientErrorTest {

	private static final String ERROR_BODY = "{\"message\":\"boom\"}";

	private RestClient restClient;

	private RequestHeadersUriSpec<?> request;

	private ResponseSpec response;

	private RandomUserClient client;

	@BeforeEach
	void setUp() {
		this.restClient = mock(RestClient.class);
		this.request = mock(RequestHeadersUriSpec.class);
		this.response = mock(ResponseSpec.class);
		doReturn(this.request).when(this.restClient).get();
		doReturn(this.request).when(this.request).uri(any(URI.class));
		doReturn(this.request).when(this.request).accept(any(MediaType[].class));
		when(this.request.retrieve()).thenReturn(this.response);
		this.client = new SpringRandomUserRestClient(this.restClient);
	}

	private RestClientResponseException httpError(int status) {
		return new RestClientResponseException("HTTP " + status, status, HttpStatus.valueOf(status).getReasonPhrase(),
				new HttpHeaders(), ERROR_BODY.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
	}

	@Test
	@DisplayName("HTTP 500 preserves status, raw body and cause")
	void mapsServerError() {
		RestClientResponseException cause = httpError(500);
		doThrow(cause).when(this.response).body((ParameterizedTypeReference<?>) any());
		RandomuserRequest latestRequest = RandomuserRequest.builder().build();

		RandomUserApiException thrown = assertThrows(RandomUserApiException.class,
				() -> this.client.random(latestRequest));

		assertEquals(500, thrown.getStatusCode());
		assertEquals(ERROR_BODY, thrown.getResponseBody());
		assertSame(cause, thrown.getCause());
	}

	@Test
	@DisplayName("HTTP 429 is surfaced directly without a retry")
	void mapsRateLimitWithoutRetry() {
		doThrow(httpError(429)).when(this.response).body((ParameterizedTypeReference<?>) any());
		Map<String, Object> query = Map.of("seed", "limited");

		RandomUserApiException thrown = assertThrows(RandomUserApiException.class,
				() -> this.client.random(ApiVersion.V1_1, query));

		assertEquals(429, thrown.getStatusCode());
		assertEquals(ERROR_BODY, thrown.getResponseBody());
		verify(this.restClient).get();
		verify(this.request).uri(URI.create("/api/1.1/?seed=limited"));
	}

	@Test
	@DisplayName("a comma in a query value reaches the request URI single-encoded")
	void preservesSingleEncodedQueryValue() {
		doReturn(Map.of()).when(this.response).body((ParameterizedTypeReference<?>) any());

		this.client.random(ApiVersion.V1_1, Map.of("gender", "male,female"));

		verify(this.request).uri(URI.create("/api/1.1/?gender=male%2Cfemale"));
	}

	@Test
	@DisplayName("transport failure uses the no-response error shape")
	void mapsTransportFailure() {
		ResourceAccessException cause = new ResourceAccessException("connection refused");
		doThrow(cause).when(this.response).body((ParameterizedTypeReference<?>) any());
		RandomuserRequest latestRequest = RandomuserRequest.builder().build();

		RandomUserApiException thrown = assertThrows(RandomUserApiException.class,
				() -> this.client.random(latestRequest));

		assertEquals(-1, thrown.getStatusCode());
		assertNull(thrown.getResponseBody());
		assertSame(cause, thrown.getCause());
	}

	@Test
	@DisplayName("timeout and decoding failures use the no-response error shape")
	void mapsTransportAndDecodingFailures() {
		ResourceAccessException timeout = new ResourceAccessException("read timed out");
		doThrow(timeout).when(this.response).body((ParameterizedTypeReference<?>) any());
		RandomuserRequest versionedRequest = RandomuserRequest.builder().build();

		RandomUserApiException thrown = assertThrows(RandomUserApiException.class,
				() -> this.client.random(ApiVersion.V1_3, versionedRequest));
		assertEquals(-1, thrown.getStatusCode());
		assertNull(thrown.getResponseBody());
		assertSame(timeout, thrown.getCause());

		RestClientException decoding = new RestClientException("malformed JSON");
		doThrow(decoding).when(this.response).body((ParameterizedTypeReference<?>) any());
		RandomuserRequest decodingRequest = RandomuserRequest.builder().build();

		RandomUserApiException decoded = assertThrows(RandomUserApiException.class,
				() -> this.client.random(decodingRequest));
		assertEquals(-1, decoded.getStatusCode());
		assertNull(decoded.getResponseBody());
		assertSame(decoding, decoded.getCause());
		assertNotNull(decoded.getMessage());
	}

	@Test
	@DisplayName("a null response body is reported as a missing body")
	void mapsMissingBody() {
		when(this.response.body((ParameterizedTypeReference<?>) any())).thenReturn(null);
		RandomuserRequest latestRequest = RandomuserRequest.builder().build();

		RandomUserApiException thrown = assertThrows(RandomUserApiException.class,
				() -> this.client.random(latestRequest));

		assertEquals(-1, thrown.getStatusCode());
		assertNull(thrown.getResponseBody());
		assertTrue(thrown.getMessage().contains("No response body"));
		assertNull(thrown.getCause());
	}

}
