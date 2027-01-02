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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockConstruction;

import java.time.Duration;

import org.eclipse.jetty.client.HttpClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import xyz.opcal.tools.client.ClientConfig;
import xyz.opcal.tools.client.RandomUserClient;

/**
 * Tests for {@link JettyRandomUserClientFactory#create(ClientConfig)}.
 */
class JettyRandomUserClientFactoryTest {

	@Test
	@DisplayName("create with a timeout returns a Jetty-backed client")
	void createWithTimeout() {
		JettyRandomUserClientFactory factory = new JettyRandomUserClientFactory();
		ClientConfig config = new ClientConfig(RandomUserClient.DEFAULT_API_URL, Duration.ofSeconds(10));

		RandomUserClient client = factory.create(config);

		assertInstanceOf(JettyRandomUserClient.class, client);
	}

	@Test
	@DisplayName("create without a timeout returns a Jetty-backed client")
	void createWithoutTimeout() {
		JettyRandomUserClientFactory factory = new JettyRandomUserClientFactory();
		ClientConfig config = new ClientConfig(RandomUserClient.DEFAULT_API_URL, null);

		RandomUserClient client = factory.create(config);

		assertInstanceOf(JettyRandomUserClient.class, client);
	}

	@Test
	@DisplayName("create throws IllegalStateException when the Jetty HttpClient fails to start")
	void createFailsWhenHttpClientFailsToStart() {
		Exception startFailure = new Exception("failed to bind selector");
		try (MockedConstruction<HttpClient> construction = mockConstruction(HttpClient.class, (mock, context) -> doThrow(startFailure).when(mock).start())) {
			JettyRandomUserClientFactory factory = new JettyRandomUserClientFactory();
			ClientConfig config = new ClientConfig(RandomUserClient.DEFAULT_API_URL, Duration.ofSeconds(10));

			IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> factory.create(config));

			assertEquals("Failed to start Jetty HttpClient", thrown.getMessage());
			assertEquals(startFailure, thrown.getCause());
			assertEquals(1, construction.constructed().size());
		}
	}
}
