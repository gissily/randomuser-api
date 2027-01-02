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

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import xyz.opcal.tools.client.ClientConfig;
import xyz.opcal.tools.client.RandomUserClient;

/**
 * Tests for {@link SpringRandomUserRestClientFactory}.
 */
class SpringRandomUserRestClientFactoryTest {

	@Test
	@DisplayName("public no-arg constructor is available for SPI and reflective selection")
	void publicNoArgConstructor() throws NoSuchMethodException {
		assertNotNull(SpringRandomUserRestClientFactory.class.getConstructor());
	}

	@Test
	@DisplayName("create with and without a timeout returns a RestClient implementation")
	void create() {
		assertInstanceOf(SpringRandomUserRestClient.class,
				new SpringRandomUserRestClientFactory().create(new ClientConfig(RandomUserClient.DEFAULT_API_URL, Duration.ofSeconds(5))));
		assertInstanceOf(SpringRandomUserRestClient.class,
				new SpringRandomUserRestClientFactory().create(new ClientConfig(RandomUserClient.DEFAULT_API_URL, null)));
	}

	@Test
	@DisplayName("create builds a RestClient and hands it to the implementation")
	void createBuildsRestClient() {
		AtomicReference<Object> captured = new AtomicReference<>();
		try (MockedConstruction<SpringRandomUserRestClient> ignored = mockConstruction(SpringRandomUserRestClient.class,
				(mock, context) -> captureRestClient(captured, context))) {
			new SpringRandomUserRestClientFactory().create(new ClientConfig(RandomUserClient.DEFAULT_API_URL, Duration.ofSeconds(7)));
		}
		assertInstanceOf(RestClient.class, captured.get());
	}

	private static void captureRestClient(AtomicReference<Object> captured, MockedConstruction.Context context) {
		captured.set(context.arguments().get(0));
	}

	@Test
	@DisplayName("timeout configures JDK connect and request read timeouts")
	void timeoutConfiguresTransport() {
		Duration timeout = Duration.ofSeconds(3);
		HttpClient.Builder builder = mock(HttpClient.Builder.class);
		HttpClient httpClient = mock(HttpClient.class);
		when(builder.connectTimeout(timeout)).thenReturn(builder);
		when(builder.build()).thenReturn(httpClient);
		try (MockedStatic<HttpClient> httpClientStatic = mockStatic(HttpClient.class);
				MockedConstruction<JdkClientHttpRequestFactory> requestFactories = mockConstruction(JdkClientHttpRequestFactory.class)) {
			httpClientStatic.when(HttpClient::newBuilder).thenReturn(builder);
			new SpringRandomUserRestClientFactory().create(new ClientConfig(RandomUserClient.DEFAULT_API_URL, timeout));
			verify(builder).connectTimeout(timeout);
			verify(requestFactories.constructed().get(0)).setReadTimeout(timeout);
		}
	}

	@Test
	@DisplayName("null timeout leaves transport defaults unchanged")
	void nullTimeoutLeavesTransportDefaults() {
		HttpClient.Builder builder = mock(HttpClient.Builder.class);
		HttpClient httpClient = mock(HttpClient.class);
		when(builder.build()).thenReturn(httpClient);
		try (MockedStatic<HttpClient> httpClientStatic = mockStatic(HttpClient.class);
				MockedConstruction<JdkClientHttpRequestFactory> requestFactories = mockConstruction(JdkClientHttpRequestFactory.class)) {
			httpClientStatic.when(HttpClient::newBuilder).thenReturn(builder);
			new SpringRandomUserRestClientFactory().create(new ClientConfig(RandomUserClient.DEFAULT_API_URL, null));
			verify(builder, never()).connectTimeout(any());
			verify(requestFactories.constructed().get(0), never()).setReadTimeout(any(Duration.class));
		}
	}

}
