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
import java.util.Map;

import lombok.extern.slf4j.Slf4j;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import xyz.opcal.tools.client.RandomUserClient;
import xyz.opcal.tools.exception.RandomUserApiException;
import xyz.opcal.tools.request.ApiVersion;
import xyz.opcal.tools.request.RandomuserRequest;
import xyz.opcal.tools.response.RandomuserResponse;

/**
 * {@link RandomUserClient} implementation backed by Spring RestClient.
 *
 * <p>Each call builds the endpoint path and encoded query string relative
 * to the RestClient base URL and lets RestClient decode the response body
 * into the requested type through its message converters. The request URI
 * is passed as a {@link URI} object so the percent-encoded query reaches
 * the transport unchanged — a String would be re-encoded as a URI template.
 * HTTP failures retain their status and raw body; transport and decoding
 * failures use the shared no-response exception shape.
 */
@Slf4j
public class SpringRandomUserRestClient implements RandomUserClient {

	private final RestClient restClient;

	/**
	 * Creates a client from a configured RestClient.
	 *
	 * @param restClient
	 * 		the synchronous RestClient used for requests, already bound to the API base URL.
	 */
	SpringRandomUserRestClient(RestClient restClient) {
		this.restClient = restClient;
	}

	@Override
	public RandomuserResponse random(RandomuserRequest request) {
		return get(RandomUserClient.API, request.queryMap(), new ParameterizedTypeReference<>() {
		});
	}

	@Override
	public Map<String, Object> random(ApiVersion apiVersion, RandomuserRequest request) {
		return get(versionPath(apiVersion), request.queryMap(), new ParameterizedTypeReference<>() {
		});
	}

	@Override
	public Map<String, Object> random(ApiVersion apiVersion, Map<String, Object> queryMap) {
		return get(versionPath(apiVersion), queryMap, new ParameterizedTypeReference<>() {
		});
	}

	private static String versionPath(ApiVersion apiVersion) {
		return RandomUserClient.API + "/" + apiVersion.getVersion() + "/";
	}

	private <T> T get(String path, Map<String, Object> queryMap, ParameterizedTypeReference<T> typeReference) {
		String uri = buildQueryUri(path, queryMap);
		try {
			T result = this.restClient.get()
					.uri(URI.create(uri))
					.accept(MediaType.APPLICATION_JSON)
					.retrieve()
					.body(typeReference);
			if (result == null) {
				throw new RandomUserApiException("No response body from " + uri, null);
			}
			return result;
		} catch (RestClientResponseException e) {
			int status = e.getStatusCode().value();
			if (status == 429) {
				log.warn("Rate limited by randomuser.me (HTTP 429); no automatic retry");
			}
			throw new RandomUserApiException(status,
					status == 429 ? "Rate limited (HTTP 429): Too Many Requests" : "Unexpected HTTP status " + status,
					e.getResponseBodyAsString(StandardCharsets.UTF_8), e);
		} catch (RestClientException e) {
			throw new RandomUserApiException("Request to " + uri + " failed", e);
		}
	}

}
